package org.example.clink.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun LetterTile(
    letter: Char, size: Int, corner: Int, textSize: Int, background: Color, textColor: Color, grotesk: FontFamily,
) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(corner.dp)).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letter.toString(),
            style = TextStyle(fontFamily = grotesk, fontWeight = FontWeight.Bold, fontSize = textSize.sp, color = textColor),
        )
    }
}
