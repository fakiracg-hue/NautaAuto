package cu.nauta.auto.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cu.nauta.auto.R

// Paleta de marca: azul (tecnología) y verde (conexión). Fija, sin color dinámico.
val BrandBlue = Color(0xFF3B4FDB)
val BrandPurple = Color(0xFF6A3FE0)
val BrandTeal = Color(0xFF00695C)

private val Light = lightColorScheme(
    primary = BrandBlue, onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E3FF), onPrimaryContainer = Color(0xFF001B3E),
    secondary = BrandTeal, onSecondary = Color.White,
    secondaryContainer = Color(0xFFB2F1E3), onSecondaryContainer = Color(0xFF00201A),
    tertiary = Color(0xFF8A5100), // estado "conectando"
    background = Color(0xFFF5F8FC), onBackground = Color(0xFF191C20),
    surface = Color.White, onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE6EBF3), onSurfaceVariant = Color(0xFF43474E),
    outline = Color(0xFF5F6670), error = Color(0xFFBA1A1A),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFA9C7FF), onPrimary = Color(0xFF003063),
    primaryContainer = Color(0xFF00468C), onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFF6FDBC4), onSecondary = Color(0xFF00382E),
    secondaryContainer = Color(0xFF005144), onSecondaryContainer = Color(0xFF8CF8DF),
    tertiary = Color(0xFFFFB86B),
    background = Color(0xFF0E1218), onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF171C24), onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF262D38), onSurfaceVariant = Color(0xFFC4C6CF),
    outline = Color(0xFF9AA0AA), error = Color(0xFFFFB4AB),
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

@Composable
fun NautaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = Type,
        shapes = Shapes(medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp)),
        content = content,
    )
}
