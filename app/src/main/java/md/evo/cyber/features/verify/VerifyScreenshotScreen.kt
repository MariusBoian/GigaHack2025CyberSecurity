package md.evo.cyber.features.verify

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import md.evo.cyber.BuildConfig
import md.evo.cyber.core.ai.OpenAiVisionClient
import md.evo.cyber.core.ai.PhishingAssessment
import md.evo.cyber.core.ai.Verdict

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifyScreenshotScreen(
    onBack: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PhishingAssessment?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        imageUri = uri
        result = null
        error = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Verificare screenshot cu AI") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .padding(pad)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Incarca un screenshot cu imaginea la un text suspicios",
                style = MaterialTheme.typography.bodyMedium
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                if (imageUri != null) {
                    Image(
                        painter = rememberAsyncImagePainter(model = imageUri),
                        contentDescription = "Screenshotul selectat",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("Nici o imagine selectata")
                }
            }


            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { picker.launch("image/*") }) {
                    Text("Alege Screenshot")
                }
                Button(
                    enabled = imageUri != null && !isAnalyzing,
                    onClick = {
                        val key = BuildConfig.OPENAI_API_KEY
                        if (key.isBlank()) {
                            error = "Lipseste cheia API OpenAI"
                            return@Button
                        }
                        isAnalyzing = true
                        error = null
                        result = null
                        scope.launch {
                            try {
                                val bytes = withContext(Dispatchers.IO) { readBytes(ctx, imageUri!!) }
                                val client = OpenAiVisionClient(apiKey = key)
                                val assessment = withContext(Dispatchers.IO) { client.assessScreenshot(bytes) }
                                result = assessment
                            } catch (e: Exception) {
                                error = e.message ?: "Unknown error"
                            } finally {
                                isAnalyzing = false
                            }
                        }
                    }
                ) {
                    if (isAnalyzing) CircularProgressIndicator(modifier = Modifier.size(18.dp))
                    else Text("Analyze with AI")
                }
            }

            error?.let { Text("Error: $it", color = MaterialTheme.colorScheme.error) }

            result?.let { r -> ResultCard(r) }

            Text(
                "Avertisment: Acest instrument utilizeaza AI si poate sa nu fie intotdeauna precis. Nu trimiteti imagini cu date cu caracter personal. Nu lua decizii critice bazate exclusiv pe acest rezultat.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun ResultCard(r: PhishingAssessment) {
    // Traffic-light colors
    val color = when (r.verdict) {
        Verdict.SAFE -> androidx.compose.ui.graphics.Color(0xFF2ECC71)       // Green
        Verdict.SUSPICIOUS -> androidx.compose.ui.graphics.Color(0xFFF1C40F) // Yellow
        Verdict.MALICIOUS -> androidx.compose.ui.graphics.Color(0xFFE74C3C)  // Red
        Verdict.UNKNOWN -> androidx.compose.ui.graphics.Color(0xFF95A5A6)    // Gray
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AssistChip(
                onClick = {},
                label = {
                    Text(
                        when (r.verdict) {
                            Verdict.SAFE -> "Sigur"
                            Verdict.SUSPICIOUS -> "Suspicios"
                            Verdict.MALICIOUS -> "Malitios"
                            Verdict.UNKNOWN -> "Necunoscut"
                        }
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    labelColor = color,
                    containerColor = color.copy(alpha = 0.12f)
                )
            )

            LinearProgressIndicator(
                progress = (r.rating / 100f),
                modifier = Modifier.fillMaxWidth()
            )
            Text("Scor: ${r.rating}/100")

            if (r.rationale.isNotBlank()) Text("Why: ${r.rationale}")
            if (r.indicators.isNotEmpty()) {
                Text("Indicatori:")
                r.indicators.forEach { Text("• $it") }
            }
            if (r.recommendedActions.isNotEmpty()) {
                Text("Actiuni Recomandate:")
                r.recommendedActions.forEach { Text("• $it") }
            }


            when (r.verdict) {
                Verdict.MALICIOUS ->
                    Text("Nu interactionati, inchideti si raportati.", color = androidx.compose.ui.graphics.Color(0xFFE74C3C))
                Verdict.SUSPICIOUS ->
                    Text("Aveti grija, mai verificati cu alte surse pentru a fi siguri.", color = androidx.compose.ui.graphics.Color(0xFFF39C12))
                else -> {}
            }
        }
    }
}

private fun readBytes(ctx: Context, uri: Uri): ByteArray =
    ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Nu sa putut citi imaginea incarcata")