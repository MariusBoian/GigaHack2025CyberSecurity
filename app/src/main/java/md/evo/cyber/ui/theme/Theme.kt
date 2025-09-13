package md.evo.cyber.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Brand palette from your swatch:
 * #1F1F1F, #434690, #514B9B, #7D33B7, #3556E0, #4983A0,
 * #C1DECB, #C1D9F2, #DBD6F3, #EEEEEE
 */
object EvoPalette {
    // Neutrals / Brand
    val BaseDark   = Color(0xFF1F1F1F) // background & surface
    val BaseLight  = Color(0xFFEEEEEE) // text/icons on dark
    val Indigo500  = Color(0xFF434690)
    val Indigo400  = Color(0xFF514B9B)
    val Purple400  = Color(0xFF7D33B7)
    val Blue500    = Color(0xFF3556E0)
    val Teal500    = Color(0xFF4983A0)
    val Mint200    = Color(0xFFC1DECB)
    val Blue100    = Color(0xFFC1D9F2)
    val Lavender100= Color(0xFFDBD6F3)

    // Semantic (kept for verdict/status UI)
    val StrongRed    = Color(0xFFFF4D4D)
    val StrongGreen  = Color(0xFF22C55E)
    val WarnYellow   = Color(0xFFFFC107)
    val InfoBlue     = Blue500
}

private val EvoDarkColors = darkColorScheme(
    // Brand roles
    primary            = EvoPalette.Blue500,
    onPrimary          = EvoPalette.BaseLight,
    primaryContainer   = EvoPalette.Indigo500,
    onPrimaryContainer = EvoPalette.BaseLight,

    secondary            = EvoPalette.Purple400,
    onSecondary          = EvoPalette.BaseLight,
    secondaryContainer   = EvoPalette.Indigo400,
    onSecondaryContainer = EvoPalette.BaseLight,

    tertiary            = EvoPalette.Teal500,
    onTertiary          = EvoPalette.BaseLight,
    tertiaryContainer   = EvoPalette.Mint200,
    onTertiaryContainer = Color(0xFF0D0D0D),

    // Neutrals
    background        = EvoPalette.BaseDark,
    onBackground      = EvoPalette.BaseLight,
    surface           = EvoPalette.BaseDark,
    onSurface         = EvoPalette.BaseLight,

    // Neutral variant for cards/chips (kept grayish so “UNKNOWN” doesn’t look blue)
    surfaceVariant    = Color(0xFF2A2A2A),
    onSurfaceVariant  = EvoPalette.BaseLight,
    outline           = EvoPalette.Blue100,

    // Errors
    error             = EvoPalette.StrongRed,
    onError           = EvoPalette.BaseLight,
    errorContainer    = Color(0xFF3B1111),
    onErrorContainer  = EvoPalette.BaseLight
)

@Composable
fun EvoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EvoDarkColors,
        typography  = Typography(),
        shapes      = Shapes(),
        content     = content
    )
}
