package org.example.clink.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_incognito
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
    Box(
        Modifier.fillMaxSize().pullToRefresh(
            isRefreshing = false, state = state, enabled = enabled, threshold = Threshold, onRefresh = onUnlock,
        ),
    ) {
        Box(Modifier.graphicsLayer { translationY = state.distanceFraction * Threshold.toPx() }) { content() }
        if (pulling) {
            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).clipToBounds().padding(horizontal = 20.dp)) {
                PullCard(
                    ready,
                    Modifier.graphicsLayer {
                        translationY = (state.distanceFraction.coerceAtMost(1f) - 1f) * Threshold.toPx()
                    }.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun PullCard(ready: Boolean, modifier: Modifier) {
    val colors = ClinkTheme.colors
    val inter = ClinkTheme.fonts.inter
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
        Box(Modifier.size(36.dp).border(3.dp, colors.snackbarAction, CircleShape))
    }
}
