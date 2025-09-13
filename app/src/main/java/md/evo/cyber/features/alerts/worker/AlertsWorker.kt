// app/src/main/java/md/evo/cyber/features/alerts/worker/AlertsWorker.kt
package md.evo.cyber.features.alerts.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import md.evo.cyber.R
import md.evo.cyber.core.model.AlertItem
import md.evo.cyber.features.alerts.data.AlertSourceCatalog
import md.evo.cyber.features.alerts.data.AlertsService
import md.evo.cyber.features.alerts.prefs.AlertsPrefs
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull

class AlertsWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val ctx = applicationContext

            // If the user disabled push, just succeed quietly.
            val state = AlertsPrefs.state(ctx).firstOrNullSafe() ?: AlertsPrefs.State()
            if (!state.pushEnabled) return@withContext Result.success()

            // Build the source list from prefs.
            val sources = if (state.enabledSourceIds.isEmpty())
                AlertSourceCatalog.All
            else
                state.enabledSourceIds.mapNotNull { id -> AlertSourceCatalog.byId(id) }

            val svc = AlertsService().apply {
                this.sources = sources.map { it.url }
                maxPerSource = 40
            }
            val fetched = svc.fetchAll()

            // Whitelist filtering (if enabled)
            val filtered = if (state.whitelistEnabled && state.whitelist.isNotEmpty()) {
                val wl = state.whitelist.map { it.trim().lowercase() }
                fetched.filter { item ->
                    val hay = (item.title + " " + (item.summary ?: "")).lowercase()
                    wl.any { it in hay }
                }
            } else fetched

            // Deduplicate by "seen"
            val seen = state.seenIds
            val newOnes = filtered.filter { it.id !in seen }

            if (newOnes.isNotEmpty()) {
                ensureChannel(ctx)
                postNotification(ctx, newOnes)
                AlertsPrefs.addSeenIds(ctx, newOnes.map { it.id }.toSet())
            }

            Result.success()
        } catch (_: Throwable) {
            Result.retry()
        }
    }

    private fun postNotification(ctx: Context, items: List<AlertItem>) {
        val nm = NotificationManagerCompat.from(ctx)

        val count = items.size
        val first = items.first()
        val title = if (count == 1) {
            "Alertă nouă: ${first.title}"
        } else {
            "$count alerte noi de securitate"
        }
        val text = if (count == 1) {
            (first.summary ?: first.source ?: "").take(140)
        } else {
            // show a compact list of titles
            items.take(4).joinToString("\n") { "• ${it.title}" }
        }

        // Launch app on tap (home is fine; you can deep-link if you want)
        val launchIntent = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        val pi = PendingIntent.getActivity(ctx, 1001, launchIntent, flags)

        val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning) // replace with your own if you have one
            .setColor(Color.parseColor("#3556E0"))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        nm.notify(NOTIF_ID, notification)
    }

    companion object {
        private const val UNIQUE_WORK = "alerts-poller"
        private const val CHANNEL_ID = "alerts_channel"
        private const val CHANNEL_NAME = "Alerte cibernetice"
        private const val NOTIF_ID = 0xA17E // stable id

        /** Create/update the notification channel. Safe to call multiple times. */
        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val ch = NotificationChannel(
                    CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notificări pentru alerte de securitate"
                    enableVibration(true)
                }
                nm.createNotificationChannel(ch)
            }
        }

        /** Schedule (or update) periodic polling. */
        fun schedule(ctx: Context) {
            ensureChannel(ctx)

            val req = PeriodicWorkRequestBuilder<AlertsWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()

            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                UNIQUE_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }

        /** Cancel background polling. */
        fun cancel(ctx: Context) {
            WorkManager.getInstance(ctx).cancelUniqueWork(UNIQUE_WORK)
        }
    }
}

/* ---------- small Flow helper ---------- */
private suspend fun <T> Flow<T>.firstOrNullSafe(): T? =
    try {
        firstOrNull()     // extension call on this Flow
    } catch (_: Throwable) {
        null
    }

