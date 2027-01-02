package org.example.clink.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_incognito
import kotlinx.coroutines.launch
import org.example.clink.core.ui.ClinkTheme
import org.jetbrains.compose.resources.vectorResource

/** How far the content moves before letting go unlocks: the card and its margins. */
private val Threshold = 96.dp

/** Pulling [content] down past the card and letting go calls [onUnlock]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UnlockPull(enabled: Boolean, onUnlock: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberPullToRefreshState()
    val pulling by remember(state) { derivedStateOf { state.distanceFraction > 0f } }
    val ready by remember(state) { derivedStateOf { state.distanceFraction >= 1f } }
    val cue = remember { PullCue() }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pop = remember { Animatable(1f) }

    fun signalIfReached(fraction: Float) {
        if (!cue.onPull(fraction)) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            pop.animateTo(1.08f, tween(90))
            pop.animateTo(1f, tween(140))
        }
    }

    LaunchedEffect(state, haptics) {
        snapshotFlow { state.distanceFraction }.collect { signalIfReached(it) }
    }

    Box(
        Modifier.fillMaxSize().pullToRefresh(
            isRefreshing = false, state = state, enabled = enabled, threshold = Threshold,
            onRefresh = {
                // A pull let go in the frame it crossed may not have been seen yet.
                signalIfReached(1f)
                onUnlock()
            },
        ),
    ) {
        Box(Modifier.graphicsLayer { translationY = state.distanceFraction * Threshold.toPx() }) { content() }
        if (pulling) {
            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).clipToBounds().padding(horizontal = 20.dp)) {
                PullCard(
                    ready = ready,
                    progress = { cue.progress(state.distanceFraction) },
                    pop = { pop.value },
                    modifier = Modifier.graphicsLayer {
                        translationY = (state.distanceFraction.coerceAtMost(1f) - 1f) * Threshold.toPx()
                    }.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun PullCard(ready: Boolean, progress: () -> Float, pop: () -> Float, modifier: Modifier) {
    val colors = ClinkTheme.colors
    val inter = ClinkTheme.fonts.inter
    val track = colors.onRaised.copy(alpha = 0.15f)
    val accent = colors.snackbarAction
    Row(
        modifier.fillMaxWidth().heightIn(min = 76.dp).clip(RoundedCornerShape(16.dp)).background(colors.raised)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(colors.onRaised.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(vectorResource(Res.drawable.ic_incognito), contentDescription = null, tint = colors.onRaised, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (ready) "Release to unlock" else "Pull down to unlock",
                style = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.onRaised),
            )
            if (ready) {
                Text("Scroll back up to cancel", style = TextStyle(fontFamily = inter, fontSize = 12.sp, color = colors.onRaised.copy(alpha = 0.75f)))
            }
        }
        Box(
            Modifier.size(36.dp).graphicsLayer { scaleX = pop(); scaleY = pop() }.drawBehind {
                val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                val topLeft = Offset(stroke.width / 2, stroke.width / 2)
                val arc = Size(size.width - stroke.width, size.height - stroke.width)
                drawArc(track, 0f, 360f, useCenter = false, topLeft, arc, style = stroke)
                drawArc(accent, -90f, 360f * progress(), useCenter = false, topLeft, arc, style = stroke)
            },
        )
    }
}
