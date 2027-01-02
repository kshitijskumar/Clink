package org.example.clink.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import clink.shared.generated.resources.Res
import clink.shared.generated.resources.ic_incognito
import org.jetbrains.compose.resources.vectorResource

internal const val PRIVATE_ON_SUBTITLE = "Hidden from Home · opens with your fingerprint, face or screen lock"

/** The "Private" switch of a group. */
@Composable
internal fun PrivateSwitchRow(checked: Boolean, subtitle: String, onChange: (Boolean) -> Unit) {
    val colors = ClinkTheme.colors
    val inter = ClinkTheme.fonts.inter
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.surface).border(1.dp, colors.cardBorder, shape)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(vectorResource(Res.drawable.ic_incognito), contentDescription = null, tint = colors.ink, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Private", style = TextStyle(fontFamily = inter, fontSize = 15.sp, color = colors.ink))
            Text(subtitle, style = TextStyle(fontFamily = inter, fontSize = 12.sp, lineHeight = 16.sp, color = colors.muted))
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onFilled,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.onFilled,
                uncheckedTrackColor = colors.controlBorder,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}
