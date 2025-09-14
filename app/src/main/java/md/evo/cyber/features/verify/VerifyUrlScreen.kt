package md.evo.cyber.features.verify

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import md.evo.cyber.core.reputation.MultiSourceScanner
import md.evo.cyber.core.reputation.ScanBundle
import md.evo.cyber.core.reputation.SourceResult
import md.evo.cyber.core.reputation.SourceKind     // ✅ from reputation
import md.evo.cyber.core.reputation.Verdict       // ✅ from reputation
import md.evo.cyber.ui.components.BigActionButton
import md.evo.cyber.ui.theme.EvoPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifyUrlScreen(onHome: () -> Unit = {}) {
    val scope = rememberCoroutineScope()

    var url by remember { mutableStateOf("") }
    var includeDetails by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var step by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var bundle by remember { mutableStateOf<ScanBundle?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Verificare link") },
                navigationIcon = { IconButton(onClick = onHome) { Icon(Icons.Filled.Home, null) } }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).padding(16.dp).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Introduceți URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includeDetails, onCheckedChange = { includeDetails = it })
                    Text("Include detalii tehnice")
                }
            }
            item {
                BigActionButton(
                    text = "Verifică",
                    enabled = url.isNotBlank(),
                    loading = busy
                ) {
                    busy = true
                    error = null
                    bundle = null
                    step = "Trimitere către servicii…"
                    scope.launch {
                        try {
                            val b = withContext(Dispatchers.IO) {   // ✅ run on IO
                                MultiSourceScanner.scanUrlAll(url.trim(), includeDetails)
                            }
                            bundle = b
                            step = "Gata."
                        } catch (t: Throwable) {
                            error = t.message?.ifBlank { t.javaClass.simpleName } ?: t.javaClass.simpleName
                        } finally {
                            busy = false
                        }
                    }
                }
            }

            if (busy) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(step ?: "Se analizează…")
                    }
                }
            }

            error?.let { msg -> item { Text(msg, color = MaterialTheme.colorScheme.error) } }

            bundle?.let { b ->
                item { OverallCardUrl(b.overall) }
                items(b.results) { r -> SourceCardUrl(r) }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

/* ---------- UI helpers ---------- */

@Composable
private fun OverallCardUrl(verdict: Verdict) {
    val (bg, fg, label) = when (verdict) {
        Verdict.MALICIOUS  -> Triple(EvoPalette.StrongRed.copy(alpha = 0.18f),  EvoPalette.StrongRed,  "PERICULOS, NU DESCHIDE!!!")
        Verdict.SUSPICIOUS -> Triple(EvoPalette.WarnYellow.copy(alpha = 0.18f), EvoPalette.WarnYellow,"SUSPICIOS")
        Verdict.SAFE       -> Triple(EvoPalette.StrongGreen.copy(alpha = 0.18f),EvoPalette.StrongGreen,"SIGUR, POTI DESCHIDE IN SIGURANTA")
        Verdict.UNKNOWN    -> Triple(MaterialTheme.colorScheme.surfaceVariant,   MaterialTheme.colorScheme.onSurfaceVariant,"NECUNOSCUT")
    }
    ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = bg)) {
        Text(
            text = "Rezultat general: $label",
            modifier = Modifier.padding(16.dp),
            color = fg,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SourceCardUrl(res: SourceResult) {
    val (bg, fg) = verdictColors(res.verdict)

    val verdictText = when (res.verdict) {
        Verdict.MALICIOUS  -> "PERICULOS"
        Verdict.SUSPICIOUS -> "SUSPICIOS"
        Verdict.SAFE       -> "SIGUR"
        Verdict.UNKNOWN    -> "NECUNOSCUT"
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = bg)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(text = sourceName(res.source), color = fg, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(text = verdictText, color = fg, fontWeight = FontWeight.Bold)

            if (!res.summary.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(text = res.summary!!, color = fg)
            }
            if (!res.detailsUrl.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(text = res.detailsUrl!!, color = EvoPalette.InfoBlue)
            }
            if (!res.error.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(text = "Eroare: ${res.error}", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun verdictColors(v: Verdict) = when (v) {
    Verdict.SAFE       -> EvoPalette.StrongGreen.copy(alpha = 0.18f) to EvoPalette.StrongGreen
    Verdict.SUSPICIOUS -> EvoPalette.WarnYellow.copy(alpha = 0.18f)  to EvoPalette.WarnYellow
    Verdict.MALICIOUS  -> EvoPalette.StrongRed.copy(alpha = 0.18f)   to EvoPalette.StrongRed
    Verdict.UNKNOWN    -> MaterialTheme.colorScheme.surfaceVariant   to MaterialTheme.colorScheme.onSurfaceVariant
}

private fun sourceName(kind: SourceKind): String = when (kind) {
    SourceKind.VirusTotal         -> "VirusTotal"
    SourceKind.GoogleSafeBrowsing -> "Google Safe Browsing"
    SourceKind.UrlScan            -> "urlscan.io"    // ✅ enum is UrlScan
    SourceKind.AnyRun             -> "Any.run"
}
