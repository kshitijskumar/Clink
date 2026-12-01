package org.example.clink.feature.move

import androidx.compose.foundation.Image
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_check
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.Accent
import org.example.clink.core.ui.CardBorder
import org.example.clink.core.ui.Ink
import org.example.clink.core.ui.Muted
import org.example.clink.core.ui.ScreenBg
import org.example.clink.core.ui.Surface
import org.example.clink.core.ui.interFamily
import org.example.clink.core.ui.spaceGroteskFamily
import org.example.clink.feature.share.HandleColor
import org.example.clink.feature.share.Scrim
import org.jetbrains.compose.resources.vectorResource

private val RowDivider = Color(0xFFECEAE4)
private val RadioBorder = Color(0xFFC9C6BE)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupPickerSheet(
    viewModel: GroupPickerViewModel,
    onClose: () -> Unit,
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
        }
    }

    ModalBottomSheet(
        onDismissRequest = { viewModel.onIntent(GroupPickerIntent.Dismiss) },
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
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Move to group",
                    style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Ink),
                )
                Text(
                    state.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = Muted),
                )
            }
            val card = RoundedCornerShape(14.dp)
            Column(Modifier.fillMaxWidth().clip(card).background(Surface).border(1.dp, CardBorder, card)) {
                state.rows.forEachIndexed { i, row ->
                    PickerRowItem(row, i < state.rows.lastIndex, inter, grotesk) {
                        viewModel.onIntent(GroupPickerIntent.Pick(row.groupId))
                    }
                }
            }
            // TODO(flow 4): New group row
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(Accent)
                    .clickable { viewModel.onIntent(GroupPickerIntent.Confirm) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    state.cta,
                    maxLines = 1,
                    style = TextStyle(
                        fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                        textAlign = TextAlign.Center, color = Color.White,
                    ),
                )
            }
        }
    }
}

@Composable
private fun PickerRowItem(row: PickerRow, divider: Boolean, inter: FontFamily, grotesk: FontFamily, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(54.dp).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(row.tint),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                row.letter.toString(),
                style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Ink),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(row.name, style = TextStyle(fontFamily = inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Ink))
            Text(row.subtitle, style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = Muted))
        }
        if (row.selected) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) {
                Image(vectorResource(Res.drawable.ic_check), contentDescription = "Selected", modifier = Modifier.size(14.dp))
            }
        } else {
            Box(Modifier.size(22.dp).border(2.dp, RadioBorder, CircleShape))
        }
    }
    if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(RowDivider))
}
