package org.example.clink.feature.groupsheet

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.Accent
import org.example.clink.core.ui.ControlBorder
import org.example.clink.core.ui.HandleColor
import org.example.clink.core.ui.Ink
import org.example.clink.core.ui.LetterTile
import org.example.clink.core.ui.Muted
import org.example.clink.core.ui.ScreenBg
import org.example.clink.core.ui.Scrim
import org.example.clink.core.ui.Surface
import org.example.clink.core.ui.interFamily
import org.example.clink.core.ui.spaceGroteskFamily
import org.example.clink.core.ui.tint
import org.example.clink.data.links.GroupColour
import org.example.clink.feature.share.ErrorText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupSheet(
    viewModel: GroupSheetViewModel,
    onClose: () -> Unit,
    onOpenGroup: (String) -> Unit,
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
                GroupSheetEffect.Close -> onClose()
                is GroupSheetEffect.OpenGroup -> onOpenGroup(effect.groupId)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { viewModel.onIntent(GroupSheetIntent.Dismiss) },
        sheetState = sheetState,
        containerColor = ScreenBg,
        scrimColor = Scrim,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                Modifier.padding(top = 12.dp).size(width = 40.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp)).background(HandleColor),
            )
        },
    ) {
        if (!state.loaded) return@ModalBottomSheet
        val inter = interFamily()
        val grotesk = spaceGroteskFamily()
        val onIntent = viewModel::onIntent
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.title,
                    modifier = Modifier.weight(1f),
                    style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Ink),
                )
                Box(
                    Modifier.height(44.dp).clickable { onIntent(GroupSheetIntent.Dismiss) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Cancel",
                        style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Muted),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Name",
                    style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LetterTile(state.mark, 44, 12, 18, state.draft.colour.tint, Ink, grotesk)
                    val shape = RoundedCornerShape(10.dp)
                    BasicTextField(
                        value = state.draft.name,
                        onValueChange = { onIntent(GroupSheetIntent.NameChanged(it)) },
                        modifier = Modifier.weight(1f).height(44.dp).clip(shape).background(Surface)
                            .border(2.dp, Accent, shape).padding(horizontal = 14.dp),
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Ink),
                        cursorBrush = SolidColor(Ink),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        decorationBox = { inner -> Box(contentAlignment = Alignment.CenterStart) { inner() } },
                    )
                }
                Text(
                    "The first letter becomes the group's mark.",
                    style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = Muted),
                )
                state.error?.let {
                    Text(it, style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = ErrorText))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Colour",
                    style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GroupColour.entries.forEach { colour ->
                        Swatch(colour, colour == state.draft.colour) { onIntent(GroupSheetIntent.ColourPicked(colour)) }
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth().height(52.dp).alpha(if (state.canSubmit) 1f else 0.4f)
                    .clip(RoundedCornerShape(14.dp)).background(Accent)
                    .clickable(enabled = state.canSubmit) { onIntent(GroupSheetIntent.Submit) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    state.cta,
                    style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White),
                )
            }
        }
    }
}

@Composable
private fun Swatch(colour: GroupColour, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(colour.tint)
            .border(if (selected) 3.dp else 1.dp, if (selected) Ink else ControlBorder, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = if (selected) "${colour.name}, selected" else colour.name },
    )
}
