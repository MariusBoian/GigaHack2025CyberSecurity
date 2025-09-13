// app/src/main/java/md/evo/cyber/ui/components/BigActionButton.kt
package md.evo.cyber.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun BigActionButton(
    text: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Button(
            onClick = onClick,
            enabled = enabled && !loading,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .padding(vertical = 8.dp)
                .height(54.dp)
        ) {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(34.dp)
                    .align(Alignment.Center)
            )
        }
    }
}
