package md.evo.cyber.features.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import md.evo.cyber.ui.theme.Gray200
import md.evo.cyber.ui.theme.Gray800
import md.evo.cyber.ui.theme.StrongGreen
import md.evo.cyber.ui.theme.StrongRed

/* ---------- model ---------- */

data class Tile(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

/* ---------- screen ---------- */

@Composable
fun HomeScreen(
    onOpenUrlVerify: () -> Unit,
    onOpenFileVerify: () -> Unit,
    onOpenScreenshotVerify: () -> Unit,   // AI screenshot
    onOpenAlerts: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenQr: () -> Unit,
    onOpenLearn: () -> Unit,
) {
    // set -1 to disable spotlight by default
    var tutorialStep by rememberSaveable { mutableStateOf(0) }

    val tiles = remember {
        listOf(
            Tile(
                "Verificare URL",
                "Analizează linkuri cu servicii ca VirusTotal & Google Safe Browsing.",
                Icons.Filled.FactCheck,
                onOpenUrlVerify
            ),
            Tile(
                "Verificare Fișier",
                "Încarcă un fișier suspect pentru analiză automată.",
                Icons.Filled.InsertDriveFile,
                onOpenFileVerify
            ),
            Tile(
                "Verificare Screenshot (AI)",
                "Încarcă o captură (email/site/mesaj) și obține evaluare de phishing.",
                Icons.Filled.Image,
                onOpenScreenshotVerify
            ),
            Tile(
                "Alerte Cyber",
                "Alerte din surse oficiale (cyberevent.gov.md, stisc.gov.md).",
                Icons.Filled.RssFeed,
                onOpenAlerts
            ),
            Tile(
                "Raportare incident",
                "Trimite rapid un raport cu date esențiale & atașamente.",
                Icons.Filled.Report,
                onOpenReport
            ),
            Tile(
                "QR Scan",
                "Scanează coduri QR; linkul este verificat automat.",
                Icons.Filled.QrCodeScanner,
                onOpenQr
            ),
            Tile(
                "Învățare",
                "Micro-învățare + test cu punctaj & feedback.",
                Icons.Filled.School,
                onOpenLearn
            )
        )
    }

    // track tile bounds (for transparent “hole”)
    val tileBounds = remember { mutableStateMapOf<Int, Rect>() }

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(
                items = tiles,
                key = { index, _ -> index }
            ) { index, tile ->
                val isHighlighted = index == tutorialStep
                TileCard(
                    index = index,
                    tile = tile,
                    isHighlighted = isHighlighted,
                    onBounds = { rect -> tileBounds[index] = rect },
                    modifier = if (isHighlighted) {
                        Modifier
                            .offset(y = (-6).dp)    // small lift
                            .zIndex(1f)
                    } else Modifier
                )
            }
        }

        // spotlight overlay
        if (tutorialStep in tiles.indices) {
            val hole = tileBounds[tutorialStep]
            if (hole != null) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .zIndex(2f)
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                ) {
                    drawRect(Color.Black.copy(alpha = 0.60f))
                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = hole.topLeft,
                        size = Size(hole.width, hole.height),
                        cornerRadius = CornerRadius(20f, 20f),
                        blendMode = BlendMode.Clear
                    )
                }
            }

            TutorialOverlay(
                tile = tiles[tutorialStep],
                step = tutorialStep,
                totalSteps = tiles.size,
                onNext = { if (tutorialStep < tiles.lastIndex) tutorialStep++ else tutorialStep = -1 },
                onPrev = { if (tutorialStep > 0) tutorialStep-- },
                onCancel = { tutorialStep = -1 }
            )
        }
    }
}

/* ---------- card ---------- */

@Composable
private fun TileCard(
    index: Int,
    tile: Tile,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    onBounds: (Rect) -> Unit = {}
) {
    val shape = MaterialTheme.shapes.large

    Surface(
        tonalElevation = 2.dp,
        shape = shape,
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .clickable(onClick = tile.onClick)
            .then(if (isHighlighted) Modifier.border(3.dp, StrongGreen, shape) else Modifier)
            .onGloballyPositioned { coords ->
                onBounds(coords.boundsInRoot())
            }
    ) {
        // center icon + text
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .padding(12.dp)
                    .fillMaxWidth()
            ) {
                Icon(
                    tile.icon,
                    contentDescription = tile.title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.labelMedium, // was labelLarge
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 3, // was 2
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/* ---------- tutorial overlay ---------- */

@Composable
private fun TutorialOverlay(
    tile: Tile,
    step: Int,
    totalSteps: Int,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onCancel: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(3f)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = Gray800,
            tonalElevation = 8.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(tile.title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Text(tile.description, style = MaterialTheme.typography.bodyLarge, color = Gray200)

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onCancel) { Text("Anulează", color = StrongRed) }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (step > 0) OutlinedButton(onClick = onPrev) { Text("Înapoi", color = Gray200) }
                        Button(
                            onClick = onNext,
                            colors = ButtonDefaults.buttonColors(containerColor = StrongGreen)
                        ) {
                            Text(if (step == totalSteps - 1) "Finalizare" else "Următorul")
                        }
                    }
                }
            }
        }
    }
}
