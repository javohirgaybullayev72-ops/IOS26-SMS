package uz.ios26.sms

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

val Blue = Color(0xFF0A84FF)
val Red = Color(0xFFFF453A)

class Pal(
    val bg: Color,
    val field: Color,
    val text: Color,
    val sub: Color,
    val inBubble: Color,
    val line: Color
)

val LightPal = Pal(
    bg = Color(0xFFFFFFFF), field = Color(0xFFEFEFF4), text = Color(0xFF000000),
    sub = Color(0xFF8A8A8E), inBubble = Color(0xFFE9E9EB), line = Color(0x33808080)
)
val DarkPal = Pal(
    bg = Color(0xFF000000), field = Color(0xFF1C1C1E), text = Color(0xFFFFFFFF),
    sub = Color(0xFF98989D), inBubble = Color(0xFF26262A), line = Color(0x33FFFFFF)
)

val LocalPal = staticCompositionLocalOf { LightPal }

@Composable
fun SmsTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
        CompositionLocalProvider(LocalPal provides (if (dark) DarkPal else LightPal)) {
            content()
        }
    }
}

@Composable
fun Avatar(name: String, size: Dp) {
    val isNumber = name.isEmpty() || name.first().isDigit() || name.first() == '+'
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFA5ABBB), Color(0xFF858A9B)))),
        Alignment.Center
    ) {
        if (isNumber) {
            Icon(Icons.Filled.Person, null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
        } else {
            Text(
                name.first().uppercase(), color = Color.White,
                fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Medium
            )
        }
    }
}
