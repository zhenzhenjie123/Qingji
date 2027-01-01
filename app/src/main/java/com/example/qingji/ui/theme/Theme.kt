package com.example.qingji.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qingji.data.WeightChangeDirection
import com.example.qingji.data.weightChangeDirection

@Immutable
data class QingjiColors(
    val isDark: Boolean,
    val canvasTop: Color,
    val canvas: Color,
    val canvasBottom: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val ink: Color,
    val subtle: Color,
    val faint: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val copper: Color,
    val copperSoft: Color,
    val expense: Color,
    val expenseSoft: Color,
    val income: Color,
    val incomeSoft: Color,
    val outline: Color,
    val hairline: Color,
    val nav: Color,
    val navSelected: Color,
    val navOnSelected: Color,
    val navUnselected: Color,
    val heroBgStart: Color,
    val heroBg: Color,
    val heroBgEnd: Color,
    val heroOn: Color,
    val heroMuted: Color,
    val heroAccent: Color,
    val scrim: Color
)

@Immutable
data class CategoryTone(val background: Color, val foreground: Color)

/** 陶土手帐 · 暖纸、陶土、鼠尾草与奶油。 */
val LightQingjiColors = QingjiColors(
    isDark = false,
    canvasTop = Color(0xFFFAF0E0),
    canvas = Color(0xFFF4E7D4),
    canvasBottom = Color(0xFFF8ECD9),
    surface = Color(0xFFFFFBF4),
    surfaceAlt = Color(0xFFF0E0CD),
    ink = Color(0xFF3B2B23),
    subtle = Color(0xFF816858),
    faint = Color(0xFFAD9582),
    primary = Color(0xFFB55B3E),
    onPrimary = Color(0xFFFFF8EC),
    primarySoft = Color(0xFFF7DFD0),
    copper = Color(0xFF9B6B3F),
    copperSoft = Color(0xFFF5E3C8),
    expense = Color(0xFFAE4F38),
    expenseSoft = Color(0xFFF8E2D3),
    income = Color(0xFF617A52),
    incomeSoft = Color(0xFFE6ECDA),
    outline = Color(0xFFDFC9AE),
    hairline = Color(0xFFECDCC8),
    nav = Color(0xFF3F3028),
    navSelected = Color(0xFFF4DFC0),
    navOnSelected = Color(0xFF493327),
    navUnselected = Color(0xFFD2C0AC),
    heroBgStart = Color(0xFFA84F34),
    heroBg = Color(0xFFB65E41),
    heroBgEnd = Color(0xFFCF7E59),
    heroOn = Color(0xFFFFF7E9),
    heroMuted = Color(0xFFF4DCCB),
    heroAccent = Color(0xFFF6D7A3),
    scrim = Color(0x992B1B13)
)

/** 夜间手帐 · 深咖纸页、暖陶土与金棕。 */
val DarkQingjiColors = QingjiColors(
    isDark = true,
    canvasTop = Color(0xFF211915),
    canvas = Color(0xFF1B1411),
    canvasBottom = Color(0xFF201713),
    surface = Color(0xFF281E19),
    surfaceAlt = Color(0xFF34261F),
    ink = Color(0xFFF8EEDF),
    subtle = Color(0xFFCBB7A4),
    faint = Color(0xFF978273),
    primary = Color(0xFFE9A17D),
    onPrimary = Color(0xFF331C12),
    primarySoft = Color(0xFF4A2E24),
    copper = Color(0xFFE6BE8A),
    copperSoft = Color(0xFF453023),
    expense = Color(0xFFF29C85),
    expenseSoft = Color(0xFF40251C),
    income = Color(0xFFA8BF8C),
    incomeSoft = Color(0xFF2B3322),
    outline = Color(0xFF5B4538),
    hairline = Color(0xFF3D2D25),
    nav = Color(0xFF32251F),
    navSelected = Color(0xFFF2D9B7),
    navOnSelected = Color(0xFF4A3125),
    navUnselected = Color(0xFFCBB6A1),
    heroBgStart = Color(0xFF8C412D),
    heroBg = Color(0xFFA24E34),
    heroBgEnd = Color(0xFFBC6B4B),
    heroOn = Color(0xFFFFF7E9),
    heroMuted = Color(0xFFF0D3C0),
    heroAccent = Color(0xFFF3CC95),
    scrim = Color(0xCC120B08)
)

