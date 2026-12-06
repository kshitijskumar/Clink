package org.example.clink.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.inter_medium
import clink.shared.generated.resources.inter_regular
import clink.shared.generated.resources.inter_semibold
import clink.shared.generated.resources.space_grotesk_bold

internal val ScreenBg = Color(0xFFF6F5F1)
internal val Ink = Color(0xFF16181D)
internal val Muted = Color(0xFF5B6070)
internal val Surface = Color(0xFFFFFFFF)
internal val CardBorder = Color(0xFFE4E2DC)
internal val ControlBorder = Color(0xFFD6D3CB)
internal val TileBg = Color(0xFFE9E5DC)
internal val Accent = Color(0xFF2F4BDB)
internal val LinkTileBg = Color(0xFFEEEBE4)
internal val TileText = Color(0xFF4A4F5C)
internal val HandleColor = Color(0xFFC9C6BE)
internal val Scrim = Color(0x7316181D)
internal val DeleteRed = Color(0xFFB42318)
internal val ErrorText = Color(0xFFC2410C)
internal val RowDivider = Color(0xFFECEAE4)

@Composable
internal fun interFamily(): FontFamily = FontFamily(
    Font(Res.font.inter_regular, FontWeight.Normal),
    Font(Res.font.inter_medium, FontWeight.Medium),
    Font(Res.font.inter_semibold, FontWeight.SemiBold),
)

@Composable
internal fun spaceGroteskFamily(): FontFamily = FontFamily(
    Font(Res.font.space_grotesk_bold, FontWeight.Bold),
)
