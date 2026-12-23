package com.cassie.oneday.ui.social

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.chatAbout
import com.cassie.oneday.i18n.chatPlaceholder
import com.cassie.oneday.i18n.chatRemoveContext
import com.cassie.oneday.i18n.chatSend
import com.cassie.oneday.ui.design.oneDayGlow
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType

// iOS RoomChatConversation.composer: optional "About: moment" chip, a growing field with a
// brand-tinted rim and glow, the round send button, and a counter once the draft nears the cap.
@Composable
fun ChatComposer(
    draft: String,
    canSend: Boolean,
    aboutLabel: String?,
    onClearAbout: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().background(OneDay.colors.surface.copy(alpha = 0.94f))
            .navigationBarsPadding().imePadding().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        aboutLabel?.let { AboutChip(it, onClearAbout) }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val fieldShape = RoundedCornerShape(20.dp)
            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                maxLines = 5,
                textStyle = OneDayType.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = OneDay.colors.ink),
                cursorBrush = SolidColor(OneDay.colors.brand),
                modifier = Modifier.weight(1f).oneDayGlow(fieldShape, strength = 0.45f).clip(fieldShape)
                    .background(OneDay.colors.surface)
                    .border(1.5.dp, OneDay.colors.brand.copy(alpha = 0.3f), fieldShape),
                decorationBox = { inner ->
                    Box(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                        if (draft.isEmpty()) {
                            Text(
                                Strings.chatPlaceholder, color = OneDay.colors.inkFaint,
                                style = OneDayType.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                            )
                        }
                        inner()
                    }
                },
            )
            val tint by animateColorAsState(if (canSend) OneDay.colors.onBrand else OneDay.colors.inkFaint, label = "send")
            val label = Strings.chatSend
            Box(
                Modifier.size(44.dp)
                    .then(if (canSend) Modifier.oneDayGlow(CircleShape, strength = 0.8f) else Modifier)
                    .clip(CircleShape)
                    .background(if (canSend) OneDay.colors.brandHorizontal else SolidColor(OneDay.colors.surfaceSoft))
                    .clickable(enabled = canSend, onClick = onSend)
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.ArrowUpward, null, Modifier.size(20.dp), tint = tint)
            }
        }
        if (draft.length > 1_800) {
            Text(
                "${draft.length} / $MAX_CHAT_LENGTH",
                style = OneDayType.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                color = if (draft.length > MAX_CHAT_LENGTH) Color.Red else OneDay.colors.inkFaint,
                textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AboutChip(label: String, onClear: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(OneDayLavender.copy(alpha = 0.16f)).height(30.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.padding(vertical = 5.dp).width(2.5.dp).fillMaxHeight().clip(CircleShape).background(OneDayLavender))
        Spacer(Modifier.width(8.dp))
        Text(
            Strings.chatAbout(label), color = OneDay.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = OneDayType.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.weight(1f),
        )
        val clearLabel = Strings.chatRemoveContext
        Box(
            Modifier.size(30.dp).clickable(onClick = onClear).semantics { contentDescription = clearLabel },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Close, null, Modifier.size(11.dp), tint = OneDay.colors.inkSoft)
        }
    }
}
