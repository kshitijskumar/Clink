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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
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
import clink.shared.generated.resources.ic_lock_open
import clink.shared.generated.resources.ic_plus
import clink.shared.generated.resources.ic_search
import org.jetbrains.compose.resources.vectorResource
import org.example.clink.core.mvi.CollectEffects
import org.example.clink.core.ui.ClinkTheme
import org.example.clink.core.ui.LetterTile
import org.example.clink.core.ui.PrivateIcon
import org.example.clink.core.ui.SetUpLockSheet

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenGroup: (String) -> Unit,
    onOpenInbox: () -> Unit,
    onNewGroup: () -> Unit,
    showMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = ClinkTheme.colors
    val fonts = ClinkTheme.fonts
    val inter = fonts.inter
    val grotesk = fonts.grotesk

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

    Box(Modifier.fillMaxSize().background(colors.screenBg)) {
        when (state.library) {
            HomeLibrary.Loading -> Unit
            HomeLibrary.Empty, HomeLibrary.Links ->
                UnlockPull(enabled = state.canUnlock, onUnlock = { viewModel.onIntent(HomeIntent.UnlockRequested) }) {
                    if (state.library == HomeLibrary.Empty) {
                        WelcomeContent(inter, grotesk, viewModel::onIntent)
                    } else {
                        LinksContent(state, inter, grotesk, onOpenGroup, viewModel::onIntent)
                    }
                }
        }
        SnackbarHost(
            snackbarHost,
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) { UndoSnackbar(it, inter) }
    }

    if (state.setUpLock) SetUpLockSheet { openSettings -> viewModel.onIntent(HomeIntent.SetUpLockClosed(openSettings)) }
}

@Composable
private fun UndoSnackbar(data: SnackbarData, inter: FontFamily) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.raised).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            data.visuals.message,
            modifier = Modifier.weight(1f).padding(vertical = 14.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = inter, fontSize = 14.sp, color = colors.onRaised),
        )
        data.visuals.actionLabel?.let { label ->
            Box(Modifier.height(48.dp).clickable { data.performAction() }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text(
                    label,
                    style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.snackbarAction),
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
    val colors = ClinkTheme.colors
    val listState = rememberLazyListState()
    // A list at the top stays there, or private results sorted above the first one would be added out of sight.
    remember(state.unlocked) {
        Snapshot.withoutReadObservation {
            if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
                listState.requestScrollToItem(0)
            }
        }
    }
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp),
    ) {
        // Scrollable so that a pull can start here too, but only while the list is at the top.
        Column(
            Modifier.verticalScroll(rememberScrollState(), enabled = !listState.canScrollBackward).padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.semantics(mergeDescendants = true) {
                        if (state.canUnlock) {
                            customActions = listOf(
                                CustomAccessibilityAction("Unlock private groups") {
                                    onIntent(HomeIntent.UnlockRequested)
                                    true
                                },
                            )
                        }
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Clink",
                        style = TextStyle(
                            fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 30.sp,
                            letterSpacing = (-0.5).sp, color = colors.ink,
                        ),
                    )
                    if (state.unlocked) {
                        Box(
                            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(colors.raised),
                            contentAlignment = Alignment.Center,
                        ) {
                            PrivateIcon(22.dp, colors.onRaised)
                        }
                    }
                }
                PlusButton(onClick = { onIntent(HomeIntent.NewGroupTapped) })
            }
            SearchField(
                query = state.query,
                placeholder = state.placeholder,
                inter = inter,
                onChange = { onIntent(HomeIntent.QueryChanged(it)) },
                onClear = { onIntent(HomeIntent.QueryCleared) },
            )
            if (state.unlocked) UnlockedBar(inter, onLock = { onIntent(HomeIntent.LockNowTapped) })
        }
        val results = state.results
        LazyColumn(
            Modifier.weight(1f),
            state = listState,
            contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (results == null) 16.dp else 12.dp),
        ) {
            if (results == null) {
                state.inboxCount?.let { count -> item { InboxCard(count, inter, onClick = { onIntent(HomeIntent.InboxTapped) }) } }
                if (state.privateGroups.isNotEmpty()) {
                    item {
                        val count = state.privateGroups.size
                        SectionHeading("Private", grotesk, if (count == 1) "1 group" else "$count groups", inter)
                    }
                    item { GroupGrid(state.privateGroups, isPrivate = true, inter, grotesk, onOpenGroup) }
                }
                if (state.groups.isNotEmpty()) {
                    item { SectionHeading("Groups", grotesk) }
                    item { GroupGrid(state.groups, isPrivate = false, inter, grotesk, onOpenGroup) }
                }
            } else if (results.isEmpty()) {
                item {
                    Text(
                        "No links match \"${state.query.trim()}\"",
                        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFamily = inter, fontSize = 15.sp, color = colors.muted),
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
private fun SectionHeading(title: String, grotesk: FontFamily, detail: String? = null, inter: FontFamily? = null) {
    val colors = ClinkTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = colors.ink))
        detail?.let { Text(it, style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = colors.muted)) }
    }
}

