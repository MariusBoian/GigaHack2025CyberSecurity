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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { TopAppBar(title = { Text("Raportare incident") }) }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Anonim
            Row {
                Checkbox(checked = anonymous, onCheckedChange = { anonymous = it })
                Spacer(Modifier.width(8.dp))
                Text("Trimite anonim")
            }

            // Identitate (opțională)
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
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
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

            // Eroare (dacă e)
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

                    busy = true
                    scope.launch {
                        val ok = sendReport(payload)
                        busy = false
                        if (ok) {
                            // feedback + reset
                            snackbar.show("Raportul a fost trimis.")
                            name = ""; email = ""; description = ""; anonymous = false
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

            // (Opțional) Arată JSON-ul ce s-ar trimite – util la testare / demo
//            val preview = JsonUtils.prettyJson(
//                buildPayload(anonymous, name.trim(), email.trim(), description.trim())
//            )
//            if (preview != null) {
//                Text("Previzualizare JSON:")
//                Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
//                    Text(
//                        preview,
//                        modifier = Modifier.padding(12.dp),
//                        style = MaterialTheme.typography.bodySmall
//                    )
//                }
//            }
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
