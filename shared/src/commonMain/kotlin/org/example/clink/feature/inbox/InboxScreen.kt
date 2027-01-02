package org.example.clink.feature.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_back
import clink.shared.generated.resources.ic_check
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.ClinkTheme
import org.example.clink.core.ui.PrivateIcon
import org.example.clink.core.ui.LinkCard
import org.jetbrains.compose.resources.vectorResource

@Composable
fun InboxScreen(
    viewModel: InboxViewModel,
    onBack: () -> Unit,
    onOpenLinkOptions: (String) -> Unit,
    onOpenGroupPicker: (String) -> Unit,
    showMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = ClinkTheme.colors
    val fonts = ClinkTheme.fonts
    val inter = fonts.inter
    val grotesk = fonts.grotesk

    CollectEffects(viewModel.effects) {
        when (it) {
            is InboxEffect.ShowMessage -> showMessage(it.text)
            is InboxEffect.OpenLinkOptions -> onOpenLinkOptions(it.url)
            is InboxEffect.OpenGroupPicker -> onOpenGroupPicker(it.url)
            InboxEffect.Close -> onBack()
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onIntent(InboxIntent.Resumed)
        onPauseOrDispose { viewModel.onIntent(InboxIntent.Paused) }
    }

    val onIntent = viewModel::onIntent
    Column(
        Modifier.fillMaxSize().background(colors.screenBg).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp),
    ) {
        Box(
            Modifier.offset(x = (-12).dp).size(44.dp).clip(CircleShape).clickable { onIntent(InboxIntent.BackTapped) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(vectorResource(Res.drawable.ic_back), contentDescription = "Back", tint = colors.ink)
        }
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Inbox",
                style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = colors.ink),
            )
            Text(state.countText, style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = colors.muted))
        }
        if (state.empty) {
            EmptyMessage("All sorted", "Every link has a group.", inter)
        } else {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.rows, key = { it.link.url }) { row ->
                    LinkCard(
                        row.link, inter, grotesk,
                        onTap = { onIntent(InboxIntent.LinkTapped(row.link.url)) },
                        onOptions = { onIntent(InboxIntent.LinkOptionsRequested(row.link.url)) },
                        footer = { Actions(row, inter, onIntent) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Actions(row: InboxRow, inter: FontFamily, onIntent: (InboxIntent) -> Unit) {
    val colors = ClinkTheme.colors
    val url = row.link.url
    val suggestion = row.suggestion
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (suggestion != null) {
            val swatch = colors.groupSwatch(suggestion.colour)
            ActionButton(
                "Add to ${suggestion.name}", inter, Modifier.weight(1f),
                background = swatch.background, contentColor = swatch.letter, check = true, isPrivate = suggestion.isPrivate,
            ) { onIntent(InboxIntent.SuggestionAccepted(url)) }
            ActionButton("Other group", inter, Modifier) { onIntent(InboxIntent.ChooseGroupRequested(url)) }
        } else {
            ActionButton("Choose group", inter, Modifier.weight(1f)) { onIntent(InboxIntent.ChooseGroupRequested(url)) }
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    inter: FontFamily,
    modifier: Modifier,
    background: Color? = null,
    contentColor: Color = ClinkTheme.colors.ink,
    check: Boolean = false,
    isPrivate: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.height(40.dp).clip(shape)
            .then(if (background != null) Modifier.background(background) else Modifier.border(1.dp, colors.controlBorder, shape))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (check) Icon(vectorResource(Res.drawable.ic_check), contentDescription = null, tint = contentColor, modifier = Modifier.size(14.dp))
        Text(
            label, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
            style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = contentColor),
        )
        if (isPrivate) PrivateIcon(14.dp, contentColor)
    }
}

@Composable
private fun ColumnScope.EmptyMessage(title: String, body: String, inter: FontFamily) {
    val colors = ClinkTheme.colors
    Column(
        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title, textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = colors.ink),
        )
        Text(
            body, textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = inter, fontSize = 14.sp, lineHeight = 21.sp, color = colors.muted),
        )
    }
}
