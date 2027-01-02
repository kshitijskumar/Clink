package org.example.clink.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.inter_medium
import clink.shared.generated.resources.inter_regular
import clink.shared.generated.resources.inter_semibold
import clink.shared.generated.resources.space_grotesk_bold
import org.example.clink.data.links.GroupColour
import org.jetbrains.compose.resources.Font

@Immutable
internal data class GroupSwatch(
    val background: Color,
    val letter: Color,
)

@Immutable
internal data class ClinkColors(
    val screenBg: Color,
    val sheetBg: Color,
    val surface: Color,
    val raised: Color,
    val cardBorder: Color,
    val controlBorder: Color,
    val radioBorder: Color,
    val rowDivider: Color,
    val ink: Color,
    val onInk: Color,
    val muted: Color,
    val tileBg: Color,
    val linkTileBg: Color,
    val tileText: Color,
    val chipBg: Color,
    val handleColor: Color,
    val scrim: Color,
    val accent: Color,
    val accentText: Color,
    val snackbarAction: Color,
    val onRaised: Color,
    val onFilled: Color,
    val inboxCard: Color,
    val inboxTile: Color,
    val inboxSubtitle: Color,
    val privateBorder: Color,
    val privateTile: Color,
    val privateMuted: Color,
    val deleteRed: Color,
    val deleteFill: Color,
    val errorText: Color,
    val groupBlue: GroupSwatch,
    val groupPeach: GroupSwatch,
    val groupMint: GroupSwatch,
    val groupLilac: GroupSwatch,
    val groupRose: GroupSwatch,
    val groupStone: GroupSwatch,
) {
    fun groupSwatch(colour: GroupColour): GroupSwatch = when (colour) {
        GroupColour.Blue -> groupBlue
        GroupColour.Peach -> groupPeach
        GroupColour.Mint -> groupMint
        GroupColour.Lilac -> groupLilac
        GroupColour.Rose -> groupRose
        GroupColour.Stone -> groupStone
    }
}

@Immutable
internal data class ClinkFonts(
    val inter: FontFamily,
    val grotesk: FontFamily,
)

private val LightInk = Color(0xFF16181D)
private val DarkAccentText = Color(0xFF9FB1FF)

private val LightClinkColors = ClinkColors(
    screenBg = Color(0xFFF6F5F1), // Keep in sync with values/colors.xml screen_bg
    sheetBg = Color(0xFFF6F5F1),
    surface = Color(0xFFFFFFFF),
    raised = LightInk,
    cardBorder = Color(0xFFE4E2DC),
    controlBorder = Color(0xFFD6D3CB),
    radioBorder = Color(0xFF8A8E99),
    rowDivider = Color(0xFFECEAE4),
    ink = LightInk,
    onInk = Color(0xFFFFFFFF),
    muted = Color(0xFF5B6070),
    tileBg = Color(0xFFE9E5DC),
    linkTileBg = Color(0xFFEEEBE4),
    tileText = Color(0xFF4A4F5C),
    chipBg = Color(0xFFF1EFEA),
    handleColor = Color(0xFFC9C6BE),
    scrim = Color(0x7316181D),
    accent = Color(0xFF2F4BDB),
    accentText = Color(0xFF2F4BDB),
    snackbarAction = Color(0xFFAFC0FF),
    onRaised = Color(0xFFFFFFFF),
    onFilled = Color(0xFFFFFFFF),
    inboxCard = LightInk,
    inboxTile = Color(0xFF2A2D35),
    inboxSubtitle = Color(0xFFC9CCD4),
    privateBorder = LightInk,
    privateTile = Color(0xFF2A2D35),
    privateMuted = Color(0xFFC9CCD4),
    deleteRed = Color(0xFFB42318),
    deleteFill = Color(0xFFB42318),
    errorText = Color(0xFFC2410C),
    groupBlue = GroupSwatch(background = Color(0xFFDDE3FA), letter = LightInk),
    groupPeach = GroupSwatch(background = Color(0xFFF6E3CF), letter = LightInk),
    groupMint = GroupSwatch(background = Color(0xFFD5EEE7), letter = LightInk),
    groupLilac = GroupSwatch(background = Color(0xFFECE0F3), letter = LightInk),
    groupRose = GroupSwatch(background = Color(0xFFF7DDE0), letter = LightInk),
    groupStone = GroupSwatch(background = Color(0xFFE8E6DF), letter = LightInk),
)

