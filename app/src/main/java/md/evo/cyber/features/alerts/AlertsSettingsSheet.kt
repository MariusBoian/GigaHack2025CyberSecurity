package md.evo.cyber.features.alerts

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import md.evo.cyber.features.alerts.data.AlertSourceCatalog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsSettingsSheet(
    initialSelected: Set<String>,
    whitelist: List<String>,
    whitelistEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (selected: Set<String>, whitelist: List<String>, whitelistEnabled: Boolean) -> Unit
) {
    var selected by remember(initialSelected) { mutableStateOf(initialSelected.toMutableSet()) }
    var wlEnabled by remember(whitelistEnabled) { mutableStateOf(whitelistEnabled) }
    var wlText by remember(whitelist) { mutableStateOf(whitelist.joinToString(", ")) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("Surse de alerte", style = MaterialTheme.typography.titleMedium)
            AlertSourceCatalog.All.forEach { src ->
                val checked = src.id in selected
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(src.name, fontWeight = FontWeight.SemiBold)
                        Text(src.url, style = MaterialTheme.typography.labelSmall)
                    }
                    Switch(checked = checked, onCheckedChange = {
                        if (it) selected += src.id else selected -= src.id
                    })
                }
            }

            Divider()

            Text("Whitelist (filtrare conținut)", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = wlEnabled, onCheckedChange = { wlEnabled = it })
                Spacer(Modifier.width(8.dp))
                Text(if (wlEnabled) "Activă" else "Inactivă")
            }
            OutlinedTextField(
                value = wlText,
                onValueChange = { wlText = it },
                label = { Text("Cuvinte-cheie (separate prin virgulă)") },
                supportingText = { Text("Filtrarea nu ține cont de majuscule.") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Anulează") }
                Button(
                    onClick = {
                        val words = wlText
                            .split(',')
                            .map { it.trim().lowercase() }
                            .filter { it.isNotEmpty() }
                        onSave(selected, words, wlEnabled)
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Salvează și aplică") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
