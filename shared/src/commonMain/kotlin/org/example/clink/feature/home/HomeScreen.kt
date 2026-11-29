package org.example.clink.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_close
import org.jetbrains.compose.resources.vectorResource
import org.example.clink.core.ui.CardBorder
import org.example.clink.core.ui.ControlBorder
import org.example.clink.core.ui.Ink
import org.example.clink.core.ui.Muted
import org.example.clink.core.ui.ScreenBg
import org.example.clink.core.ui.Surface
import org.example.clink.core.ui.TileBg
import org.example.clink.core.ui.interFamily
import org.example.clink.core.ui.spaceGroteskFamily

private val InboxTile = Color(0xFF2A2D35)
private val InboxSubtitle = Color(0xFFC9CCD4)
private val ChipBg = Color(0xFFF1EFEA)
private val ChipText = Color(0xFF4A4F5C)

@Composable
fun HomeScreen(viewModel: HomeViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val inter = interFamily()
    val grotesk = spaceGroteskFamily()

    LifecycleResumeEffect(Unit) {
        viewModel.onIntent(HomeIntent.Resumed)
        onPauseOrDispose {}
    }

    Box(Modifier.fillMaxSize().background(ScreenBg)) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp),
        ) {
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Clink",
                        style = TextStyle(
                            fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 30.sp,
                            letterSpacing = (-0.5).sp, color = Ink,
                        ),
                    )
                    PlusButton()
                }
                SearchField(
                    query = state.query,
                    placeholder = state.placeholder,
                    inter = inter,
                    onChange = { viewModel.onIntent(HomeIntent.QueryChanged(it)) },
                    onClear = { viewModel.onIntent(HomeIntent.QueryCleared) },
                )
            }
            val results = state.results
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(if (results == null) 16.dp else 12.dp),
            ) {
                if (results == null) {
                    state.inboxCount?.let { count -> item { InboxCard(count, inter) } }
                    item {
                        Text(
                            "Groups",
                            modifier = Modifier.padding(top = 4.dp),
                            style = TextStyle(
                                fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink,
                            ),
                        )
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            state.groups.chunked(2).forEach { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { GroupCardItem(it, inter, grotesk, Modifier.weight(1f)) }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else if (results.isEmpty()) {
                    item {
                        Text(
                            "No links match \"${state.query.trim()}\"",
                            modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                            textAlign = TextAlign.Center,
                            style = TextStyle(fontFamily = inter, fontSize = 15.sp, color = Muted),
                        )
                    }
                } else {
                    items(results, key = { it.url }) { ResultRowItem(it, inter, grotesk) }
                }
            }
        }
    }
}

@Composable
private fun PlusButton() {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Surface).border(1.dp, ControlBorder, CircleShape)
            .clickable {},
        contentAlignment = Alignment.Center,
    ) {
        Icon(PlusIcon, contentDescription = "New group", tint = Ink, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SearchField(
    query: String,
    placeholder: String,
    inter: FontFamily,
    onChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().height(44.dp).clip(shape).background(Surface).border(1.dp, CardBorder, shape)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(SearchIcon, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
        BasicTextField(
            value = query,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(fontFamily = inter, fontSize = 15.sp, color = Ink),
            cursorBrush = SolidColor(Ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = inter, fontSize = 15.sp, color = Muted),
                        )
                    }
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) {
            Box(Modifier.size(44.dp).clickable(onClick = onClear), contentAlignment = Alignment.Center) {
                Icon(vectorResource(Res.drawable.ic_close), contentDescription = "Clear search", tint = Color.Unspecified)
            }
        }
    }
}

@Composable
private fun InboxCard(count: Int, inter: FontFamily) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ink).clickable {}
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(InboxTile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(InboxIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Inbox · $count unsorted",
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White),
            )
            Text(
                "Saved without a group — sort in one tap",
                style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = InboxSubtitle),
            )
        }
        Icon(ChevronIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupCardItem(card: GroupCard, inter: FontFamily, grotesk: FontFamily, modifier: Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.heightIn(min = 124.dp).clip(shape).background(Surface).border(1.dp, CardBorder, shape)
            .clickable {}.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            LetterTile(card.letter, 36, card.tint, Ink, grotesk)
            Text(
                card.count.toString(),
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Muted),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                card.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink),
            )
            Text(
                card.addedText, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = Muted),
            )
        }
        FlowRow(
            Modifier.fillMaxWidth().heightIn(min = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            maxLines = 1,
        ) {
            card.sources.forEach { source ->
                Text(
                    source, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(ChipBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    style = TextStyle(fontFamily = inter, fontSize = 11.sp, color = ChipText),
                )
            }
        }
    }
}

@Composable
private fun ResultRowItem(row: ResultRow, inter: FontFamily, grotesk: FontFamily) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Surface).border(1.dp, CardBorder, shape)
            .clickable {}.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LetterTile(row.letter, 40, TileBg, Muted, grotesk)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                row.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink),
            )
            Text(
                "${row.domain} · ${row.groupLabel}", maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = Muted),
            )
        }
    }
}

@Composable
private fun LetterTile(letter: Char, size: Int, background: Color, textColor: Color, grotesk: FontFamily) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(10.dp)).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letter.toString(),
            style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = textColor),
        )
    }
}

private fun icon(block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).path(
        stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = block,
    ).build()

private val PlusIcon: ImageVector by lazy {
    icon {
        moveTo(12f, 5f); verticalLineToRelative(14f)
        moveTo(5f, 12f); horizontalLineToRelative(14f)
    }
}

private val SearchIcon: ImageVector by lazy {
    icon {
        moveTo(18f, 11f)
        arcToRelative(7f, 7f, 0f, true, true, -14f, 0f)
        arcToRelative(7f, 7f, 0f, true, true, 14f, 0f)
        moveTo(20f, 20f); lineToRelative(-3.5f, -3.5f)
    }
}

private val InboxIcon: ImageVector by lazy {
    icon {
        moveTo(22f, 12f); horizontalLineToRelative(-6f); lineToRelative(-2f, 3f)
        horizontalLineToRelative(-4f); lineToRelative(-2f, -3f); horizontalLineTo(2f)
        moveTo(5.5f, 5f); horizontalLineToRelative(13f); lineTo(22f, 12f); verticalLineToRelative(6f)
        arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
        horizontalLineTo(4f)
        arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
        verticalLineToRelative(-6f)
        close()
    }
}

private val ChevronIcon: ImageVector by lazy {
    icon {
        moveTo(9f, 6f); lineToRelative(6f, 6f); lineToRelative(-6f, 6f)
    }
}
