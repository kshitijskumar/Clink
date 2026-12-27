package org.example.clink.core.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_incognito
import org.jetbrains.compose.resources.vectorResource

/** Marks a private group. */
@Composable
internal fun PrivateIcon(size: Dp, tint: Color) {
    Icon(vectorResource(Res.drawable.ic_incognito), contentDescription = "Private", tint = tint, modifier = Modifier.size(size))
}
