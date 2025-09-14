package md.evo.cyber.features.report

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import md.evo.cyber.core.util.JsonUtils
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen() {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var anonymous by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // file attachment state
    var fileUri by remember { mutableStateOf<Uri?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        fileUri = uri
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { TopAppBar(title = { Text("Raportare incident") }) }
    ) { pad ->
        val scrollState = rememberScrollState()
        Column(
            Modifier
                .padding(pad)
                .padding(16.dp)
                .verticalScroll(scrollState),   // 👈 makes whole form scrollable
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Anonim
            Row {
                Checkbox(checked = anonymous, onCheckedChange = { anonymous = it })
                Spacer(Modifier.width(8.dp))
                Text("Trimite anonim")
            }

            // Identitate
            if (!anonymous) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nume") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Descriere
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Descriere incident") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            )

            // File attach
            OutlinedButton(
                onClick = { filePickerLauncher.launch("image/*") }, // only images
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Atașează imagine")
            }

            // Preview if selected
            fileUri?.let { uri ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                //    Text("Previzualizare imagine:", style = MaterialTheme.typography.bodyMedium)
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(uri)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Preview imagine atașată",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )
                }
            }

            // Eroare
            errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            // Trimitere
            Button(
                onClick = {
                    errorMsg = null
                    val valid = validateInput(anonymous, email, description)
                    if (valid != null) { errorMsg = valid; return@Button }

                    val payload = buildPayload(
                        anonymous = anonymous,
                        name = name.trim(),
                        email = email.trim(),
                        description = description.trim()
                    )
                    // fileUri will be uploaded separately

                    busy = true
                    scope.launch {
                        val ok = sendReport(payload)
                        busy = false
                        if (ok) {
                            snackbar.show("Raportul a fost trimis.")
                            name = ""; email = ""; description = ""; anonymous = false; fileUri = null
                        } else {
                            errorMsg = "Trimiterea a eșuat."
                        }
                    }
                },
                enabled = !busy && description.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp))
                else Text("Trimite raport")
            }
        }
    }
}

/* ---------- Validation / Payload / Network ---------- */

private fun validateInput(anonymous: Boolean, email: String, description: String): String? {
    if (description.isBlank()) return "Descrierea este obligatorie."
    if (!anonymous) {
        if (email.isBlank()) return "Emailul este obligatoriu sau bifați „Trimite anonim”."
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches())
            return "Email invalid."
    }
    return null
}

private fun buildPayload(
    anonymous: Boolean,
    name: String,
    email: String,
    description: String
): Map<String, Any?> {
    return mapOf(
        "anonymous" to anonymous,
        "report" to mapOf(
            "description" to description,
            "contact" to if (anonymous) null else mapOf("name" to name, "email" to email)
        ),
        // metadata utile în backend
        "client" to mapOf(
            "app" to "evo-cyber",
            "version" to "0.1",
            "platform" to "android"
        ),
        "timestamp" to System.currentTimeMillis()
    )
}

private suspend fun sendReport(payload: Map<String, Any?>): Boolean {
    // Prepares proper JSON
    val bodyJson = JSONObject(payload).toString()
    val media = "application/json".toMediaType()
    val body = bodyJson.toRequestBody(media)

    val req = Request.Builder()
        .url("https://192.168.10.10:443/report") // replace with your backend route
        .post(body)
        .build()

    // OkHttp client
    val client = OkHttpClient.Builder()
        .callTimeout(30, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .build()

    return try {
        client.newCall(req).execute().use { it.isSuccessful }
    } catch (_: Exception) {
        false
    }
}

/* Small helper for snackbar from Composables */
private suspend fun SnackbarHostState.show(msg: String) {
    showSnackbar(message = msg, withDismissAction = true)
}
