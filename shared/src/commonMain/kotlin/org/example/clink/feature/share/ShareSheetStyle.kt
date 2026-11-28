package org.example.clink.feature.share

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import org.jetbrains.compose.resources.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.inter_medium
import clink.shared.generated.resources.inter_regular
import clink.shared.generated.resources.inter_semibold
import clink.shared.generated.resources.space_grotesk_bold

internal val SheetBg = Color(0xFFF7F5F0)
internal val Ink = Color(0xFF16181D)
internal val Muted = Color(0xFF5B6070)
internal val Accent = Color(0xFF2F4BDB)
internal val Surface = Color(0xFFFFFFFF)
internal val CardBorder = Color(0xFFE4E2DC)
internal val ControlBorder = Color(0xFFD6D3CB)
internal val TileBg = Color(0xFFE9E5DC)
internal val HandleColor = Color(0xFFC9C6BE)
internal val Scrim = Color(0x7316181D)
internal val ErrorText = Color(0xFFC2410C)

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

internal val CloseIcon: ImageVector by lazy {
    ImageVector.Builder(
        defaultWidth = 20.dp, defaultHeight = 20.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).path(
        stroke = SolidColor(Muted), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round,
    ) {
        moveTo(6f, 6f)
        lineTo(18f, 18f)
        moveTo(18f, 6f)
        lineTo(6f, 18f)
    }.build()
}

internal val CheckIcon: ImageVector by lazy {
    ImageVector.Builder(
        defaultWidth = 16.dp, defaultHeight = 16.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).path(
        stroke = SolidColor(Color.White), strokeLineWidth = 2.5f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(5f, 12f)
        lineTo(10f, 17f)
        lineTo(20f, 7f)
    }.build()
}
