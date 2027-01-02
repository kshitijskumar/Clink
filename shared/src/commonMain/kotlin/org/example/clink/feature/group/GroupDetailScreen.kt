package org.example.clink.feature.group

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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import clink.shared.generated.resources.ic_more_vertical
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.ClinkTheme
import org.example.clink.core.ui.LetterTile
import org.example.clink.core.ui.LinkCard
import org.example.clink.core.ui.PrivateIcon
import org.jetbrains.compose.resources.vectorResource

@Composable
fun GroupDetailScreen(
    viewModel: GroupDetailViewModel,
    onBack: () -> Unit,
    onOpenLinkOptions: (String) -> Unit,
    onOpenGroupOptions: () -> Unit,
    onEditGroup: (String) -> Unit,
    onDeleteGroup: () -> Unit,
    onSetUpLock: () -> Unit,
    onGoHome: () -> Unit,
    showMessage: (String) -> Unit,
    showLongMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = ClinkTheme.colors
    val fonts = ClinkTheme.fonts
    val inter = fonts.inter
    val grotesk = fonts.grotesk

    CollectEffects(viewModel.effects) {
        when (it) {
            is GroupDetailEffect.ShowMessage -> showMessage(it.text)
            is GroupDetailEffect.OpenLinkOptions -> onOpenLinkOptions(it.url)
            GroupDetailEffect.OpenGroupOptions -> onOpenGroupOptions()
            is GroupDetailEffect.OpenEditGroup -> onEditGroup(it.groupId)
            GroupDetailEffect.OpenDeleteGroup -> onDeleteGroup()
            GroupDetailEffect.Close -> onBack()
            GroupDetailEffect.OpenSetUpLock -> onSetUpLock()
            is GroupDetailEffect.ShowLongMessage -> showLongMessage(it.text)
            GroupDetailEffect.GoHome -> onGoHome()
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onIntent(GroupDetailIntent.Resumed)
        onPauseOrDispose { viewModel.onIntent(GroupDetailIntent.Paused) }
    }

    val onIntent = viewModel::onIntent
    val header = state.header
    Column(
        Modifier.fillMaxSize().background(colors.screenBg).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp),
    ) {
        Box(
            Modifier.offset(x = (-12).dp).size(44.dp).clip(CircleShape).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(vectorResource(Res.drawable.ic_back), contentDescription = "Back", tint = colors.ink)
        }
        if (header == null) return@Column
        val swatch = colors.groupSwatch(header.colour)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LetterTile(header.letter, 48, 12, 20, swatch.background, swatch.letter, grotesk)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        header.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                        style = TextStyle(
                            fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = colors.ink,
                        ),
                    )
                    if (header.isPrivate) {
                        Box(
                            Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(colors.raised),
                            contentAlignment = Alignment.Center,
                        ) {
                            PrivateIcon(16.dp, colors.onRaised)
                        }
                    }
                }
                Text(header.summary, style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = colors.muted))
            }
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable { onIntent(GroupDetailIntent.MoreTapped) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(vectorResource(Res.drawable.ic_more_vertical), contentDescription = "Group options", tint = colors.muted)
            }
        }
        if (header.linkCount > 0) {
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip("All", state.filter == LinkFilter.All, inter) {
                    onIntent(GroupDetailIntent.FilterPicked(LinkFilter.All))
                }
                FilterChip("Unread", state.filter == LinkFilter.Unread, inter) {
                    onIntent(GroupDetailIntent.FilterPicked(LinkFilter.Unread))
                }
            }
        }
        when (state.empty) {
            GroupEmptyState.None -> LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.rows, key = { it.url }) { row ->
                    LinkCard(
                        row, inter, grotesk,
                        onTap = { onIntent(GroupDetailIntent.LinkTapped(row.url)) },
                        onOptions = { onIntent(GroupDetailIntent.LinkOptionsRequested(row.url)) },
                    )
                }
            }
            GroupEmptyState.NoLinks -> EmptyMessage(
                "No links yet", "Share a link from any app, tap Clink and pick ${header.name}.", inter,
            )
            GroupEmptyState.AllCaughtUp -> EmptyMessage(
                "All caught up", "No unread links in ${header.name}.", inter,
            )
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, inter: FontFamily, onClick: () -> Unit) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.defaultMinSize(minHeight = 36.dp).clip(shape)
            .background(if (selected) colors.ink else colors.surface)
            .then(if (selected) Modifier else Modifier.border(1.dp, colors.controlBorder, shape))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(
                fontFamily = inter, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, fontSize = 13.sp,
                color = if (selected) colors.onInk else colors.ink,
            ),
        )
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
