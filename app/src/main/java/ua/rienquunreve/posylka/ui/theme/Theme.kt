package ua.rienquunreve.posylka.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.domain.model.DeliveryStage
import ua.rienquunreve.posylka.domain.model.ThemeMode

// Warm pastel paper palette — Light (rienquunreve.com identity)
val PaperBg = Color(0xFFFAF5EB)
val PaperSurface = Color(0xFFF2E8D9)
val PaperSurfaceHigh = Color(0xFFECE0CE)
val PaperCard = Color(0xFFFFFCF8)
val PaperInk = Color(0xFF493E39)
val PaperMuted = Color(0xFF74655C)
val PaperLine = Color(0xFFE6DBCA)
val PaperOutline = Color(0xFFB5A495)

val PaperPeach = Color(0xFFEDB39A)
val PaperPeachSoft = Color(0xFFF7DFD2)
val PaperTerracotta = Color(0xFFB77A60)
val PaperTerracottaDeep = Color(0xFFAC765D)
val PaperTerracottaInk = Color(0xFF6B3E2B)

val PaperSage = Color(0xFF9CA77E)
val PaperSageDeep = Color(0xFF5D664D)
val PaperSageSoft = Color(0xFFE5EAD7)
val PaperSageInk = Color(0xFF363D2B)

val PaperTape = Color(0xFFECD5AA)
val PaperAmber = Color(0xFFC2913E)
val PaperAmberSoft = Color(0xFFF6EBD2)
val PaperAmberInk = Color(0xFF5D441B)

val PaperProblemRed = Color(0xFFA94D3E)
val PaperProblemSoft = Color(0xFFF6DCD6)
val PaperProblemInk = Color(0xFF5A2118)

val PaperSlateBlue = Color(0xFF586E82)
val PaperSlateBlueSoft = Color(0xFFE3EBF2)
val PaperSlateBlueInk = Color(0xFF2D3C4A)

// Warm espresso paper palette — Night
val NightBg = Color(0xFF1E1916)
val NightSurface = Color(0xFF27201C)
val NightCard = Color(0xFF2F2722)
val NightSurfaceHigh = Color(0xFF352C26)
val NightInk = Color(0xFFF3E9DC)
val NightMuted = Color(0xFFBBA99B)
val NightLine = Color(0xFF3A302A)
val NightOutline = Color(0xFF7D6D62)

val NightPeach = Color(0xFFEDB39A)
val NightTerracotta = Color(0xFFD39A7E)
val NightTerracottaContainer = Color(0xFF462A20)
val NightTerracottaInk = Color(0xFFF7D8C9)

val NightSage = Color(0xFFA9B58B)
val NightSageContainer = Color(0xFF2D3424)
val NightSageInk = Color(0xFFDEE6CC)

val NightTape = Color(0xFFD9BC82)
val NightTapeContainer = Color(0xFF403421)
val NightTapeInk = Color(0xFFF5E6C8)

val NightProblemRed = Color(0xFFE38B7B)
val NightProblemContainer = Color(0xFF56251C)
val NightProblemInk = Color(0xFFFAD8D1)

val NightSlateBlue = Color(0xFFA3BCD2)
val NightSlateBlueContainer = Color(0xFF26323D)
val NightSlateBlueInk = Color(0xFFDCE8F3)

@Immutable
data class PosylkaColors(
    val isDark: Boolean,
    val npTerracotta: Color,
    val npContainer: Color,
    val upAmber: Color,
    val upContainer: Color,
    val meestSage: Color,
    val meestContainer: Color,
    val chinaSlate: Color,
    val chinaContainer: Color,
    val deliveredSage: Color,
    val deliveredContainer: Color,
    val transitPeach: Color,
    val transitContainer: Color,
    val problemRed: Color,
    val problemContainer: Color,
    val cardBg: Color,
    val softSurface: Color,
    val hairline: Color,
    val mutedInk: Color,
) {
    fun accentFor(carrier: Carrier): Color = when (carrier) {
        Carrier.NOVA_POSHTA -> npTerracotta
        Carrier.UKRPOSHTA -> upAmber
        Carrier.MEEST -> meestSage
        Carrier.CHINA_INTL -> chinaSlate
        Carrier.UNKNOWN -> mutedInk
    }

    fun containerFor(carrier: Carrier): Color = when (carrier) {
        Carrier.NOVA_POSHTA -> npContainer
        Carrier.UKRPOSHTA -> upContainer
        Carrier.MEEST -> meestContainer
        Carrier.CHINA_INTL -> chinaContainer
        Carrier.UNKNOWN -> softSurface
    }

    fun accentFor(stage: DeliveryStage): Color = when (stage) {
        DeliveryStage.DELIVERED -> deliveredSage
        DeliveryStage.ARRIVED_BRANCH -> upAmber
        DeliveryStage.OUT_FOR_DELIVERY -> npTerracotta
        DeliveryStage.IN_TRANSIT -> if (isDark) transitPeach else npTerracotta
        DeliveryStage.CREATED -> mutedInk
        DeliveryStage.PROBLEM -> problemRed
        DeliveryStage.UNKNOWN -> mutedInk
    }

    fun containerFor(stage: DeliveryStage): Color = when (stage) {
        DeliveryStage.DELIVERED -> deliveredContainer
        DeliveryStage.ARRIVED_BRANCH -> upContainer
        DeliveryStage.OUT_FOR_DELIVERY -> npContainer
        DeliveryStage.IN_TRANSIT -> transitContainer
        DeliveryStage.CREATED -> softSurface
        DeliveryStage.PROBLEM -> problemContainer
        DeliveryStage.UNKNOWN -> softSurface
    }
}

