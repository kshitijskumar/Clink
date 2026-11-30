package org.example.clink.feature.group

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_back
import clink.shared.generated.resources.ic_more_vertical
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.Accent
import org.example.clink.core.ui.CardBorder
import org.example.clink.core.ui.ControlBorder
import org.example.clink.core.ui.Ink
import org.example.clink.core.ui.LetterTile
import org.example.clink.core.ui.LinkTileBg
import org.example.clink.core.ui.Muted
import org.example.clink.core.ui.ScreenBg
import org.example.clink.core.ui.Surface
import org.example.clink.core.ui.TileText
import org.example.clink.core.ui.interFamily
import org.example.clink.core.ui.spaceGroteskFamily
import org.jetbrains.compose.resources.vectorResource

@Composable
fun GroupDetailScreen(viewModel: GroupDetailViewModel, onBack: () -> Unit, showMessage: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val inter = interFamily()
    val grotesk = spaceGroteskFamily()

    CollectEffects(viewModel.effects) {
        when (it) {
            GroupDetailEffect.OpenFailed -> showMessage("Couldn't open this link")
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onIntent(GroupDetailIntent.Resumed)
        onPauseOrDispose {}
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val onIntent: (GroupDetailIntent) -> Unit = { intent ->
        val doubleTap = intent is GroupDetailIntent.LinkTapped && lifecycle.currentState != Lifecycle.State.RESUMED
        if (!doubleTap) viewModel.onIntent(intent)
    }
    val header = state.header
    Column(
        Modifier.fillMaxSize().background(ScreenBg).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp),
    ) {
        Box(
            Modifier.offset(x = (-12).dp).size(44.dp).clip(CircleShape).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(vectorResource(Res.drawable.ic_back), contentDescription = "Back", tint = Color.Unspecified)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LetterTile(header.letter, 48, 12, 20, header.tint, Ink, grotesk)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    header.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = Ink,
                    ),
                )
                Text(header.summary, style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = Muted))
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
                items(state.rows, key = { it.url }) { LinkRowItem(it, inter, grotesk, onIntent) }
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
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.defaultMinSize(minHeight = 36.dp).clip(shape)
            .background(if (selected) Ink else Surface)
            .then(if (selected) Modifier else Modifier.border(1.dp, ControlBorder, shape))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(
                fontFamily = inter, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, fontSize = 13.sp,
                color = if (selected) Color.White else Ink,
            ),
        )
    }
}

@Composable
private fun ColumnScope.EmptyMessage(title: String, body: String, inter: FontFamily) {
    Column(
        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title, textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Ink),
        )
        Text(
            body, textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = inter, fontSize = 14.sp, lineHeight = 21.sp, color = Muted),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LinkRowItem(row: LinkRow, inter: FontFamily, grotesk: FontFamily, onIntent: (GroupDetailIntent) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Surface).border(1.dp, CardBorder, shape),
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            Modifier.weight(1f)
                .combinedClickable(
                    onClick = { onIntent(GroupDetailIntent.LinkTapped(row.url)) },
                    onLongClick = { onIntent(GroupDetailIntent.LinkOptionsRequested(row.url)) },
                )
                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LetterTile(row.letter, 56, 10, 18, LinkTileBg, TileText, grotesk)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (row.unread) {
                        Box(
                            Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(Accent)
                                .semantics { contentDescription = "Unread" },
                        )
                    }
                    Text(
                        row.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink),
                    )
                }
                Text(
                    row.meta, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = Muted),
                )
                row.note?.let { note ->
                    Text(
                        "\u201C$note\u201D", maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(ScreenBg)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = Ink),
                    )
                }
            }
        }
        Box(
            Modifier.size(44.dp).clickable { onIntent(GroupDetailIntent.LinkOptionsRequested(row.url)) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(vectorResource(Res.drawable.ic_more_vertical), contentDescription = "Link options", tint = Color.Unspecified)
        }
    }
}