val LocalQingjiColors = staticCompositionLocalOf { LightQingjiColors }

val colors: QingjiColors
    @Composable
    @ReadOnlyComposable
    get() = LocalQingjiColors.current

@Composable
@ReadOnlyComposable
fun weightChangeColor(deltaGrams: Long): Color = when (weightChangeDirection(deltaGrams)) {
    WeightChangeDirection.INCREASE -> colors.income
    WeightChangeDirection.DECREASE -> colors.expense
    WeightChangeDirection.UNCHANGED -> colors.subtle
}

@Composable
@ReadOnlyComposable
fun ledgerBalanceColor(balanceFen: Long): Color = when {
    balanceFen > 0L -> colors.income
    balanceFen < 0L -> colors.expense
    else -> colors.subtle
}

object QingjiThemeValues {
    val colors: QingjiColors
        @Composable get() = LocalQingjiColors.current
}

private val LightCategoryTones = listOf(
    CategoryTone(Color(0xFF8B6E4E), Color(0xFFFFF8ED)),
    CategoryTone(Color(0xFF6D7F60), Color(0xFFFBFDF5)),
    CategoryTone(Color(0xFF9A6A5C), Color(0xFFFFF7F1)),
    CategoryTone(Color(0xFF8C6E77), Color(0xFFFFF8FB)),
    CategoryTone(Color(0xFFA47F4F), Color(0xFFFFFBEF)),
    CategoryTone(Color(0xFF5F7D79), Color(0xFFF5FCFB)),
    CategoryTone(Color(0xFF77708A), Color(0xFFF9F7FF)),
    CategoryTone(Color(0xFFA65B4B), Color(0xFFFFF8F4)),
    CategoryTone(Color(0xFF527184), Color(0xFFF5FAFD)),
    CategoryTone(Color(0xFF7C7568), Color(0xFFFAF8F4))
)

private val DarkCategoryTones = listOf(
    CategoryTone(Color(0xFFD9B58B), Color(0xFF32241A)),
    CategoryTone(Color(0xFFA9BD91), Color(0xFF1F2B1B)),
    CategoryTone(Color(0xFFE0AE9D), Color(0xFF35211A)),
    CategoryTone(Color(0xFFD2A6B5), Color(0xFF31202A)),
    CategoryTone(Color(0xFFD8B57B), Color(0xFF302614)),
    CategoryTone(Color(0xFF9FC2BC), Color(0xFF172C2B)),
    CategoryTone(Color(0xFFB7B0D3), Color(0xFF24213A)),
    CategoryTone(Color(0xFFE2A08D), Color(0xFF36201A)),
    CategoryTone(Color(0xFF9BBACD), Color(0xFF192B36)),
    CategoryTone(Color(0xFFC7BDAE), Color(0xFF2D2822))
)

fun categoryTone(colorIndex: Int, isDark: Boolean): CategoryTone {
    val tones = if (isDark) DarkCategoryTones else LightCategoryTones
    return tones[colorIndex.mod(tones.size)]
}

private val QingjiTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 40.sp, lineHeight = 47.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
    displayMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 34.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 25.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontFamily = FontFamily.Serif, fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 26.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 23.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 19.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun QingjiTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) DarkQingjiColors else LightQingjiColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primarySoft,
            onPrimaryContainer = colors.ink,
            secondary = colors.copper,
            onSecondary = colors.heroOn,
            background = colors.canvas,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceAlt,
            onSurfaceVariant = colors.subtle,
            outline = colors.outline,
            error = colors.expense,
            onError = Color(0xFF2B1009)
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primarySoft,
            onPrimaryContainer = colors.ink,
            secondary = colors.copper,
            onSecondary = colors.heroOn,
            background = colors.canvas,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceAlt,
            onSurfaceVariant = colors.subtle,
            outline = colors.outline,
            error = colors.expense,
            onError = Color.White
        )
    }
    CompositionLocalProvider(LocalQingjiColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = QingjiTypography,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(10.dp),
                small = RoundedCornerShape(14.dp),
                medium = RoundedCornerShape(20.dp),
                large = RoundedCornerShape(28.dp),
                extraLarge = RoundedCornerShape(34.dp)
            ),
            content = content
        )
    }
}
