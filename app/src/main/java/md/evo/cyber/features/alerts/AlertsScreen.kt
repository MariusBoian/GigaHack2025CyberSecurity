package md.evo.cyber.features.alerts

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AlertsScreen() {
    // TODO: fetch from cyberevent.gov.md / stisc.gov.md (RSS/HTML)
    val demo = listOf(
        "Vulnerabilitate critică (CVE-2025-1234) – actualizați",
        "Campanie phishing – facturi false în numele instituțiilor publice"
    )
    var onlyWhitelisted by remember { mutableStateOf(true) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        FilterChip(selected = onlyWhitelisted, onClick = { onlyWhitelisted = !onlyWhitelisted },
            label = { Text("Doar surse whitelisted") })
        Spacer(Modifier.height(12.dp))
        LazyColumn {
            items(demo) { title ->
                ElevatedCard(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(title, Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
