package md.evo.cyber.features.verify

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import md.evo.cyber.core.reputation.MultiSourceScanner
import md.evo.cyber.core.reputation.ScanBundle
import md.evo.cyber.core.reputation.SourceKind
import md.evo.cyber.core.reputation.SourceResult
import md.evo.cyber.core.reputation.Verdict
import md.evo.cyber.ui.components.BigActionButton
import md.evo.cyber.ui.theme.EvoPalette
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifyFileScreen(onHome: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedName by remember { mutableStateOf<String?>(null) }
    var hashOnly by remember { mutableStateOf(true) }
    var includeDetails by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var bundle by remember { mutableStateOf<ScanBundle?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pickedUri = uri
        pickedName = uri?.let { MultiSourceScanner.fileNameFromUri(ctx.contentResolver, it) }
        bundle = null
        error = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Verificare fișier") },
                navigationIcon = {
                    IconButton(onClick = onHome) { Icon(Icons.Filled.Home, contentDescription = "Acasă") }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .padding(pad)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "Pentru fișiere sensibile recomandăm „Trimite doar hash”. Astfel, nu încărcăm conținutul pe servere publice.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            item {
                OutlinedButton(onClick = { pickFile.launch("*/*") }) { Text("Alege fișier…") }
            }
            if (pickedName != null) {
                item {
                    Text(
                        text = "Fișier selectat: $pickedName",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hashOnly, onCheckedChange = { hashOnly = it })
                    Text("Trimite doar hash (recomandat)")
                }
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
                    enabled = pickedUri != null,
                    loading = running
                ) {
                    val uri = pickedUri ?: return@BigActionButton
                    running = true
                    bundle = null
                    error = null
                    scope.launch {
                        try {
                            val res = withContext(Dispatchers.IO) {
                                if (hashOnly) {
                                    val sha = ctx.contentResolver.openInputStream(uri)!!.use {
                                        MultiSourceScanner.sha256Of(it)
                                    }
                                    MultiSourceScanner.scanHashAll(sha, includeDetails)
                                } else {
                                    val tmp = copyUriToCache(ctx, uri, pickedName ?: "upload.bin")
                                    MultiSourceScanner.uploadAndScanAll(
                                        tmp,
                                        guessMime(pickedName),
                                        includeDetails
                                    )
                                }
                            }
                            bundle = res
                        } catch (t: Throwable) {
                            error = t.message ?: "Eroare necunoscută"
                        } finally {
                            running = false
                        }
                    }
                }
            }

            error?.let { msg ->
                item { Text("Eroare: $msg", color = MaterialTheme.colorScheme.error) }
            }

            bundle?.let { b ->
                item { OverallCardFile(b) }
                items(b.results) { r -> SourceCardFile(LocalContext.current, r) }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

/* ---------- UI helpers ---------- */

@Composable
private fun OverallCardFile(b: ScanBundle) {
    val (container, textColor, label) = when (b.overall) {
        Verdict.MALICIOUS  -> Triple(EvoPalette.StrongRed.copy(alpha = 0.18f),    EvoPalette.StrongRed,    "PERICULOS")
        Verdict.SUSPICIOUS -> Triple(EvoPalette.WarnYellow.copy(alpha = 0.18f),   EvoPalette.WarnYellow,   "SUSPICIOS")
        Verdict.SAFE       -> Triple(EvoPalette.StrongGreen.copy(alpha = 0.18f),  EvoPalette.StrongGreen,  "SIGUR")
        Verdict.UNKNOWN    -> Triple(MaterialTheme.colorScheme.surfaceVariant,    MaterialTheme.colorScheme.onSurfaceVariant, "NECUNOSCUT")
    }
    ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = container)) {
        Column(Modifier.padding(16.dp)) {
            Text("Rezultat pentru: ${b.inputLabel}", fontWeight = FontWeight.SemiBold, color = textColor)
            Spacer(Modifier.height(8.dp))
            Text("Per ansamblu: $label", color = textColor, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SourceCardFile(ctx: Context, res: SourceResult) {
    val (bg, fg) = verdictColors(res.verdict)
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = bg)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(sourceLabel(res.source), fontWeight = FontWeight.SemiBold, color = fg)
            Spacer(Modifier.height(4.dp))
            Text(verdictLabel(res.verdict), color = fg, fontWeight = FontWeight.SemiBold)
            res.summary?.let { Spacer(Modifier.height(6.dp)); Text(it, color = fg) }
            res.detailsUrl?.let { url ->
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { openBrowser(ctx, url) }) {
                    Text("Detalii", color = fg, fontWeight = FontWeight.SemiBold)
                }
            }
            res.error?.let { Spacer(Modifier.height(6.dp)); Text("Eroare: $it", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun verdictColors(v: Verdict): Pair<Color, Color> = when (v) {
    Verdict.SAFE       -> EvoPalette.StrongGreen.copy(alpha = 0.18f)  to EvoPalette.StrongGreen
    Verdict.SUSPICIOUS -> EvoPalette.WarnYellow.copy(alpha = 0.18f)   to EvoPalette.WarnYellow
    Verdict.MALICIOUS  -> EvoPalette.StrongRed.copy(alpha = 0.18f)    to EvoPalette.StrongRed
    Verdict.UNKNOWN    -> MaterialTheme.colorScheme.surfaceVariant     to MaterialTheme.colorScheme.onSurfaceVariant
}

/* ---------- non-composable helpers ---------- */

private fun copyUriToCache(ctx: Context, uri: Uri, name: String): File {
    val out = File(ctx.cacheDir, "upload_$name")
    ctx.contentResolver.openInputStream(uri).use { ins ->
        FileOutputStream(out).use { outs -> ins?.copyTo(outs) }
    }
    return out
}

private fun openBrowser(ctx: Context, url: String) {
    try {
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        ctx.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(ctx, "Nu pot deschide linkul.", Toast.LENGTH_SHORT).show()
    }
}

private fun guessMime(name: String?): String {
    val lower = name?.lowercase() ?: return "application/octet-stream"
    return when {
        lower.endsWith(".apk") -> "application/vnd.android.package-archive"
        lower.endsWith(".exe") -> "application/vnd.microsoft.portable-executable"
        lower.endsWith(".pdf") -> "application/pdf"
        lower.endsWith(".zip") -> "application/zip"
        else -> "application/octet-stream"
    }
}

private fun sourceLabel(k: SourceKind) = when (k) {
    SourceKind.VirusTotal -> "VirusTotal"
    SourceKind.GoogleSafeBrowsing -> "Google Safe Browsing"
    SourceKind.UrlScan -> "urlscan.io"
    SourceKind.AnyRun -> "Any.run"
}

private fun verdictLabel(v: Verdict) = when (v) {
    Verdict.SAFE -> "SIGUR"; Verdict.SUSPICIOUS -> "SUSPICIOS"; Verdict.MALICIOUS -> "PERICULOS"; Verdict.UNKNOWN -> "NECUNOSCUT"
}
