package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LexiaExtraColors(
    val navy: Color,
    val navy2: Color,
    val ivory: Color,
    val paper: Color,
    val card: Color,
    val bronze: Color,
    val bronze2: Color,
    val bronzeSoft: Color,
    val onBronze: Color,
    val steel: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val placeholder: Color,
    val sidebarBg: Color,
    val sidebarText: Color,
    val sidebarMuted: Color,
    val sidebarDim: Color,
    val sidebarSubtle: Color,
    val sidebarCardBg: Color,
    val sidebarCardBorder: Color,
    val sidebarToggleBorder: Color,
    val sidebarToggleBg: Color,
    val sidebarToggleText: Color,
    val chipActiveBg: Color,
    val chipActiveText: Color,
    val userBubbleBg: Color,
    val userBubbleText: Color,
    val assistantBubbleBg: Color,
    val inputBg: Color,
    val successBg: Color,
    val successText: Color,
    val successStrong: Color,
    val errorBg: Color,
    val errorText: Color,
    val warningBg: Color,
    val warningText: Color,
    val methodBg: Color,
    val methodText: Color,
    val methodMuted: Color,
    val methodBorder: Color,
    val backdropOverlay: Color,
    val emeraldActiveDot: Color
)

private val LightExtraColors = LexiaExtraColors(
    navy = NavyLight,
    navy2 = Navy2Light,
    ivory = IvoryLight,
    paper = PaperLight,
    card = PaperLight,
    bronze = BronzeLight,
    bronze2 = Bronze2Light,
    bronzeSoft = BronzeSoft,
    onBronze = OnBronzeLight,
    steel = SteelLight,
    line = LineLight,
    text = TextLight,
    muted = MutedLight,
    placeholder = PlaceholderLight,
    sidebarBg = SidebarBgLight,
    sidebarText = SidebarTextLight,
    sidebarMuted = SidebarMutedLight,
    sidebarDim = SidebarDimLight,
    sidebarSubtle = SidebarSubtleLight,
    sidebarCardBg = SidebarCardBgLight,
    sidebarCardBorder = SidebarCardBorderLight,
    sidebarToggleBorder = SidebarToggleBorderLight,
    sidebarToggleBg = SidebarToggleBgLight,
    sidebarToggleText = SidebarToggleTextLight,
    chipActiveBg = ChipActiveBgLight,
    chipActiveText = ChipActiveTextLight,
    userBubbleBg = UserBubbleBgLight,
    userBubbleText = UserBubbleTextLight,
    assistantBubbleBg = AssistantBubbleBgLight,
    inputBg = InputBgLight,
    successBg = SuccessBgLight,
    successText = SuccessTextLight,
    successStrong = SuccessStrongLight,
    errorBg = ErrorBgLight,
    errorText = ErrorTextLight,
    warningBg = WarningBgLight,
    warningText = WarningTextLight,
    methodBg = MethodBgLight,
    methodText = MethodTextLight,
    methodMuted = MethodMutedLight,
    methodBorder = MethodBorderLight,
    backdropOverlay = BackdropOverlayLight,
    emeraldActiveDot = EmeraldActiveDot
)

private val DarkExtraColors = LexiaExtraColors(
    navy = NavyDark,
    navy2 = Navy2Dark,
    ivory = IvoryDark,
    paper = PaperDark,
    card = CardDark,
    bronze = BronzeDark,
    bronze2 = Bronze2Dark,
    bronzeSoft = BronzeSoft,
    onBronze = OnBronzeDark,
    steel = SteelDark,
    line = LineDark,
    text = TextDark,
    muted = MutedDark,
    placeholder = PlaceholderDark,
    sidebarBg = SidebarBgDark,
    sidebarText = SidebarTextDark,
    sidebarMuted = SidebarMutedDark,
    sidebarDim = SidebarDimDark,
    sidebarSubtle = SidebarSubtleDark,
    sidebarCardBg = SidebarCardBgDark,
    sidebarCardBorder = SidebarCardBorderDark,
    sidebarToggleBorder = SidebarToggleBorderDark,
    sidebarToggleBg = SidebarToggleBgDark,
    sidebarToggleText = SidebarToggleTextDark,
    chipActiveBg = ChipActiveBgDark,
    chipActiveText = ChipActiveTextDark,
    userBubbleBg = UserBubbleBgDark,
    userBubbleText = UserBubbleTextDark,
    assistantBubbleBg = AssistantBubbleBgDark,
    inputBg = InputBgDark,
    successBg = SuccessBgDark,
    successText = SuccessTextDark,
    successStrong = SuccessStrongDark,
    errorBg = ErrorBgDark,
    errorText = ErrorTextDark,
    warningBg = WarningBgDark,
    warningText = WarningTextDark,
    methodBg = MethodBgDark,
    methodText = MethodTextDark,
    methodMuted = MethodMutedDark,
    methodBorder = MethodBorderDark,
    backdropOverlay = BackdropOverlayDark,
    emeraldActiveDot = EmeraldActiveDot
)

private val LightLegalColorScheme = lightColorScheme(
    primary = NavyLight,
    onPrimary = Color.White,
    primaryContainer = IvoryLight,
    onPrimaryContainer = TextLight,
    secondary = BronzeLight,
    onSecondary = OnBronzeLight,
    secondaryContainer = WarningBgLight,
    onSecondaryContainer = WarningTextLight,
    tertiary = SteelLight,
    onTertiary = Color.White,
    tertiaryContainer = SuccessBgLight,
    onTertiaryContainer = SuccessTextLight,
    background = IvoryLight,
    onBackground = TextLight,
    surface = PaperLight,
    onSurface = TextLight,
    surfaceVariant = IvoryLight,
    onSurfaceVariant = MutedLight,
    outline = LineLight,
    outlineVariant = LineLight,
    error = ErrorTextLight,
    errorContainer = ErrorBgLight,
    onErrorContainer = ErrorTextLight
)

private val DarkLegalColorScheme = darkColorScheme(
    primary = BronzeDark,
    onPrimary = OnBronzeDark,
    primaryContainer = CardDark,
    onPrimaryContainer = TextDark,
    secondary = BronzeDark,
    onSecondary = OnBronzeDark,
    secondaryContainer = WarningBgDark,
    onSecondaryContainer = WarningTextDark,
    tertiary = SteelDark,
    onTertiary = NavyDark,
    tertiaryContainer = SuccessBgDark,
    onTertiaryContainer = SuccessTextDark,
    background = IvoryDark,
    onBackground = TextDark,
    surface = PaperDark,
    onSurface = TextDark,
    surfaceVariant = CardDark,
    onSurfaceVariant = MutedDark,
    outline = LineDark,
    outlineVariant = LineDark,
    error = ErrorTextDark,
    errorContainer = ErrorBgDark,
    onErrorContainer = ErrorTextDark
)

val LocalLexiaColors = staticCompositionLocalOf { LightExtraColors }

val MaterialTheme.lexiaColors: LexiaExtraColors
    @Composable
    @ReadOnlyComposable
    get() = LocalLexiaColors.current

val LexiaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun LexiaPyTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkLegalColorScheme else LightLegalColorScheme
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    CompositionLocalProvider(LocalLexiaColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LexiaTypography,
            shapes = LexiaShapes,
            content = content
        )
    }
}
