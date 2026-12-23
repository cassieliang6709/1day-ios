package com.cassie.oneday.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.ui.theme.OneDay

@Composable
fun CodeSlot(character: String?, active: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.size(44.dp, 54.dp)
            .oneDaySoftShadow(shape, 0.25f)
            .clip(shape).background(OneDay.colors.surface.copy(alpha = 0.94f))
            .border(
                if (active) 2.dp else 1.dp,
                if (active) OneDay.colors.brand else OneDay.colors.inkSoft.copy(alpha = 0.35f), shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            character ?: "", color = OneDay.colors.ink,
            style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 22.sp, fontWeight = FontWeight.Black),
        )
    }
}
