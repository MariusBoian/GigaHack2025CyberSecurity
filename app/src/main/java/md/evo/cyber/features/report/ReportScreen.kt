package md.evo.cyber.features.report

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ReportScreen() {
    var anonymous by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row {
            Checkbox(checked = anonymous, onCheckedChange = { anonymous = it })
            Spacer(Modifier.width(8.dp)); Text("Trimite anonim")
        }
        if (!anonymous) {
            OutlinedTextField(name, { name = it }, label = { Text("Nume") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
        }
        OutlinedTextField(
            description, { description = it },
            label = { Text("Descriere incident") }, modifier = Modifier.fillMaxWidth().height(140.dp)
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { /* TODO: build JSON & POST to EVO endpoint; no local storage */ },
            enabled = description.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Trimite raport") }
    }
}