private val LightPosylkaColors = PosylkaColors(
    isDark = false,
    npTerracotta = PaperTerracotta,
    npContainer = PaperPeachSoft,
    upAmber = PaperAmber,
    upContainer = PaperAmberSoft,
    meestSage = PaperSageDeep,
    meestContainer = PaperSageSoft,
    chinaSlate = PaperSlateBlue,
    chinaContainer = PaperSlateBlueSoft,
    deliveredSage = PaperSageDeep,
    deliveredContainer = PaperSageSoft,
    transitPeach = PaperPeach,
    transitContainer = PaperPeachSoft,
    problemRed = PaperProblemRed,
    problemContainer = PaperProblemSoft,
    cardBg = PaperCard,
    softSurface = PaperSurface,
    hairline = PaperLine,
    mutedInk = PaperMuted,
)

private val NightPosylkaColors = PosylkaColors(
    isDark = true,
    npTerracotta = NightTerracotta,
    npContainer = NightTerracottaContainer,
    upAmber = NightTape,
    upContainer = NightTapeContainer,
    meestSage = NightSage,
    meestContainer = NightSageContainer,
    chinaSlate = NightSlateBlue,
    chinaContainer = NightSlateBlueContainer,
    deliveredSage = NightSage,
    deliveredContainer = NightSageContainer,
    transitPeach = NightPeach,
    transitContainer = NightTerracottaContainer,
    problemRed = NightProblemRed,
    problemContainer = NightProblemContainer,
    cardBg = NightCard,
    softSurface = NightSurface,
    hairline = NightLine,
    mutedInk = NightMuted,
)

val LocalPosylkaColors = staticCompositionLocalOf { LightPosylkaColors }

private val PaperLightColorScheme = lightColorScheme(
    primary = PaperTerracottaDeep,
    onPrimary = PaperCard,
    primaryContainer = PaperPeachSoft,
    onPrimaryContainer = PaperTerracottaInk,
    secondary = PaperSageDeep,
    onSecondary = PaperCard,
    secondaryContainer = PaperSageSoft,
    onSecondaryContainer = PaperSageInk,
    tertiary = PaperAmber,
    onTertiary = PaperCard,
    tertiaryContainer = PaperAmberSoft,
    onTertiaryContainer = PaperAmberInk,
    background = PaperBg,
    onBackground = PaperInk,
    surface = PaperBg,
    onSurface = PaperInk,
    surfaceVariant = PaperSurface,
    onSurfaceVariant = PaperMuted,
    surfaceContainerLowest = PaperCard,
    surfaceContainerLow = Color(0xFFF7F0E4),
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = PaperSurfaceHigh,
    surfaceContainerHighest = PaperLine,
    outline = PaperOutline,
    outlineVariant = PaperLine,
    error = PaperProblemRed,
    onError = PaperCard,
    errorContainer = PaperProblemSoft,
    onErrorContainer = PaperProblemInk,
)

private val EspressoNightColorScheme = darkColorScheme(
    primary = NightPeach,
    onPrimary = Color(0xFF3E2216),
    primaryContainer = NightTerracottaContainer,
    onPrimaryContainer = NightTerracottaInk,
    secondary = NightSage,
    onSecondary = Color(0xFF22291A),
    secondaryContainer = NightSageContainer,
    onSecondaryContainer = NightSageInk,
    tertiary = NightTape,
    onTertiary = Color(0xFF362A13),
    tertiaryContainer = NightTapeContainer,
    onTertiaryContainer = NightTapeInk,
    background = NightBg,
    onBackground = NightInk,
    surface = NightBg,
    onSurface = NightInk,
    surfaceVariant = NightSurface,
    onSurfaceVariant = NightMuted,
    surfaceContainerLowest = Color(0xFF171311),
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightCard,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = NightLine,
    outline = NightOutline,
    outlineVariant = NightLine,
    error = NightProblemRed,
    onError = Color(0xFF421710),
    errorContainer = NightProblemContainer,
    onErrorContainer = NightProblemInk,
)

val PosylkaTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
    ),
)

val PosylkaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PosylkaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColors: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.NIGHT -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val useDynamic = dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic && !darkTheme -> dynamicLightColorScheme(context)
        darkTheme -> EspressoNightColorScheme
        else -> PaperLightColorScheme
    }
    val baseSemantic = if (darkTheme) NightPosylkaColors else LightPosylkaColors
    val semanticColors = if (useDynamic) {
        baseSemantic.copy(
            cardBg = colorScheme.surfaceContainerLow,
            softSurface = colorScheme.surfaceContainer,
            hairline = colorScheme.outlineVariant,
            mutedInk = colorScheme.onSurfaceVariant,
        )
    } else {
        baseSemantic
    }

    CompositionLocalProvider(LocalPosylkaColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PosylkaTypography,
            shapes = PosylkaShapes,
            content = content,
        )
    }
}

object PosylkaTheme {
    val colors: PosylkaColors
        @Composable get() = LocalPosylkaColors.current
}
