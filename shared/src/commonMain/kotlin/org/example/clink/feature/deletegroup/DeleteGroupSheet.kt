package org.example.clink.feature.deletegroup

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.ClinkTheme
import org.example.clink.data.links.LinksOnDelete

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteGroupSheet(
    viewModel: DeleteGroupViewModel,
    onClose: () -> Unit,
    onDeleted: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    CollectEffects(viewModel.effects) { effect ->
        try {
            if (sheetState.isVisible) sheetState.hide()
        } finally {
            when (effect) {
                DeleteGroupEffect.Close -> onClose()
                DeleteGroupEffect.Deleted -> onDeleted()
            }
        }
    }

    val colors = ClinkTheme.colors
    ModalBottomSheet(
        onDismissRequest = { viewModel.onIntent(DeleteGroupIntent.Dismiss) },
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
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                state.title,
                style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = colors.ink),
            )
            state.question?.let { question ->
                Text(question, style = TextStyle(fontFamily = inter, fontSize = 14.sp, color = colors.muted))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OptionCard(
                        "Move links to Inbox",
                        "Only the group goes. You can re-sort the links later.",
                        state.choice == LinksOnDelete.MoveToInbox,
                        !state.busy,
                        inter,
                    ) { onIntent(DeleteGroupIntent.ChoicePicked(LinksOnDelete.MoveToInbox)) }
                    OptionCard(
                        "Delete links too",
                        state.deleteLinksHint.orEmpty(),
                        state.choice == LinksOnDelete.Delete,
                        !state.busy,
                        inter,
                    ) { onIntent(DeleteGroupIntent.ChoicePicked(LinksOnDelete.Delete)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton(
                    "Cancel", Modifier.weight(1f), !state.busy, inter,
                    background = colors.surface, textColor = colors.ink, outlined = true,
                ) { onIntent(DeleteGroupIntent.Dismiss) }
                ActionButton(
                    state.confirmLabel, Modifier.weight(1f), !state.busy, inter,
                    background = colors.deleteFill, textColor = colors.onFilled, outlined = false,
                ) { onIntent(DeleteGroupIntent.Confirm) }
            }
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    modifier: Modifier,
    enabled: Boolean,
    inter: FontFamily,
    background: Color,
    textColor: Color,
    outlined: Boolean,
    onClick: () -> Unit,
) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.height(52.dp).alpha(if (enabled) 1f else 0.4f).clip(shape).background(background)
            .then(if (outlined) Modifier.border(1.dp, colors.controlBorder, shape) else Modifier)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = textColor),
        )
    }
}

@Composable
private fun OptionCard(
    title: String,
    hint: String,
    selected: Boolean,
    enabled: Boolean,
    inter: FontFamily,
    onClick: () -> Unit,
) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.cardBorder, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(20.dp).clip(CircleShape).border(if (selected) 6.dp else 2.dp, if (selected) colors.accent else colors.radioBorder, CircleShape),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.ink))
            Text(hint, style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = colors.muted))
        }
    }
}
