package com.cassie.oneday.ui.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.film.FilmSelectionHolder
import com.cassie.oneday.ui.design.EmptyShootTile
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun MineScreen(nav: NavController) {
    val app = OneDayApp.instance
    val clips by app.library.clips.collectAsState()
    val groups = remember(clips) { groupByDay(clips) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var isSelecting by remember { mutableStateOf(false) }
    val picked = remember { mutableStateListOf<String>() }
    var isPicking by remember { mutableStateOf(false) }
    var aiTitle by remember { mutableStateOf<String?>(null) }
    var playingDay by remember { mutableStateOf<List<LocalClip>?>(null) }

    fun startSelecting() {
        val today = groups.firstOrNull { it.day == LocalDate.now() }?.clips.orEmpty()
        picked.clear()
        picked += today.sortedBy { it.recordedAt }.map { it.id }
        aiTitle = null
        isSelecting = true
    }

    Column(Modifier.fillMaxSize().background(OneDay.colors.canvas)) {
        if (isSelecting) {
            MineSelectingHeader(
                pickedCount = picked.size, isPicking = isPicking,
                onCancel = { isSelecting = false; picked.clear() },
                onPickForMe = {
                    scope.launch {
                        isPicking = true
                        val result = pickForMe(clips)
                        picked.clear()
                        picked += result.clips.map { it.id }
                        aiTitle = result.title
                        isPicking = false
                    }
                },
                onGenerate = {
                    FilmSelectionHolder.clips = picked.mapNotNull { id -> clips.firstOrNull { it.id == id } }
                    FilmSelectionHolder.title = aiTitle
                    nav.navigate(Routes.FILM)
                },
            )
        } else {
            MineBrowsingHeader(
                account = app.account, hasClips = clips.isNotEmpty(), days = groups.map { it.day },
                onJumpToDay = { day ->
                    val index = groups.indexOfFirst { it.day == day }
                    if (index >= 0) scope.launch { listState.animateScrollToItem(index) }
                },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                onStartSelecting = { startSelecting() },
            )
        }

        LazyColumn(
            Modifier.fillMaxSize(), state = listState,
            contentPadding = PaddingValues(top = OneDaySpace.l, bottom = OneDaySpace.tabBarClearance + OneDaySpace.xl),
        ) {
            items(groups, key = { it.day.toString() }) { group ->
                Column(Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.xl).padding(bottom = OneDaySpace.xxl)) {
                    DayGroupHeader(
                        group = group, isSelecting = isSelecting, picked = picked,
                        onToggleDay = { newIds -> picked.clear(); picked += newIds },
                    )
                    if (group.clips.isEmpty()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OneDaySpace.xs)) {
                            EmptyShootTile(
                                onClick = { if (!isSelecting) nav.popBackStack() },
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.weight(1f))
                            Spacer(Modifier.weight(1f))
                        }
                    } else {
                        ClipGridRow(
                            clips = group.clips, isSelecting = isSelecting, picked = picked,
                            onTap = { clip ->
                                if (isSelecting) {
                                    if (!picked.remove(clip.id)) picked += clip.id
                                } else {
                                    playingDay = group.clips
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    playingDay?.let { dayClips -> DayPlayerOverlay(dayClips, onDismiss = { playingDay = null }) }
}
