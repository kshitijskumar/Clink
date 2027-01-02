package org.example.clink.feature.share

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_check
import clink.shared.generated.resources.ic_close
import clink.shared.generated.resources.ic_lock
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.ClinkTheme
import org.example.clink.core.ui.PrivateIcon
import org.example.clink.core.ui.SetUpLockSheet
import org.example.clink.data.links.LinkGroup
import org.jetbrains.compose.resources.vectorResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(
    viewModel: ShareSheetViewModel,
    onSaved: (message: String) -> Unit,
    onClose: () -> Unit,
) {
    var setUpLock by remember { mutableStateOf(false) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is ShareSheetEffect.Saved -> onSaved(effect.message)
            ShareSheetEffect.Close -> try {
                if (sheetState.isVisible) sheetState.hide()
            } finally {
                onClose()
            }
            ShareSheetEffect.OpenSetUpLock -> setUpLock = true
        }
    }

    ClinkTheme {
        ShareSheetContent(state, sheetState, viewModel::onIntent)
        if (setUpLock) {
            SetUpLockSheet { openSettings ->
                setUpLock = false
                if (openSettings) viewModel.onIntent(ShareSheetIntent.ScreenLockSettingsTapped)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheetContent(
    state: ShareSheetState,
    sheetState: SheetState,
    onIntent: (ShareSheetIntent) -> Unit,
) {
    val colors = ClinkTheme.colors
    ModalBottomSheet(
        onDismissRequest = { onIntent(ShareSheetIntent.Dismiss) },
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
        val fonts = ClinkTheme.fonts
        val inter = fonts.inter
        val grotesk = fonts.grotesk
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Header(grotesk) { onIntent(ShareSheetIntent.Dismiss) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinkCard(state, inter, grotesk)
                state.alreadySavedIn?.let {
                    Text(
                        "Already saved in $it",
                        style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = colors.muted),
                    )
                }
            }
            if (state.groups.isNotEmpty() || state.showLockedChip) {
                GroupPicker(state, inter, onIntent)
            }
            NoteField(state.note, inter) { onIntent(ShareSheetIntent.NoteChanged(it)) }
            if (state.saveError) {
                Text(
                    "Couldn't save. Try again.",
                    style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = colors.errorText),
                )
            }
            Buttons(state, inter, onIntent)
        }
    }
}

@Composable
private fun Header(grotesk: FontFamily, onClose: () -> Unit) {
    val colors = ClinkTheme.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Save to Clink",
            modifier = Modifier.weight(1f),
            style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = colors.ink),
        )
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(vectorResource(Res.drawable.ic_close), contentDescription = "Close", tint = colors.muted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun LinkCard(state: ShareSheetState, inter: FontFamily, grotesk: FontFamily) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.surface).border(1.dp, colors.cardBorder, shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val link = state.link
        if (link == null) {
            Text(
                "No link found",
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = colors.muted),
            )
            return@Row
        }
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).background(colors.tileBg),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                link.letter.toString(),
                style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = colors.muted),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                link.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.ink),
            )
            Text(
                link.domain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.muted),
            )
            state.senderAppName?.let {
                Text(
                    "Shared from $it",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.muted),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupPicker(state: ShareSheetState, inter: FontFamily, onIntent: (ShareSheetIntent) -> Unit) {
    val colors = ClinkTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Group",
            style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.ink),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.groups.forEach { group ->
                GroupChip(group, selected = group.id == state.selectedGroupId, inter) {
                    onIntent(ShareSheetIntent.SelectGroup(group.id))
                }
            }
            if (state.showLockedChip) LockedChip(inter) { onIntent(ShareSheetIntent.UnlockTapped) }
        }
        if (state.showLockedChip) {
            Text(
                "Private groups stay hidden until you unlock them.",
                style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.muted),
            )
        }
    }
}

@Composable
private fun GroupChip(group: LinkGroup, selected: Boolean, inter: FontFamily, onSelect: () -> Unit) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(20.dp)
    val background = when {
        selected -> colors.accent
        group.isPrivate -> colors.raised
        else -> colors.surface
    }
    val content = when {
        selected -> colors.onFilled
        group.isPrivate -> colors.onRaised
        else -> colors.ink
    }
    val outlined = !selected && !group.isPrivate
    Row(
        Modifier.height(40.dp).clip(shape)
            .background(background)
            .then(if (outlined) Modifier.border(BorderStroke(1.dp, colors.controlBorder), shape) else Modifier)
            .clickable { if (!selected) onSelect() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (selected) Icon(vectorResource(Res.drawable.ic_check), contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        if (group.isPrivate) PrivateIcon(16.dp, content)
        Text(
            group.name,
            style = TextStyle(
                fontFamily = inter,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 14.sp,
                color = content,
            ),
        )
    }
}

/** Stands in for the private groups until the phone confirms its owner. */
@Composable
private fun LockedChip(inter: FontFamily, onClick: () -> Unit) {
    val colors = ClinkTheme.colors
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(20.dp))
            .background(colors.raised)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(vectorResource(Res.drawable.ic_lock), contentDescription = null, tint = colors.onRaised, modifier = Modifier.size(15.dp))
        Text(
            "Private",
            style = TextStyle(fontFamily = inter, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = colors.onRaised),
        )
    }
}

@Composable
private fun NoteField(note: String, inter: FontFamily, onChange: (String) -> Unit) {
    val colors = ClinkTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            buildAnnotatedString {
                append("Note")
                withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = colors.muted)) { append(" (optional)") }
            },
            style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.ink),
        )
        val shape = RoundedCornerShape(10.dp)
        BasicTextField(
            value = note,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(fontFamily = inter, fontSize = 14.sp, color = colors.ink),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier.fillMaxWidth().height(44.dp).clip(shape).background(colors.surface)
                .border(1.dp, colors.controlBorder, shape),
            decorationBox = { inner ->
                Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                    if (note.isEmpty()) {
                        Text(
                            "Why you saved it — e.g. try this Sunday",
                            maxLines = 1,
                            style = TextStyle(fontFamily = inter, fontSize = 14.sp, color = colors.muted),
                        )
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun Buttons(state: ShareSheetState, inter: FontFamily, onIntent: (ShareSheetIntent) -> Unit) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val label = TextStyle(
        fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, textAlign = TextAlign.Center,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.weight(1f).height(52.dp).alpha(if (state.canSaveToInbox) 1f else 0.4f)
                .clip(shape).background(colors.surface).border(1.dp, colors.controlBorder, shape)
                .clickable(enabled = state.canSaveToInbox) { onIntent(ShareSheetIntent.SaveToInbox) },
            contentAlignment = Alignment.Center,
        ) { Text("Inbox", style = label.copy(color = colors.ink)) }
        Box(
            Modifier.weight(2f).height(52.dp).alpha(if (state.canSaveToGroup) 1f else 0.4f)
                .clip(shape).background(colors.accent)
                .clickable(enabled = state.canSaveToGroup) { onIntent(ShareSheetIntent.SaveToGroup) },
            contentAlignment = Alignment.Center,
        ) { Text(state.primaryButtonLabel, maxLines = 1, style = label.copy(color = colors.onFilled)) }
    }
}
