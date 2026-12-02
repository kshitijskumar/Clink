package org.example.clink.feature.link

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_back
import clink.shared.generated.resources.ic_chevron_right
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.Accent
import org.example.clink.core.ui.CardBorder
import org.example.clink.core.ui.ControlBorder
import org.example.clink.core.ui.DeleteRed
import org.example.clink.core.ui.Ink
import org.example.clink.core.ui.LinkTileBg
import org.example.clink.core.ui.Muted
import org.example.clink.core.ui.RowDivider
import org.example.clink.core.ui.ScreenBg
import org.example.clink.core.ui.Surface
import org.example.clink.core.ui.TileText
import org.example.clink.core.ui.interFamily
import org.example.clink.core.ui.spaceGroteskFamily
import org.jetbrains.compose.resources.vectorResource


@Composable
fun LinkDetailScreen(
    viewModel: LinkDetailViewModel,
    focusNote: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onOpenGroupPicker: () -> Unit,
    showMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val inter = interFamily()
    val grotesk = spaceGroteskFamily()

    CollectEffects(viewModel.effects) {
        when (it) {
            is LinkDetailEffect.ShowMessage -> showMessage(it.text)
            LinkDetailEffect.Close -> onClose()
            LinkDetailEffect.OpenGroupPicker -> onOpenGroupPicker()
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onIntent(LinkDetailIntent.Resumed)
        onPauseOrDispose { viewModel.onIntent(LinkDetailIntent.ScreenLeft) }
    }

    val noteFocus = remember { FocusRequester() }
    var focusRequested by remember { mutableStateOf(false) }
    LaunchedEffect(state.loaded) {
        if (focusNote && state.loaded && !focusRequested) {
            focusRequested = true
            noteFocus.requestFocus()
        }
    }

    val onIntent = viewModel::onIntent
    Column(
        Modifier.fillMaxSize().background(ScreenBg).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.align(Alignment.CenterStart).offset(x = (-12).dp).size(44.dp).clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(vectorResource(Res.drawable.ic_back), contentDescription = "Back", tint = Color.Unspecified)
            }
            Text("Link", style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink))
        }
        if (state.loaded) {
            Box(
                Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(14.dp)).background(LinkTileBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    state.letter.toString(),
                    style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 40.sp, color = TileText),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    state.title,
                    style = TextStyle(
                        fontFamily = inter, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 25.sp, color = Ink,
                    ),
                )
                Text(state.url, style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = Muted))
            }
            Box(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp)).background(Accent)
                    .clickable { onIntent(LinkDetailIntent.OpenTapped) },
                contentAlignment = Alignment.Center,
            ) {
                Text("Open", style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White))
            }
            val cardShape = RoundedCornerShape(14.dp)
            Column(Modifier.fillMaxWidth().clip(cardShape).background(Surface).border(1.dp, CardBorder, cardShape)) {
                InfoRow(
                    "Group", state.groupName, 48, true, inter, bold = true,
                    onClick = { onIntent(LinkDetailIntent.GroupTapped) },
                )
                state.sourceApp?.let { InfoRow("Shared from", it, 44, true, inter) }
                InfoRow("Saved", state.savedText, 44, false, inter)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Note", style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink))
                val noteShape = RoundedCornerShape(10.dp)
                BasicTextField(
                    value = state.note,
                    onValueChange = { onIntent(LinkDetailIntent.NoteChanged(it)) },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 66.dp).focusRequester(noteFocus).clip(noteShape)
                        .background(Surface).border(1.dp, ControlBorder, noteShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    minLines = 2,
                    textStyle = TextStyle(fontFamily = inter, fontSize = 14.sp, color = Ink),
                    cursorBrush = SolidColor(Ink),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.offset(x = (-10).dp)) {
                TextAction("Copy link", inter) { onIntent(LinkDetailIntent.CopyTapped) }
                TextAction("Share", inter) { onIntent(LinkDetailIntent.ShareTapped) }
                TextAction("Delete link", inter, DeleteRed) { onIntent(LinkDetailIntent.DeleteTapped) }
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String, value: String, height: Int, divider: Boolean, inter: FontFamily, bold: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().height(height.dp).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = TextStyle(fontFamily = inter, fontSize = 14.sp, color = Muted))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                value,
                style = TextStyle(
                    fontFamily = inter, fontSize = 14.sp, color = Ink,
                    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                ),
            )
            if (onClick != null) {
                Icon(vectorResource(Res.drawable.ic_chevron_right), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(18.dp))
            }
        }
    }
    if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(RowDivider))
}

@Composable
private fun TextAction(label: String, inter: FontFamily, color: Color = Ink, onClick: () -> Unit) {
    Box(
        Modifier.height(44.dp).clickable(onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = color))
    }
}
