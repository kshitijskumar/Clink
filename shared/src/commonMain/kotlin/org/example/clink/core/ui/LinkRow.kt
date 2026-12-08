package org.example.clink.core.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_more_vertical
import org.example.clink.data.links.SavedLink
import org.jetbrains.compose.resources.vectorResource
import kotlin.time.Instant

data class LinkRow(
    val url: String,
    val title: String,
    val meta: String,
    val letter: Char,
    val note: String?,
    val unread: Boolean,
)

internal fun linkRow(l: SavedLink, now: Instant): LinkRow {
    val meta = listOfNotNull(l.domain, l.senderApp?.let { "from $it" }, relativeTime(l.savedAt, now))
        .joinToString(" · ")
    return LinkRow(l.url, l.title, meta, letterOf(l.domain), l.note, unread = !l.isRead)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LinkCard(
    row: LinkRow,
    inter: FontFamily,
    grotesk: FontFamily,
    onTap: () -> Unit,
    onOptions: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(colors.surface).border(1.dp, colors.cardBorder, shape)) {
        Row(
            Modifier.fillMaxWidth().combinedClickable(onClick = onTap, onLongClick = onOptions),
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                Modifier.weight(1f)
                    .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LetterTile(row.letter, 56, 10, 18, colors.linkTileBg, colors.tileText, grotesk)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (row.unread) {
                            Box(
                                Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(colors.accent)
                                    .semantics { contentDescription = "Unread" },
                            )
                        }
                        Text(
                            row.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.ink),
                        )
                    }
                    Text(
                        row.meta, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.muted),
                    )
                    row.note?.let { note ->
                        Text(
                            "“$note”", maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(colors.screenBg)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.ink),
                        )
                    }
                }
            }
            Box(Modifier.size(44.dp).clickable(onClick = onOptions), contentAlignment = Alignment.Center) {
                Icon(vectorResource(Res.drawable.ic_more_vertical), contentDescription = "Link options", tint = colors.muted)
            }
        }
        if (footer != null) {
            Box(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) { footer() }
        }
    }
}
