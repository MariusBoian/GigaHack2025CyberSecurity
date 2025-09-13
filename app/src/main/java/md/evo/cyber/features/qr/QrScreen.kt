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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode // <-- constants live here
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QrScreen(
    onNavigateHome: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val camPermission = rememberPermissionState(Manifest.permission.CAMERA)

    var scanning by remember { mutableStateOf(true) }
    var lastResult by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    // Image picker for "Upload image"
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeFromImageUri(
                context = context,
                uri = uri,
                onSuccess = { txt -> lastResult = txt },
                onError = { err -> errorText = err }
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
                },
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (camPermission.status.isGranted) {
                // Bounded preview so it never overlaps the bottom bar
                Card(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth()
                        .aspectRatio(3f / 4f),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    CameraPreview(
                        enabled = scanning,
                        onText = { lastResult = it },
                        onError = { errorText = it }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FilledTonalButton(
                        modifier = Modifier.weight(1f),
                        onClick = { scanning = !scanning }
                    ) { Text(if (scanning) "Pause" else "Resume") }

                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = { imagePicker.launch(arrayOf("image/*")) }
                    ) { Text("Upload image") }
                }

                Spacer(Modifier.height(16.dp))

                lastResult?.let {
                    Text("Result: $it", modifier = Modifier.padding(horizontal = 16.dp))
                }
                errorText?.let {
                    Text(
                        "Error: $it",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            } else {
                Spacer(Modifier.height(24.dp))
                Text("Camera permission required to scan QR codes.")
                Spacer(Modifier.height(12.dp))
                Button(onClick = { camPermission.launchPermissionRequest() }) {
                    Text("Grant camera permission")
                }
            }
        }
    }
}

@Composable
private fun CameraPreview(
    enabled: Boolean,
    onText: (String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val scanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_AZTEC,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_PDF417
            )
            .build()
        BarcodeScanning.getClient(options)
    }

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

            // bind in a coroutine (await() needs kotlinx-coroutines-guava)
            scope.launch(Dispatchers.Main) {
                try {
                    val cameraProvider = cameraProviderFuture.await()

                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    analysis.setAnalyzer(executor) { imageProxy ->
                        if (!enabled) { imageProxy.close(); return@setAnalyzer }
                        val mediaImage = imageProxy.image
                        if (mediaImage == null) {
                            imageProxy.close(); return@setAnalyzer
                        }
                        val image = InputImage.fromMediaImage(
                            mediaImage, imageProxy.imageInfo.rotationDegrees
                        )
                        scanner.process(image)
                            .addOnSuccessListener { barcodes ->
                                barcodes.firstOrNull()?.rawValue?.let(onText)
                            }
                            .addOnFailureListener { e ->
                                onError(e.message ?: "Scan error")
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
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
}

private fun decodeFromImageUri(
    context: Context,
    uri: Uri,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    try {
        val image = InputImage.fromFilePath(context, uri)
        val scanner = BarcodeScanning.getClient()
        scanner.process(image)
            .addOnSuccessListener { list ->
                val txt = list.firstOrNull()?.rawValue
                if (txt.isNullOrBlank()) onError("No QR found in image")
                else onSuccess(txt)
            }
            .addOnFailureListener { e -> onError(e.message ?: "Decode failed") }
    } catch (t: Throwable) {
        onError(t.message ?: "Unsupported image")
    }
}
