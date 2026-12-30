package nc.kasup.noctis.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nc.kasup.noctis.data.DreamType
import nc.kasup.noctis.resources.Res
import nc.kasup.noctis.resources.bricolage_400
import nc.kasup.noctis.resources.bricolage_600
import nc.kasup.noctis.resources.bricolage_display
import nc.kasup.noctis.resources.literata
import org.jetbrains.compose.resources.Font

/**
 * Noctis s'ouvre surtout au milieu de la nuit : fond presque noir, texte couleur de lune et une
 * seule lumière chaude, celle d'une lampe de chevet. Il n'y a donc pas de thème clair.
 */
object Night {
    val Ink = Color(0xFF14151B)
    val Surface = Color(0xFF1E2028)
    val Raised = Color(0xFF2A2C36)
    val Line = Color(0xFF3A3C48)
    val Moon = Color(0xFFEFE6D4)
    val Dim = Color(0xFFB1AA9C)
    val Lamp = Color(0xFFF0BC62)
    val OnLamp = Color(0xFF2A1C04)
    val Alert = Color(0xFFF08A72)
}

val DreamType.color: Color
    get() = when (this) {
        DreamType.DREAM -> Color(0xFF9DB9DE)
        DreamType.LUCID -> Color(0xFFF0CE6E)
        DreamType.NIGHTMARE -> Color(0xFFDD7360)
        DreamType.LUCID_NIGHTMARE -> Color(0xFFEE9F63)
        DreamType.ASTRAL -> Color(0xFF82CBB8)
        DreamType.PARALYSIS -> Color(0xFFB9A9C6)
    }

@Composable
fun readingStyle(): TextStyle = TextStyle(
    fontFamily = FontFamily(Font(Res.font.literata)),
    fontSize = 18.sp,
    lineHeight = 29.sp,
    color = Night.Moon,
)

@Composable
fun NoctisTheme(content: @Composable () -> Unit) {
    val text = FontFamily(Font(Res.font.bricolage_400), Font(Res.font.bricolage_600, FontWeight.SemiBold))
    val display = FontFamily(Font(Res.font.bricolage_display, FontWeight.SemiBold))
    fun ui(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = text, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)
    fun title(size: Int, line: Int) =
        TextStyle(fontFamily = display, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp)

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Night.Lamp, onPrimary = Night.OnLamp,
            primaryContainer = Color(0xFF453617), onPrimaryContainer = Color(0xFFFBE3B5),
            secondary = Night.Lamp, onSecondary = Night.OnLamp,
            secondaryContainer = Color(0xFF453617), onSecondaryContainer = Color(0xFFFBE3B5),
            tertiary = Night.Dim, onTertiary = Night.Ink,
            background = Night.Ink, onBackground = Night.Moon,
            surface = Night.Ink, onSurface = Night.Moon,
            surfaceVariant = Night.Raised, onSurfaceVariant = Night.Dim,
            surfaceContainerLowest = Night.Ink, surfaceContainerLow = Night.Surface,
            surfaceContainer = Night.Surface, surfaceContainerHigh = Night.Raised, surfaceContainerHighest = Night.Raised,
            outline = Color(0xFF6F6D70), outlineVariant = Night.Line,
            error = Night.Alert, onError = Color(0xFF3A0E05),
            inverseSurface = Night.Moon, inverseOnSurface = Night.Ink, inversePrimary = Color(0xFF7A5510),
        ),
        shapes = Shapes(
            small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(20.dp),
        ),
        typography = Typography(
            headlineLarge = title(32, 38), headlineMedium = title(27, 33), headlineSmall = title(22, 28),
            titleLarge = title(20, 26), titleMedium = ui(17, 24, FontWeight.SemiBold), titleSmall = ui(15, 21, FontWeight.SemiBold),
            bodyLarge = ui(17, 25), bodyMedium = ui(15, 22), bodySmall = ui(14, 20),
            labelLarge = ui(16, 22, FontWeight.SemiBold), labelMedium = ui(13, 18, FontWeight.SemiBold), labelSmall = ui(12, 16),
        ),
    ) { CompositionLocalProvider(LocalContentColor provides Night.Moon, content = content) }
}
