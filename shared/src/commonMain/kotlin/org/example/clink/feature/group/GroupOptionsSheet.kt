package org.example.clink.feature.group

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
import org.example.clink.core.ui.ClinkTheme
import org.example.clink.core.ui.LetterTile
import org.example.clink.core.ui.PRIVATE_ON_SUBTITLE
import org.example.clink.core.ui.PrivateIcon
import org.example.clink.core.ui.PrivateSwitchRow
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.vectorResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupOptionsSheet(
    header: GroupHeader,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onPrivateChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val colors = ClinkTheme.colors
    val fonts = ClinkTheme.fonts
    val inter = fonts.inter
    val grotesk = fonts.grotesk
    val swatch = colors.groupSwatch(header.colour)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LetterTile(header.letter, 44, 10, 16, swatch.background, swatch.letter, grotesk)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            header.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                            style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.ink),
                        )
                        if (header.isPrivate) PrivateIcon(16.dp, colors.ink)
                    }
                    Text(
                        header.countText,
                        style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.muted),
                    )
                }
            }
            val card = RoundedCornerShape(14.dp)
            fun hideThen(action: () -> Unit) {
                scope.launch {
                    try {
                        if (sheetState.isVisible) sheetState.hide()
                    } finally {
                        action()
                        // The page ignores the action while Private is switching, so the hidden sheet is closed here.
                        onDismiss()
                    }
                }
            }
            OptionCard(
                card, Res.drawable.ic_edit, "Rename & change colour",
                TextStyle(fontFamily = inter, fontSize = 15.sp, color = colors.ink),
            ) { hideThen(onRename) }
            // The sheet stays: it goes with the page on success, and is still needed after a refused check.
            PrivateSwitchRow(
                checked = header.isPrivate,
                subtitle = if (header.isPrivate) {
                    PRIVATE_ON_SUBTITLE
                } else {
                    "Hide it from Home · open it with your fingerprint, face or screen lock"
                },
                onChange = onPrivateChange,
            )
            OptionCard(
                card, Res.drawable.ic_delete, "Delete group",
                TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.deleteRed),
            ) { hideThen(onDelete) }
        }
    }
}

@Composable
private fun OptionCard(
    shape: RoundedCornerShape,
    icon: DrawableResource,
    label: String,
    style: TextStyle,
    onClick: () -> Unit,
) {
    val colors = ClinkTheme.colors
    Column(Modifier.fillMaxWidth().clip(shape).background(colors.surface).border(1.dp, colors.cardBorder, shape)) {
        Row(
            Modifier.fillMaxWidth().height(50.dp).clickable(onClick = onClick).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(vectorResource(icon), contentDescription = null, tint = style.color, modifier = Modifier.size(20.dp))
            Text(label, style = style)
        }
    }
}
