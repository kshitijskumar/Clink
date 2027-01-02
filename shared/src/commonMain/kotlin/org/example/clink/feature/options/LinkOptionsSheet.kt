package org.example.clink.feature.options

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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_copy
import clink.shared.generated.resources.ic_delete
import clink.shared.generated.resources.ic_edit
import clink.shared.generated.resources.ic_move
import clink.shared.generated.resources.ic_open
import clink.shared.generated.resources.ic_share
import clink.shared.generated.resources.ic_unread
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.ClinkTheme
import org.example.clink.core.ui.PrivateIcon
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.vectorResource


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkOptionsSheet(
    viewModel: LinkOptionsViewModel,
    onClose: () -> Unit,
    onMove: () -> Unit,
    onEditNote: () -> Unit,
    showMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            LinkOptionsEffect.Hide -> sheetState.hide()
            is LinkOptionsEffect.ShowMessage -> showMessage(effect.text)
            LinkOptionsEffect.Close, LinkOptionsEffect.OpenMovePicker, LinkOptionsEffect.OpenEditNote -> try {
                if (sheetState.isVisible) sheetState.hide()
            } finally {
                when (effect) {
                    LinkOptionsEffect.OpenMovePicker -> onMove()
                    LinkOptionsEffect.OpenEditNote -> onEditNote()
                    else -> onClose()
                }
            }
        }
    }

    val colors = ClinkTheme.colors
    ModalBottomSheet(
        onDismissRequest = { viewModel.onIntent(LinkOptionsIntent.Dismiss) },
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
        val onIntent = viewModel::onIntent
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(colors.linkTileBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        state.letter.toString(),
                        style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.tileText),
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            state.groupName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                            style = TextStyle(fontFamily = inter, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = colors.muted),
                        )
                        if (state.isPrivate) PrivateIcon(14.dp, colors.muted)
                    }
                    Text(
                        state.title,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.ink),
                    )
                    Text(
                        state.domain,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.muted),
                    )
                }
            }
            val card = RoundedCornerShape(14.dp)
            Column(Modifier.fillMaxWidth().clip(card).background(colors.surface).border(1.dp, colors.cardBorder, card)) {
                OptionRow(Res.drawable.ic_open, "Open", colors.ink, true, inter) { onIntent(LinkOptionsIntent.Open) }
                OptionRow(Res.drawable.ic_move, "Move to group", colors.ink, true, inter) { onIntent(LinkOptionsIntent.Move) }
                OptionRow(Res.drawable.ic_edit, "Edit note", colors.ink, true, inter) { onIntent(LinkOptionsIntent.EditNote) }
                OptionRow(Res.drawable.ic_copy, "Copy link", colors.ink, true, inter) { onIntent(LinkOptionsIntent.Copy) }
                OptionRow(Res.drawable.ic_share, "Share", colors.ink, true, inter) { onIntent(LinkOptionsIntent.Share) }
                OptionRow(
                    Res.drawable.ic_unread, if (state.read) "Mark as unread" else "Mark as read", colors.ink, false, inter,
                ) { onIntent(LinkOptionsIntent.ToggleRead) }
            }
            Column(Modifier.fillMaxWidth().clip(card).background(colors.surface).border(1.dp, colors.cardBorder, card)) {
                OptionRow(Res.drawable.ic_delete, "Delete link", colors.deleteRed, false, inter, bold = true) {
                    onIntent(LinkOptionsIntent.Delete)
                }
            }
        }
    }
}

@Composable
private fun OptionRow(
    icon: DrawableResource, label: String, color: Color, divider: Boolean, inter: FontFamily,
    bold: Boolean = false, onClick: () -> Unit,
) {
    val colors = ClinkTheme.colors
    Row(
        Modifier.fillMaxWidth().height(50.dp).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(vectorResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Text(
            label,
            style = TextStyle(
                fontFamily = inter, fontSize = 15.sp, color = color,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            ),
        )
    }
    if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.rowDivider))
}
