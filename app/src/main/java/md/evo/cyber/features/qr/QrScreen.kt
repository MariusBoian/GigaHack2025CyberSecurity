package md.evo.cyber.features.qr

import android.Manifest
import android.content.Context
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import md.evo.cyber.core.reputation.MultiSourceScanner
import md.evo.cyber.core.reputation.ScanBundle
import md.evo.cyber.core.reputation.SourceResult
import md.evo.cyber.core.reputation.Verdict

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QrScreen(
    onNavigateHome: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val camPermission = rememberPermissionState(Manifest.permission.CAMERA)

    var cameraOpen by remember { mutableStateOf(false) }      // camera only while scanning
    var rawPayload by remember { mutableStateOf<String?>(null) }
    var extractedUrl by remember { mutableStateOf<String?>(null) }

    var includeDetails by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var step by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var bundle by remember { mutableStateOf<ScanBundle?>(null) }

    // Pick an image containing a QR
    val imageQrPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = decodeQrFromImage(ctx, uri)
                    rawPayload = text ?: "Nicio valoare QR în imagine."
                    extractedUrl = text?.let { extractUrlFromText(it) }
                    if (extractedUrl == null) {
                        errorText = "QR-ul nu conține un URL."
                    }
                } catch (t: Throwable) {
                    errorText = t.message ?: "Eroare la decodarea imaginii."
                }
            }
        }
    }

    // Pick an image containing printed links (OCR)
    val imageLinkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val url = extractUrlViaOcr(ctx, uri)
                    rawPayload = "(extras prin OCR din imagine)"
                    extractedUrl = url
                    if (url == null) errorText = "Nu am găsit un link în imagine."
                } catch (t: Throwable) {
                    errorText = t.message ?: "Eroare la OCR."
                }
            }
        }
    }

    // Auto-run analysis when a URL is found
    LaunchedEffect(extractedUrl) {
        if (!busy && extractedUrl != null) {
            runUrlScan(
                scope = scope,
                url = extractedUrl!!,
                includeDetails = includeDetails,
                setBusy = { busy = it },
                setStep = { step = it },
                setError = { errorText = it },
                setBundle = { bundle = it }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("QR Scanner") },
                navigationIcon = {
                    IconButton(onClick = { onNavigateHome?.invoke() }) {
                        Icon(Icons.Filled.Home, contentDescription = "Home")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(16.dp)
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            errorText = null
                            if (!camPermission.status.isGranted) {
                                camPermission.launchPermissionRequest()
                                return@Button
                            }
                            cameraOpen = !cameraOpen
                            if (cameraOpen) {
                                bundle = null
                                step = null
                                rawPayload = null
                                extractedUrl = null
                                errorText = null
                            }
                        }
                    ) {
                        Text(text = if (cameraOpen) "Oprește camera" else "Scanează QR")
                    }

                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = { imageQrPicker.launch(arrayOf("image/*")) }
                    ) {
                        Text("Imagine QR")
                    }

                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = { imageLinkPicker.launch(arrayOf("image/*")) }
                    ) {
                        Text("Imagine cu link")
                    }
                }
            }

            // Camera – afișată numai cât timp scanezi
            if (cameraOpen && camPermission.status.isGranted) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 4f),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        CameraPreview(
                            enabled = cameraOpen,
                            onBarcode = { bc ->
                                val text = when (bc.valueType) {
                                    Barcode.TYPE_URL -> bc.url?.url
                                    else -> bc.rawValue
                                }
                                if (!text.isNullOrBlank()) {
                                    rawPayload = text
                                    extractedUrl = extractUrlFromText(text)
                                    cameraOpen = false // close after one scan
                                }
                            },
                            onError = { msg ->
                                errorText = msg
                                cameraOpen = false
                            }
                        )
                    }
                }
            }

            rawPayload?.let { payload ->
                item {
                    Text("Payload decodat:", fontWeight = FontWeight.SemiBold)
                    Text(payload)
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includeDetails, onCheckedChange = { includeDetails = it })
                    Text("Include detalii tehnice")
                }
            }

            if (extractedUrl != null) {
                item {
                    Button(
                        enabled = !busy,
                        onClick = {
                            runUrlScan(
                                scope = scope,
                                url = extractedUrl!!,
                                includeDetails = includeDetails,
                                setBusy = { busy = it },
                                setStep = { step = it },
                                setError = { errorText = it },
                                setBundle = { bundle = it }
                            )
                        }
                    ) { Text(if (busy) "Se analizează…" else "Analizează linkul") }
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

            errorText?.let { e ->
                item {
                    Text(e, color = MaterialTheme.colorScheme.error)
                }
            }

            bundle?.let { b ->
                item { OverallCardFromVerdict(b.overall) }
                items(b.results) { r ->
                    SourceCardFromResult(r)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                bundle = null
                                errorText = null
                                rawPayload = null
                                extractedUrl = null
                            }
                        ) { Text("Curăță") }

                        if (extractedUrl != null) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = { openBrowser(ctx, extractedUrl!!) }
                            ) { Text("Deschide linkul") }
                        }
                    }
                }
            }
        }
    }
}

/* ---------- Camera preview (temporary) ---------- */

