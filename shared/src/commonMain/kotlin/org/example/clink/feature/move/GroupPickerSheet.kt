package org.example.clink.feature.move

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_check
import clink.shared.generated.resources.ic_fingerprint
import clink.shared.generated.resources.ic_lock
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.ClinkTheme
import org.example.clink.core.ui.PrivateIcon
import org.jetbrains.compose.resources.vectorResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupPickerSheet(
    viewModel: GroupPickerViewModel,
    onClose: () -> Unit,
    onSetUpLock: () -> Unit,
    showMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            GroupPickerEffect.Hide -> sheetState.hide()
            is GroupPickerEffect.ShowMessage -> showMessage(effect.text)
            GroupPickerEffect.Close -> try {
                if (sheetState.isVisible) sheetState.hide()
            } finally {
                onClose()
            }
            GroupPickerEffect.OpenSetUpLock -> onSetUpLock()
        }
    }

    val colors = ClinkTheme.colors
    ModalBottomSheet(
        onDismissRequest = { viewModel.onIntent(GroupPickerIntent.Dismiss) },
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
        if (!state.loaded) return@ModalBottomSheet
        val fonts = ClinkTheme.fonts
        val inter = fonts.inter
        val grotesk = fonts.grotesk
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Move to group",
                    style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = colors.ink),
                )
                Text(
                    state.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = colors.muted),
                )
            }
            val card = RoundedCornerShape(14.dp)
            Column(Modifier.fillMaxWidth().clip(card).background(colors.surface).border(1.dp, colors.cardBorder, card)) {
                // Inbox comes last, so every row above it has a divider.
                state.rows.forEach { row ->
                    PickerRowItem(row, divider = true, inter, grotesk) {
                        viewModel.onIntent(GroupPickerIntent.Pick(row.groupId))
                    }
                }
                if (state.showLockedRow) {
                    LockedRow(inter) { viewModel.onIntent(GroupPickerIntent.UnlockTapped) }
                }
                state.inbox?.let { row ->
                    PickerRowItem(row, divider = false, inter, grotesk) {
                        viewModel.onIntent(GroupPickerIntent.Pick(row.groupId))
                    }
                }
            }
            // TODO(flow 4): New group row
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(colors.accent)
                    .clickable { viewModel.onIntent(GroupPickerIntent.Confirm) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    state.cta,
                    maxLines = 1,
                    style = TextStyle(
                        fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                        textAlign = TextAlign.Center, color = colors.onFilled,
                    ),
                )
            }
        }
    }
}

@Composable
private fun PickerRowItem(row: PickerRow, divider: Boolean, inter: FontFamily, grotesk: FontFamily, onClick: () -> Unit) {
    val colors = ClinkTheme.colors
    val swatch = row.colour?.let(colors::groupSwatch)
    val tileBg = swatch?.background ?: colors.tileBg
    val tileLetter = swatch?.letter ?: colors.ink
    Row(
        Modifier.fillMaxWidth().height(54.dp).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(tileBg),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                row.letter.toString(),
                style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = tileLetter),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    row.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                    style = TextStyle(fontFamily = inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = colors.ink),
                )
                if (row.isPrivate) PrivateIcon(14.dp, colors.muted)
            }
            Text(row.subtitle, style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.muted))
        }
        if (row.selected) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(colors.accent), contentAlignment = Alignment.Center) {
                Icon(vectorResource(Res.drawable.ic_check), contentDescription = "Selected", tint = colors.onFilled, modifier = Modifier.size(14.dp))
            }
        } else {
            Box(Modifier.size(22.dp).border(2.dp, colors.radioBorder, CircleShape))
        }
    }
    if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.rowDivider))
}

@Composable
private fun LockedRow(inter: FontFamily, onClick: () -> Unit) {
    val colors = ClinkTheme.colors
    Row(
        Modifier.fillMaxWidth().height(54.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(colors.raised),
            contentAlignment = Alignment.Center,
        ) {
            Icon(vectorResource(Res.drawable.ic_lock), contentDescription = null, tint = colors.onRaised, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("Private groups", style = TextStyle(fontFamily = inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = colors.ink))
            Text("Unlock to choose one", style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.muted))
        }
        Icon(vectorResource(Res.drawable.ic_fingerprint), contentDescription = null, tint = colors.accentText, modifier = Modifier.size(20.dp))
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.rowDivider))
}
