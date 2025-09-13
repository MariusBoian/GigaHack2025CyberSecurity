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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import md.evo.cyber.ui.theme.*

data class Tile(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun HomeScreen(
    onOpenUrlVerify: () -> Unit,
    onOpenFileVerify: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenQr: () -> Unit,
    onOpenLearn: () -> Unit,
) {
    var tutorialStep by rememberSaveable { mutableStateOf(0) }

    val tiles = listOf(
        Tile(
            "Verificare URL",
            "Introduceți o adresă web suspectă pentru analiză. Link-ul va fi verificat printr-un serviciu public (ex. VirusTotal, Google Safe Browsing) și veți primi un verdict clar: Sigur, Suspicios sau Periculos.",
            Icons.Default.FactCheck,
            onOpenUrlVerify
        ),
        Tile(
            "Verificare Fișier",
            "Încărcați un fișier suspect (ex. document, imagine). Acesta va fi analizat automat printr-un serviciu de securitate, iar rezultatul va indica dacă este curat sau conține amenințări.",
            Icons.Default.InsertDriveFile,
            onOpenFileVerify
        ),
        Tile(
            "Alerte Cyber",
            "Consultați ultimele alerte și știri oficiale despre amenințări cibernetice, vulnerabilități și riscuri. Informațiile sunt preluate din surse guvernamentale (cyberevent.gov.md, stisc.gov.md).",
            Icons.Default.RssFeed,
            onOpenAlerts
        ),
        Tile(
            "Raportare incident",
            "Trimiteți rapid un raport privind un incident de securitate. Completați un formular simplu cu datele de contact, descrierea și atașați fișiere relevante (imagini, capturi de ecran).",
            Icons.Default.Report,
            onOpenReport
        ),
        Tile(
            "QR Scan",
            "Scanați coduri QR în siguranță. Link-ul extras este verificat automat pentru a detecta potențiale site-uri periculoase înainte de a fi accesat.",
            Icons.Default.QrCodeScanner,
            onOpenQr
        ),
        Tile(
            "Învățare",
            "Participați la module interactive de micro-învățare pe teme de securitate cibernetică. Testele oferă punctaj și feedback pentru a vă ajuta să navigați mai sigur online.",
            Icons.Default.School,
            onOpenLearn
        )
    )

    Box(modifier = Modifier.fillMaxSize()) {
        val tileBounds = remember { mutableStateMapOf<Int, Rect>() }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(tiles) { index, tile ->
                val isHighlighted = index == tutorialStep
                TileCard(
                    tile = tile,
                    isHighlighted = isHighlighted,
                    modifier = if (isHighlighted) {
                        Modifier
                            .offset(y = (-6).dp) // move upwards
                            .zIndex(1f) // bring on top
                    } else {
                        Modifier
                    }
                )
            }


        }

        if (tutorialStep in tiles.indices) {
            val rect = tileBounds[tutorialStep]
            if (rect != null) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer(alpha = 0.99f) // required for BlendMode.Clear
                ) {
                    // dark overlay
                    drawRect(Color.Black.copy(alpha = 0.6f))

                    // clear highlight over the selected tile
                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = Offset(rect.left, rect.top),
                        size = Size(rect.width, rect.height), // <- properties, not functions
                        cornerRadius = CornerRadius(20f, 20f),
                        blendMode = BlendMode.Clear
                    )

                }
            }

            TutorialOverlay(
                tile = tiles[tutorialStep],
                step = tutorialStep,
                totalSteps = tiles.size,
                onNext = {
                    if (tutorialStep < tiles.lastIndex) tutorialStep++ else tutorialStep = -1
                },
                onPrev = { if (tutorialStep > 0) tutorialStep-- },
                onCancel = { tutorialStep = -1 }
            )
        }
    }
    }

@Composable
fun TileCard(
    tile: Tile,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false
) {
    val shape = MaterialTheme.shapes.large

    Surface(
        tonalElevation = 2.dp,
        shape = shape,
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .clickable(onClick = tile.onClick)
            .then(
                if (isHighlighted) Modifier.border(
                    width = 3.dp,
                    color = StrongGreen,
                    shape = shape
                ) else Modifier
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                tile.icon,
                contentDescription = tile.title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(tile.title, style = MaterialTheme.typography.labelLarge)
        }
    }
}



@Composable
    fun TutorialOverlay(
        tile: Tile,
        step: Int,
        totalSteps: Int = 6,
        onNext: () -> Unit,
        onPrev: () -> Unit,
        onCancel: () -> Unit
    ) {

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f)) // semi-transparent overlay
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
                            if (step > 0) {
                                OutlinedButton(onClick = onPrev) { Text("Înapoi", color = Gray200) }
                            }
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