@Composable
private fun CameraPreview(
    enabled: Boolean,
    onBarcode: (Barcode) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    // Ținem un ref la provider ca să-l putem închide la dispose
    val providerRef = remember { mutableStateOf<ProcessCameraProvider?>(null) }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            PreviewView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { previewView ->
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val executor = ContextCompat.getMainExecutor(context)

            scope.launch(Dispatchers.Main) {
                try {
                    val cameraProvider = cameraProviderFuture.await()
                    providerRef.value = cameraProvider

                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    analysis.setAnalyzer(executor) { imageProxy ->
                        if (!enabled) { imageProxy.close(); return@setAnalyzer }
                        val mediaImage = imageProxy.image ?: run { imageProxy.close(); return@setAnalyzer }
                        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

                        BarcodeScanning.getClient().process(image)
                            .addOnSuccessListener { list ->
                                list.firstOrNull { it.rawValue != null || it.url?.url != null }?.let(onBarcode)
                            }
                            .addOnFailureListener { e -> onError(e.message ?: "Scan error") }
                            .addOnCompleteListener { imageProxy.close() }
                    }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                } catch (t: Throwable) {
                    onError(t.message ?: "Camera error")
                }
            }
        }
    )

    // Unbind când Composable-ul iese din compoziție
    DisposableEffect(Unit) {
        onDispose { providerRef.value?.unbindAll() }
    }
}

/* ---------- Decode / OCR helpers ---------- */

private suspend fun decodeQrFromImage(context: Context, uri: Uri): String? {
    val image = InputImage.fromFilePath(context, uri)
    val result = BarcodeScanning.getClient().process(image).await()
    return result.firstOrNull { it.url?.url != null || it.rawValue != null }?.let {
        it.url?.url ?: it.rawValue
    }
}

private suspend fun extractUrlViaOcr(context: Context, uri: Uri): String? {
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    val image = InputImage.fromFilePath(context, uri)
    val text = recognizer.process(image).await().text ?: return null
    return extractUrlFromText(text)
}

private val URL_REGEX =
    Regex("""((https?://)?([\w-]+\.)+[a-zA-Z]{2,}(/[^\s]*)?)""", RegexOption.IGNORE_CASE)

private fun extractUrlFromText(text: String): String? {
    val m = URL_REGEX.find(text) ?: return null
    val raw = m.value.trim()
    return if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw
    else "http://$raw"
}

/* ---------- Run reputation scan + small UI cards ---------- */

private fun runUrlScan(
    scope: CoroutineScope,
    url: String,
    includeDetails: Boolean,
    setBusy: (Boolean) -> Unit,
    setStep: (String?) -> Unit,
    setError: (String?) -> Unit,
    setBundle: (ScanBundle?) -> Unit
) {
    setBusy(true)
    setError(null)
    setBundle(null)
    setStep("Trimitere către servicii…")
    scope.launch(Dispatchers.IO) {
        try {
            val res = MultiSourceScanner.scanUrlAll(url.trim(), includeDetails)
            launch(Dispatchers.Main) {
                setBundle(res)
                setStep("Gata.")
            }
        } catch (t: Throwable) {
            launch(Dispatchers.Main) { setError(t.message ?: "Eroare necunoscută") }
        } finally {
            launch(Dispatchers.Main) { setBusy(false) }
        }
    }
}

@Composable
private fun OverallCardFromVerdict(verdict: Verdict) {
    val (bg, fg, label) = when (verdict) {
        Verdict.MALICIOUS  -> Triple(
            MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
            MaterialTheme.colorScheme.error,
            "PERICULOS"
        )
        Verdict.SUSPICIOUS -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.18f),
            MaterialTheme.colorScheme.tertiaryContainer,
            "SUSPICIOS"
        )
        Verdict.SAFE       -> Triple(
            Color(0xFF2ECC71).copy(alpha = 0.18f),
            Color(0xFF2ECC71),
            "SIGUR"
        )
        Verdict.UNKNOWN    -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "NECUNOSCUT"
        )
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
private fun SourceCardFromResult(res: SourceResult) {
    val (bg, fg) = when (res.verdict) {
        Verdict.SAFE ->
            Color(0xFF2ECC71).copy(alpha = 0.18f) to Color(0xFF2ECC71)
        Verdict.SUSPICIOUS ->
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.18f) to
                    MaterialTheme.colorScheme.tertiaryContainer
        Verdict.MALICIOUS ->
            MaterialTheme.colorScheme.error.copy(alpha = 0.18f) to
                    MaterialTheme.colorScheme.error
        Verdict.UNKNOWN ->
            MaterialTheme.colorScheme.surfaceVariant to
                    MaterialTheme.colorScheme.onSurfaceVariant
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = bg)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                when (res.source) {
                    md.evo.cyber.core.reputation.SourceKind.VirusTotal        -> "VirusTotal"
                    md.evo.cyber.core.reputation.SourceKind.GoogleSafeBrowsing-> "Google Safe Browsing"
                    md.evo.cyber.core.reputation.SourceKind.UrlScan           -> "urlscan.io"
                    md.evo.cyber.core.reputation.SourceKind.AnyRun            -> "Any.run"
                },
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                when (res.verdict) {
                    Verdict.MALICIOUS  -> "PERICULOS"
                    Verdict.SUSPICIOUS -> "SUSPICIOS"
                    Verdict.SAFE       -> "SIGUR"
                    Verdict.UNKNOWN    -> "NECUNOSCUT"
                },
                color = fg,
                fontWeight = FontWeight.Bold
            )
            res.summary?.let { Spacer(Modifier.height(6.dp)); Text(it, color = fg) }
            res.detailsUrl?.let { url ->
                Spacer(Modifier.height(6.dp))
                Text(url, color = MaterialTheme.colorScheme.primary)
            }
            res.error?.let {
                Spacer(Modifier.height(6.dp))
                Text("Eroare: $it", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun openBrowser(ctx: Context, url: String) {
    try {
        val intent = android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse(url)
        )
        ctx.startActivity(intent)
    } catch (_: Exception) { /* ignore */ }
}