private val DarkClinkColors = ClinkColors(
    screenBg = Color(0xFF131416), // Keep in sync with values-night/colors.xml screen_bg
    sheetBg = Color(0xFF18191C),
    surface = Color(0xFF1E1F23),
    raised = Color(0xFF2C2E34),
    cardBorder = Color(0xFF2A2C31),
    controlBorder = Color(0xFF3A3D44),
    radioBorder = Color(0xFF6B6F7A),
    rowDivider = Color(0xFF25272C),
    ink = Color(0xFFEDECE8),
    onInk = Color(0xFF131416),
    muted = Color(0xFF9A9EAA),
    tileBg = Color(0xFF26282D),
    linkTileBg = Color(0xFF24262B),
    tileText = Color(0xFFB4B8C2),
    chipBg = Color(0xFF26282D),
    handleColor = Color(0xFF4A4D55),
    scrim = Color(0x99000000),
    accent = Color(0xFF3D5AEB),
    accentText = DarkAccentText,
    snackbarAction = DarkAccentText,
    onRaised = Color(0xFFEDECE8),
    onFilled = Color(0xFFFFFFFF),
    inboxCard = Color(0xFF1E2650),
    inboxTile = Color(0xFF2B3570),
    inboxSubtitle = Color(0xFFB9C3F0),
    privateBorder = Color(0xFF3A3D44),
    privateTile = Color(0xFF3A3D44),
    privateMuted = Color(0xFFB4B8C2),
    deleteRed = Color(0xFFF97066),
    deleteFill = Color(0xFFB42318),
    errorText = Color(0xFFFB923C),
    groupBlue = GroupSwatch(background = Color(0xFF2A3158), letter = Color(0xFFC9D2FA)),
    groupPeach = GroupSwatch(background = Color(0xFF4A3523), letter = Color(0xFFF6D3AF)),
    groupMint = GroupSwatch(background = Color(0xFF1F4239), letter = Color(0xFFB5E3D6)),
    groupLilac = GroupSwatch(background = Color(0xFF3D2D4A), letter = Color(0xFFE1CCEE)),
    groupRose = GroupSwatch(background = Color(0xFF4A2A2F), letter = Color(0xFFF5C6CC)),
    groupStone = GroupSwatch(background = Color(0xFF34332F), letter = Color(0xFFDAD7CE)),
)

private val LocalClinkColors = staticCompositionLocalOf<ClinkColors> { error("ClinkTheme not provided") }
private val LocalClinkFonts = staticCompositionLocalOf<ClinkFonts> { error("ClinkTheme not provided") }

internal object ClinkTheme {
    val colors: ClinkColors
        @Composable @ReadOnlyComposable get() = LocalClinkColors.current

    val fonts: ClinkFonts
        @Composable @ReadOnlyComposable get() = LocalClinkFonts.current
}

@Composable
internal fun ClinkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkClinkColors else LightClinkColors
    val inter = FontFamily(
        Font(Res.font.inter_regular, FontWeight.Normal),
        Font(Res.font.inter_medium, FontWeight.Medium),
        Font(Res.font.inter_semibold, FontWeight.SemiBold),
    )
    val grotesk = FontFamily(
        Font(Res.font.space_grotesk_bold, FontWeight.Bold),
    )
    val fonts = remember(inter, grotesk) { ClinkFonts(inter = inter, grotesk = grotesk) }
    val colorScheme = (if (darkTheme) darkColorScheme() else lightColorScheme()).copy(
        primary = colors.accent,
        onPrimary = colors.onFilled,
        background = colors.screenBg,
        onBackground = colors.ink,
        surface = colors.surface,
        onSurface = colors.ink,
        surfaceVariant = colors.sheetBg,
        onSurfaceVariant = colors.muted,
        outline = colors.controlBorder,
        outlineVariant = colors.cardBorder,
        error = colors.errorText,
        onError = colors.onFilled,
        scrim = colors.scrim,
    )

    CompositionLocalProvider(
        LocalClinkColors provides colors,
        LocalClinkFonts provides fonts,
        LocalContentColor provides colors.ink,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
