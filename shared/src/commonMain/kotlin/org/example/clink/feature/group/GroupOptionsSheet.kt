package org.example.clink.feature.group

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_delete
import clink.shared.generated.resources.ic_edit
import kotlinx.coroutines.launch
import org.example.clink.core.ui.CardBorder
import org.example.clink.core.ui.DeleteRed
import org.example.clink.core.ui.HandleColor
import org.example.clink.core.ui.Ink
import org.example.clink.core.ui.LetterTile
import org.example.clink.core.ui.Muted
import org.example.clink.core.ui.ScreenBg
import org.example.clink.core.ui.Scrim
import org.example.clink.core.ui.Surface
import org.example.clink.core.ui.interFamily
import org.example.clink.core.ui.spaceGroteskFamily
import org.jetbrains.compose.resources.vectorResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupOptionsSheet(
    header: GroupHeader,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val inter = interFamily()
    val grotesk = spaceGroteskFamily()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LetterTile(header.letter, 44, 10, 16, header.tint, Ink, grotesk)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        header.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink),
                    )
                    Text(
                        header.countText,
                        style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = Muted),
                    )
                }
            }
            val card = RoundedCornerShape(14.dp)
            Column(Modifier.fillMaxWidth().clip(card).background(Surface).border(1.dp, CardBorder, card)) {
                Row(
                    Modifier.fillMaxWidth().height(50.dp)
                        .clickable {
                            scope.launch {
                                try {
                                    if (sheetState.isVisible) sheetState.hide()
                                } finally {
                                    onRename()
                                }
                            }
                        }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(vectorResource(Res.drawable.ic_edit), contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        "Rename & change colour",
                        style = TextStyle(fontFamily = inter, fontSize = 15.sp, color = Ink),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().clip(card).background(Surface).border(1.dp, CardBorder, card)) {
                Row(
                    Modifier.fillMaxWidth().height(50.dp)
                        .clickable {
                            scope.launch {
                                try {
                                    if (sheetState.isVisible) sheetState.hide()
                                } finally {
                                    onDelete()
                                }
                            }
                        }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(vectorResource(Res.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        "Delete group",
                        style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = DeleteRed),
                    )
                }
            }
        }
    }
}
