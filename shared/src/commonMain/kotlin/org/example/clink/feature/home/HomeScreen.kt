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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.semantics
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
import clink.shared.generated.resources.ic_bookmark
import clink.shared.generated.resources.ic_chevron_right
import clink.shared.generated.resources.ic_close
import clink.shared.generated.resources.ic_inbox
import clink.shared.generated.resources.ic_plus
import clink.shared.generated.resources.ic_search
import org.jetbrains.compose.resources.vectorResource
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.Accent
import org.example.clink.core.ui.CardBorder
import org.example.clink.core.ui.ControlBorder
import org.example.clink.core.ui.Ink
import org.example.clink.core.ui.LetterTile
import org.example.clink.core.ui.Muted
import org.example.clink.core.ui.ScreenBg
import org.example.clink.core.ui.Surface
import org.example.clink.core.ui.TileBg
import org.example.clink.core.ui.TileText
import org.example.clink.core.ui.interFamily
import org.example.clink.core.ui.spaceGroteskFamily

private val InboxTile = Color(0xFF2A2D35)
private val InboxSubtitle = Color(0xFFC9CCD4)
private val ChipBg = Color(0xFFF1EFEA)
private val SnackbarAction = Color(0xFFAFC0FF)

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenGroup: (String) -> Unit,
    onOpenInbox: () -> Unit,
    onNewGroup: () -> Unit,
    showMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val inter = interFamily()
    val grotesk = spaceGroteskFamily()

    CollectEffects(viewModel.effects) {
        when (it) {
            is HomeEffect.ShowMessage -> showMessage(it.text)
            HomeEffect.OpenInbox -> onOpenInbox()
            HomeEffect.OpenNewGroup -> onNewGroup()
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onIntent(HomeIntent.Resumed)
        onPauseOrDispose { viewModel.onIntent(HomeIntent.Paused) }
    }

    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(state.undoMessage) {
        val message = state.undoMessage ?: return@LaunchedEffect
        when (snackbarHost.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> viewModel.onIntent(HomeIntent.UndoTapped)
            SnackbarResult.Dismissed -> viewModel.onIntent(HomeIntent.UndoDismissed)
        }
    }

    Box(Modifier.fillMaxSize().background(ScreenBg)) {
        when (state.library) {
            HomeLibrary.Loading -> Unit
            HomeLibrary.Empty -> WelcomeContent(inter, grotesk, viewModel::onIntent)
            HomeLibrary.Links -> LinksContent(state, inter, grotesk, onOpenGroup, viewModel::onIntent)
        }
        SnackbarHost(
            snackbarHost,
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) { UndoSnackbar(it, inter) }
    }
}

@Composable
private fun UndoSnackbar(data: SnackbarData, inter: FontFamily) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Ink).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            data.visuals.message,
            modifier = Modifier.weight(1f).padding(vertical = 14.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = inter, fontSize = 14.sp, color = Color.White),
        )
        data.visuals.actionLabel?.let { label ->
            Box(Modifier.height(48.dp).clickable { data.performAction() }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text(
                    label,
                    style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = SnackbarAction),
                )
            }
        }
    }
}

@Composable
private fun LinksContent(
    state: HomeState,
    inter: FontFamily,
    grotesk: FontFamily,
    onOpenGroup: (String) -> Unit,
    onIntent: (HomeIntent) -> Unit,
) {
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
                PlusButton(onClick = { onIntent(HomeIntent.NewGroupTapped) })
            }
            SearchField(
                query = state.query,
                placeholder = state.placeholder,
                inter = inter,
                onChange = { onIntent(HomeIntent.QueryChanged(it)) },
                onClear = { onIntent(HomeIntent.QueryCleared) },
            )
        }
        val results = state.results
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (results == null) 16.dp else 12.dp),
        ) {
            if (results == null) {
                state.inboxCount?.let { count -> item { InboxCard(count, inter, onClick = { onIntent(HomeIntent.InboxTapped) }) } }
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
                                pair.forEach { GroupCardItem(it, inter, grotesk, Modifier.weight(1f), onClick = { onOpenGroup(it.id) }) }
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
                items(results, key = { it.url }) {
                    ResultRowItem(it, inter, grotesk, onClick = { onIntent(HomeIntent.ResultTapped(it.url)) })
                }
            }
        }
    }
}

@Composable
private fun WelcomeContent(inter: FontFamily, grotesk: FontFamily, onIntent: (HomeIntent) -> Unit) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(vectorResource(Res.drawable.ic_bookmark), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(28.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "One place for every link you save",
                style = TextStyle(
                    fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 32.sp,
                    lineHeight = 35.2.sp, letterSpacing = (-0.6).sp, color = Ink,
                ),
            )
            Text(
                "Stop saving links inside each app and forgetting them. Send them all here, sorted into groups.",
                style = TextStyle(fontFamily = inter, fontSize = 15.sp, lineHeight = 22.5.sp, color = Muted),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StepCard(1, "Tap Share in any app", "Social, browser, chat, video", inter)
            StepCard(2, "Choose Clink", "Pin it to the front of the share sheet", inter)
            StepCard(3, "Pick a group, or skip", "Unsorted links wait in the Inbox", inter)
        }
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(Accent)
                .clickable { onIntent(HomeIntent.NewGroupTapped) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Create your first group",
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White),
            )
        }
    }
}

@Composable
private fun StepCard(number: Int, title: String, hint: String, inter: FontFamily) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Surface).border(1.dp, CardBorder, shape).padding(14.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) {
            Text(
                number.toString(),
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink),
            )
            Text(hint, style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = Muted))
        }
    }
}

@Composable
private fun PlusButton(onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Surface).border(1.dp, ControlBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(vectorResource(Res.drawable.ic_plus), contentDescription = "New group", tint = Color.Unspecified, modifier = Modifier.size(20.dp))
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
        Icon(vectorResource(Res.drawable.ic_search), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(18.dp))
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
private fun InboxCard(count: Int, inter: FontFamily, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ink).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(InboxTile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(vectorResource(Res.drawable.ic_inbox), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(20.dp))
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
        Icon(vectorResource(Res.drawable.ic_chevron_right), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupCardItem(card: GroupCard, inter: FontFamily, grotesk: FontFamily, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.heightIn(min = 124.dp).clip(shape).background(Surface).border(1.dp, CardBorder, shape)
            .clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            LetterTile(card.letter, 36, 10, 15, card.tint, Ink, grotesk)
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
                    style = TextStyle(fontFamily = inter, fontSize = 11.sp, color = TileText),
                )
            }
        }
    }
}

@Composable
private fun ResultRowItem(row: ResultRow, inter: FontFamily, grotesk: FontFamily, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Surface).border(1.dp, CardBorder, shape)
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LetterTile(row.letter, 40, 10, 15, TileBg, Muted, grotesk)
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
