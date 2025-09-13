package md.evo.cyber.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

private data class Tile(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val onClick: () -> Unit)

@Composable
fun HomeScreen(
    onOpenUrlVerify: () -> Unit,
    onOpenFileVerify: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenQr: () -> Unit,
    onOpenLearn: () -> Unit,
) {
    val tiles = listOf(
        Tile("Verificare URL", Icons.Default.FactCheck, onOpenUrlVerify),
        Tile("Verificare Fișier", Icons.Default.InsertDriveFile, onOpenFileVerify),
        Tile("Alerte Cyber", Icons.Default.RssFeed, onOpenAlerts),
        Tile("Raportare incident", Icons.Default.Report, onOpenReport),
        Tile("QR Scan", Icons.Default.QrCodeScanner, onOpenQr),
        Tile("Învățare", Icons.Default.School, onOpenLearn),
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(tiles) { tile -> TileCard(tile) }
    }
}

@Composable
private fun TileCard(tile: Tile) {
    val shape = MaterialTheme.shapes.large
    Surface(
        tonalElevation = 2.dp,
        shape = shape,
        modifier = Modifier
            .aspectRatio(1f)
            .clip(shape)
            .clickable(onClick = tile.onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(tile.icon, contentDescription = tile.title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(10.dp))
            Text(tile.title, style = MaterialTheme.typography.labelLarge)
        }
    }
}
