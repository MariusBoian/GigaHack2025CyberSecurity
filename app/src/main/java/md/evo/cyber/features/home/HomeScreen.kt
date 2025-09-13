package md.evo.cyber.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector

private data class Tile(
    val title: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun HomeScreen(
    onOpenUrlVerify: () -> Unit,
    onOpenFileVerify: () -> Unit,
    onOpenScreenshotVerify: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenQr: () -> Unit,
    onOpenLearn: () -> Unit,
) {
    val tiles = listOf(
        Tile("Verificare URL", Icons.Filled.FactCheck, onOpenUrlVerify),
        Tile("Verificare fișier", Icons.Filled.InsertDriveFile, onOpenFileVerify),
        Tile("Verificare screenshot (AI)", Icons.Filled.ImageSearch, onOpenScreenshotVerify),
        Tile("Alerte cyber", Icons.Filled.RssFeed, onOpenAlerts),
        Tile("Raportare incident", Icons.Filled.Report, onOpenReport),
        Tile("QR Scan", Icons.Filled.QrCodeScanner, onOpenQr),
        Tile("Învățare", Icons.Filled.School, onOpenLearn),
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items = tiles, key = { it.title }) { tile ->
            TileCard(tile)
        }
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
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = tile.icon,
                contentDescription = tile.title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .height(36.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(tile.title, style = MaterialTheme.typography.labelLarge)
        }
    }
}