@Composable
private fun GroupGrid(
    cards: List<GroupCard>,
    isPrivate: Boolean,
    inter: FontFamily,
    grotesk: FontFamily,
    onOpenGroup: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        cards.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { GroupCardItem(it, isPrivate, inter, grotesk, Modifier.weight(1f), onClick = { onOpenGroup(it.id) }) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun UnlockedBar(inter: FontFamily, onLock: () -> Unit) {
    val colors = ClinkTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.raised).padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(vectorResource(Res.drawable.ic_lock_open), contentDescription = null, tint = colors.onRaised, modifier = Modifier.size(16.dp))
        Text(
            "Unlocked · locks when you leave Clink",
            modifier = Modifier.weight(1f).padding(vertical = 10.dp),
            style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = colors.onRaised),
        )
        Box(
            Modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onLock).padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Lock now",
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.snackbarAction),
            )
        }
    }
}

@Composable
private fun WelcomeContent(inter: FontFamily, grotesk: FontFamily, onIntent: (HomeIntent) -> Unit) {
    val colors = ClinkTheme.colors
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(colors.accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(vectorResource(Res.drawable.ic_bookmark), contentDescription = null, tint = colors.onFilled, modifier = Modifier.size(28.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "One place for every link you save",
                style = TextStyle(
                    fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = 32.sp,
                    lineHeight = 35.2.sp, letterSpacing = (-0.6).sp, color = colors.ink,
                ),
            )
            Text(
                "Stop saving links inside each app and forgetting them. Send them all here, sorted into groups.",
                style = TextStyle(fontFamily = inter, fontSize = 15.sp, lineHeight = 22.5.sp, color = colors.muted),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StepCard(1, "Tap Share in any app", "Social, browser, chat, video", inter)
            StepCard(2, "Choose Clink", "Pin it to the front of the share sheet", inter)
            StepCard(3, "Pick a group, or skip", "Unsorted links wait in the Inbox", inter)
        }
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(colors.accent)
                .clickable { onIntent(HomeIntent.NewGroupTapped) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Create your first group",
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.onFilled),
            )
        }
    }
}

@Composable
private fun StepCard(number: Int, title: String, hint: String, inter: FontFamily) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.surface).border(1.dp, colors.cardBorder, shape).padding(14.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(colors.ink), contentAlignment = Alignment.Center) {
            Text(
                number.toString(),
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onInk),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.ink),
            )
            Text(hint, style = TextStyle(fontFamily = inter, fontSize = 13.sp, color = colors.muted))
        }
    }
}

@Composable
private fun PlusButton(onClick: () -> Unit) {
    val colors = ClinkTheme.colors
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(colors.surface).border(1.dp, colors.controlBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(vectorResource(Res.drawable.ic_plus), contentDescription = "New group", tint = colors.ink, modifier = Modifier.size(20.dp))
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
    val colors = ClinkTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().height(44.dp).clip(shape).background(colors.surface).border(1.dp, colors.cardBorder, shape)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(vectorResource(Res.drawable.ic_search), contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
        BasicTextField(
            value = query,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(fontFamily = inter, fontSize = 15.sp, color = colors.ink),
            cursorBrush = SolidColor(colors.ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = inter, fontSize = 15.sp, color = colors.muted),
                        )
                    }
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) {
            Box(Modifier.size(44.dp).clickable(onClick = onClear), contentAlignment = Alignment.Center) {
                Icon(vectorResource(Res.drawable.ic_close), contentDescription = "Clear search", tint = colors.muted)
            }
        }
    }
}

@Composable
private fun InboxCard(count: Int, inter: FontFamily, onClick: () -> Unit) {
    val colors = ClinkTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.inboxCard).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(colors.inboxTile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(vectorResource(Res.drawable.ic_inbox), contentDescription = null, tint = colors.onFilled, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Inbox · $count unsorted",
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.onFilled),
            )
            Text(
                "Saved without a group — sort in one tap",
                style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.inboxSubtitle),
            )
        }
        Icon(vectorResource(Res.drawable.ic_chevron_right), contentDescription = null, tint = colors.onFilled, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupCardItem(
    card: GroupCard,
    isPrivate: Boolean,
    inter: FontFamily,
    grotesk: FontFamily,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = ClinkTheme.colors
    val swatch = colors.groupSwatch(card.colour)
    val background = if (isPrivate) colors.raised else colors.surface
    val border = if (isPrivate) colors.privateBorder else colors.cardBorder
    val title = if (isPrivate) colors.onRaised else colors.ink
    val detail = if (isPrivate) colors.privateMuted else colors.muted
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.heightIn(min = 124.dp).clip(shape).background(background).border(1.dp, border, shape)
            .clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            LetterTile(
                card.letter, 36, 10, 15,
                if (isPrivate) colors.privateTile else swatch.background,
                if (isPrivate) colors.onRaised else swatch.letter,
                grotesk,
            )
            Text(
                card.count.toString(),
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = detail),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                card.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = title),
            )
            Text(
                card.addedText, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = detail),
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
                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                        .background(if (isPrivate) colors.privateTile else colors.chipBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    style = TextStyle(fontFamily = inter, fontSize = 11.sp, color = if (isPrivate) colors.privateMuted else colors.tileText),
                )
            }
        }
    }
}

@Composable
private fun ResultRowItem(row: ResultRow, inter: FontFamily, grotesk: FontFamily, onClick: () -> Unit) {
    val colors = ClinkTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.surface).border(1.dp, colors.cardBorder, shape)
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LetterTile(row.letter, 40, 10, 15, colors.tileBg, colors.muted, grotesk)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                row.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.ink),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${row.domain} · ${row.groupLabel}", maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                    style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.muted),
                )
                if (row.isPrivate) PrivateIcon(14.dp, colors.muted)
            }
        }
    }
}
