package md.evo.cyber.features.alerts

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import md.evo.cyber.core.model.AlertItem
import md.evo.cyber.features.alerts.data.AlertSource
import md.evo.cyber.features.alerts.data.AlertSourceCatalog
import md.evo.cyber.features.alerts.data.AlertsService
import md.evo.cyber.features.alerts.prefs.AlertsPrefs
import md.evo.cyber.features.alerts.worker.AlertsWorker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by AlertsPrefs.state(ctx).collectAsState(initial = AlertsPrefs.State())

    var list by remember { mutableStateOf<List<AlertItem>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }

    fun effectiveSources(): List<AlertSource> =
        if (prefs.enabledSourceIds.isEmpty()) AlertSourceCatalog.All
        else prefs.enabledSourceIds.mapNotNull { AlertSourceCatalog.byId(it) }

    fun applyWhitelist(input: List<AlertItem>): List<AlertItem> {
        if (!prefs.whitelistEnabled || prefs.whitelist.isEmpty()) return input
        val words = prefs.whitelist
        return input.filter { a ->
            val txt = (a.title + " " + (a.summary ?: "")).lowercase()
            words.any { txt.contains(it) }
        }
    }

    suspend fun fetch() {
        busy = true
        val svc = AlertsService().apply {
            sources = effectiveSources().map { it.url }
            maxPerSource = 40
        }
        val res = runCatching { svc.fetchAll() }.getOrElse { emptyList() }
        list = applyWhitelist(res)
        busy = false
    }

    // Auto refresh when settings affecting results change
    LaunchedEffect(prefs.enabledSourceIds, prefs.whitelist, prefs.whitelistEnabled) { fetch() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Alerte cibernetice") },
                actions = {
                    IconButton(onClick = { scope.launch { fetch() } }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reîncarcă")
                    }
                    IconButton(onClick = { showSheet = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Surse & filtre")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .padding(pad)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header actions (clear & explicit)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Notifications one-click toggle
                val notifOn = prefs.pushEnabled
                Button(
                    onClick = {
                        scope.launch {
                            val newState = !notifOn
                            AlertsPrefs.setPushEnabled(ctx, newState)
                            if (newState) AlertsWorker.schedule(ctx) else AlertsWorker.cancel(ctx)
                        }
                    }
                ) {
                    Icon(
                        if (notifOn) Icons.Filled.NotificationsActive else Icons.Filled.Notifications,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (notifOn) "Notificări: PORNITE" else "Pornește notificări")
                }

                OutlinedButton(onClick = { showSheet = true }) {
                    Icon(Icons.Filled.Settings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Surse & filtre")
                }

                OutlinedButton(onClick = { scope.launch { fetch() } }) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Reîncarcă")
                }
            }

            // Small info chip when whitelist is active
            if (prefs.whitelistEnabled && prefs.whitelist.isNotEmpty()) {
                AssistChip(
                    onClick = { showSheet = true },
                    label = { Text("Whitelist activă (${prefs.whitelist.size} cuv.)") }
                )
            }

            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list, key = { it.id }) { item -> AlertCard(item) }
            }
        }
    }

    if (showSheet) {
        AlertsSettingsSheet(
            initialSelected = prefs.enabledSourceIds,
            whitelist = prefs.whitelist,
            whitelistEnabled = prefs.whitelistEnabled,
            onDismiss = { showSheet = false },
            onSave = { selected, words, wlEnabled ->
                // Persist and refresh
                scope.launch {
                    AlertsPrefs.setEnabledSources(ctx, selected)
                    AlertsPrefs.setWhitelist(ctx, words)
                    AlertsPrefs.setWhitelistEnabled(ctx, wlEnabled)
                    fetch()
                }
                showSheet = false
            }
        )
    }
}

@Composable
private fun AlertCard(item: AlertItem) {
    val ctx = LocalContext.current
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            val meta = listOfNotNull(item.source, item.date?.takeIf { it.isNotBlank() }).joinToString(" • ")
            if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelMedium)
            item.summary?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            item.link?.let { href ->
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { openBrowser(ctx, href) }) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Deschide")
                }
            }
        }
    }
}

private fun openBrowser(ctx: android.content.Context, url: String) {
    try {
        val intent = android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse(url)
        )
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    } catch (_: Exception) { /* ignore */ }
}
