package cu.jcell.generador.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cu.jcell.generador.R

// Paleta JCell (la misma que JCell APN): azul, morado y cian sobre fondo azul noche.
val BgDeep = Color(0xFF070B1F)
val SurfaceDeep = Color(0xFF111833)
val JBlue = Color(0xFF3D8BFF)
val JPurple = Color(0xFF7C4DFF)
val JCyan = Color(0xFF22E5FF)
val TextMain = Color(0xFFEAF0FF)
val TextDim = Color(0xFF93A0C8)
val StateOk = Color(0xFF3DDC97)
val StateWarn = Color(0xFFFFB74D)
val StateErr = Color(0xFFFF5370)

val BrandBlue = JBlue
val BrandPurple = JPurple

private val JColors = darkColorScheme(
    primary = JCyan, onPrimary = BgDeep,
    primaryContainer = Color(0xFF1B2A5C), onPrimaryContainer = TextMain,
    secondary = StateOk, onSecondary = BgDeep,
    secondaryContainer = Color(0xFF123B34), onSecondaryContainer = TextMain,
    tertiary = StateWarn,
    background = BgDeep, onBackground = TextMain,
    surface = SurfaceDeep, onSurface = TextMain,
    surfaceVariant = Color(0xFF1A2347), onSurfaceVariant = TextDim,
    outline = TextDim, error = StateErr,
)

private val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_bold, FontWeight.Bold),
)

private val Type = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontFamily = Poppins, fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontFamily = Poppins, fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontFamily = Poppins, fontWeight = FontWeight.Medium),
        titleMedium = titleMedium.copy(fontFamily = Poppins, fontWeight = FontWeight.Medium),
        bodyLarge = bodyLarge.copy(fontFamily = Poppins),
        bodyMedium = bodyMedium.copy(fontFamily = Poppins),
        bodySmall = bodySmall.copy(fontFamily = Poppins),
        labelLarge = labelLarge.copy(fontFamily = Poppins, fontWeight = FontWeight.Medium),
        labelMedium = labelMedium.copy(fontFamily = Poppins),
    )
}

/** Tema siempre oscuro, con el degradado azul noche de fondo. */
@Composable
fun NautaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JColors,
        typography = Type,
        shapes = Shapes(medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp)),
    ) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF070B1F), Color(0xFF0E1440), Color(0xFF1B1052))),
            ),
        ) { CompositionLocalProvider(LocalContentColor provides TextMain) { content() } }
    }
}
