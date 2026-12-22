package com.cassie.oneday.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.cassie.oneday.ui.design.glassSurface
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType

// Ports Views/Settings/SettingsRows.swift's SettingsIcon / SettingsLinkRow / SettingsButtonRow.
@Composable
fun SettingsRowIcon(icon: ImageVector, accent: Color) {
    Box(
        Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(15.dp), tint = accent) }
}

// iOS rows: 13/11 padding, 11 spacing, 14.5 bold titles, 12.5 semibold values.
@Composable
private fun SettingsRowFrame(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        content = content,
    )
}

@Composable
private fun RowTitle(title: String, color: Color = OneDay.colors.ink, modifier: Modifier = Modifier) {
    Text(title, color = color, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, modifier = modifier)
}

@Composable
fun SettingsLinkRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    SettingsRowFrame(Modifier.clickable(onClick = onClick)) {
        SettingsRowIcon(icon, OneDay.colors.brandText)
        RowTitle(title, modifier = Modifier.weight(1f))
        Text(value, color = OneDay.colors.inkSoft, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Icon(Icons.Filled.ChevronRight, null, Modifier.size(14.dp), tint = OneDay.colors.inkFaint)
    }
}

@Composable
fun SettingsButtonRow(
    icon: ImageVector, title: String, onClick: () -> Unit,
    accent: Color = OneDay.colors.brandText, destructive: Boolean = false, enabled: Boolean = true,
) {
    SettingsRowFrame(Modifier.alpha(if (enabled) 1f else 0.5f).clickable(enabled = enabled, onClick = onClick)) {
        SettingsRowIcon(icon, accent)
        RowTitle(title, if (destructive) Color.Red else OneDay.colors.ink, Modifier.weight(1f))
    }
}

@Composable
fun SettingsStaticRow(icon: ImageVector, title: String, accent: Color) {
    SettingsRowFrame {
        SettingsRowIcon(icon, accent)
        RowTitle(title, modifier = Modifier.weight(1f))
    }
}

@Composable
fun SettingsRowDivider() {
    HorizontalDivider(Modifier.padding(start = 48.dp), color = OneDay.colors.hairline)
}

// iOS group(): an uppercase SectionLabel over a glass card of radius 18.
@Composable
fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title.uppercase(), color = OneDay.colors.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp, modifier = Modifier.padding(start = 4.dp),
        )
        Column(Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))) { content() }
    }
}

// Ports SettingsOptionPage.swift as a popup list instead of a pushed page: Routes.kt (shared) has no
// settings sub-route, and a modal list keeps the same one-tap-to-pick behaviour without adding one.
@Composable
fun <T> SettingsOptionRow(icon: ImageVector, title: String, value: String, options: List<T>, labelFor: (T) -> String, onSelect: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    SettingsLinkRow(icon, title, value) { expanded = true }
    if (expanded) {
        Dialog(onDismissRequest = { expanded = false }) {
            Column(
                Modifier.width(280.dp).clip(RoundedCornerShape(OneDayRadius.card)).background(OneDay.colors.surface)
                    .padding(vertical = OneDaySpace.s),
            ) {
                Text(
                    title, style = OneDayType.headline, color = OneDay.colors.ink,
                    modifier = Modifier.padding(horizontal = OneDaySpace.l, vertical = OneDaySpace.s),
                )
                options.forEach { option ->
                    val label = labelFor(option)
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(option); expanded = false }
                            .padding(horizontal = OneDaySpace.l, vertical = OneDaySpace.m),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OneDaySpace.m),
                    ) {
                        Text(label, style = OneDayType.body, color = OneDay.colors.ink, modifier = Modifier.weight(1f))
                        if (label == value) Icon(Icons.Filled.Check, null, tint = OneDay.colors.brandText)
                    }
                }
            }
        }
    }
}
