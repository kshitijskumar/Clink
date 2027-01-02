package org.example.clink.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_fingerprint
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.vectorResource

/** Tells the user that private groups need a screen lock. [onClose] is true to open the phone's settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetUpLockSheet(onClose: (openSettings: Boolean) -> Unit) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    // The first button tapped decides; taps and swipes while the sheet slides away are ignored.
    var closing by remember { mutableStateOf(false) }
    val close = { openSettings: Boolean ->
        if (!closing) {
            closing = true
            // A hide that was cut short, as when the sheet leaves the screen, must not open the settings.
            scope.launch { sheetState.hide() }.invokeOnCompletion { cause -> onClose(openSettings && cause == null) }
        }
    }

    val colors = ClinkTheme.colors
    val fonts = ClinkTheme.fonts
    ModalBottomSheet(
        onDismissRequest = {
            if (!closing) {
                closing = true
                onClose(false)
            }
        },
        sheetState = sheetState,
        containerColor = colors.sheetBg,
        contentColor = colors.ink,
        scrimColor = colors.scrim,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                Modifier.padding(top = 12.dp).size(width = 40.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp)).background(colors.handleColor),
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(colors.chipBg), contentAlignment = Alignment.Center) {
                Icon(vectorResource(Res.drawable.ic_fingerprint), contentDescription = null, tint = colors.muted, modifier = Modifier.size(32.dp))
            }
            Text(
                "Set up a screen lock first",
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = fonts.grotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = colors.ink),
            )
            Text(
                "Private groups open with your phone's fingerprint, face or screen lock. " +
                    "Add a screen lock in your phone's settings, then come back.",
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = fonts.inter, fontSize = 14.sp, lineHeight = 20.sp, color = colors.muted),
            )
            SheetButton("Open phone settings", colors.accent, colors.onFilled, outlined = false) { close(true) }
            SheetButton("Not now", colors.surface, colors.ink, outlined = true) { close(false) }
        }
    }
}

@Composable
private fun SheetButton(label: String, background: Color, textColor: Color, outlined: Boolean, onClick: () -> Unit) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.fillMaxWidth().height(52.dp).clip(shape).background(background)
            .then(if (outlined) Modifier.border(1.dp, colors.controlBorder, shape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(fontFamily = ClinkTheme.fonts.inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = textColor),
        )
    }
}
