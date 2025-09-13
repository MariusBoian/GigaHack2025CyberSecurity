package md.evo.cyber.features.alerts.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * Persistent preferences for the Cyber Alerts feature.
 *
 * Keys:
 *  - enabledSourceIds: which sources are enabled (by id)
 *  - whitelist: lowercased words used to filter items (AND feature-flag: whitelistEnabled)
 *  - pushEnabled: whether background notifications are enabled
 *  - seenIds: ids of items we've already notified about (optional; used by worker)
 */
object AlertsPrefs {

    // ---- public state model ----

    data class State(
        val enabledSourceIds: Set<String> = emptySet(),
        val whitelist: List<String> = emptyList(),
        val whitelistEnabled: Boolean = false,
        val pushEnabled: Boolean = false,
        val seenIds: Set<String> = emptySet()
    )

    // ---- DataStore wiring ----

    private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "alerts_prefs")

    private val KEY_ENABLED_SOURCES = stringSetPreferencesKey("enabled_sources")
    private val KEY_WHITELIST_SET   = stringSetPreferencesKey("whitelist_words")     // stored as set
    private val KEY_WL_ENABLED      = booleanPreferencesKey("whitelist_enabled")
    private val KEY_PUSH_ENABLED    = booleanPreferencesKey("push_enabled")
    private val KEY_SEEN_IDS        = stringSetPreferencesKey("seen_ids")

    /** Flow of the whole state. */
    fun state(ctx: Context): Flow<State> =
        ctx.dataStore.data
            .catch { e ->
                if (e is IOException) emit(emptyPreferences()) else throw e
            }
            .map { p ->
                State(
                    enabledSourceIds = p[KEY_ENABLED_SOURCES] ?: emptySet(),
                    whitelist        = (p[KEY_WHITELIST_SET] ?: emptySet()).map { it }.sorted(),
                    whitelistEnabled = p[KEY_WL_ENABLED] ?: false,
                    pushEnabled      = p[KEY_PUSH_ENABLED] ?: false,
                    seenIds          = p[KEY_SEEN_IDS] ?: emptySet()
                )
            }

    // ---- setters ----

    /** Replace the enabled source ids. */
    suspend fun setEnabledSources(ctx: Context, ids: Set<String>) {
        ctx.dataStore.edit { it[KEY_ENABLED_SOURCES] = ids }
    }

    /**
     * Replace the whitelist words. Case-insensitive:
     * we normalize to lowercase+trim before storing.
     */
    suspend fun setWhitelist(ctx: Context, words: List<String>) {
        val norm = words.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        ctx.dataStore.edit { it[KEY_WHITELIST_SET] = norm }
    }

    /** Master switch for using the whitelist filter. */
    suspend fun setWhitelistEnabled(ctx: Context, enabled: Boolean) {
        ctx.dataStore.edit { it[KEY_WL_ENABLED] = enabled }
    }

    /** Toggle background notifications (worker will schedule/cancel externally). */
    suspend fun setPushEnabled(ctx: Context, enabled: Boolean) {
        ctx.dataStore.edit { it[KEY_PUSH_ENABLED] = enabled }
    }

    /** Mark a batch of alert ids as seen (for worker dedup). */
    suspend fun addSeenIds(ctx: Context, ids: Set<String>) {
        ctx.dataStore.edit { prefs ->
            val current = prefs[KEY_SEEN_IDS] ?: emptySet()
            prefs[KEY_SEEN_IDS] = current + ids
        }
    }

    /** Clear all seen ids (optional helper). */
    suspend fun clearSeenIds(ctx: Context) {
        ctx.dataStore.edit { it[KEY_SEEN_IDS] = emptySet() }
    }
}
