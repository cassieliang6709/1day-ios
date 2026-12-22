package com.cassie.oneday.ui.room

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.model.CommentBody
import com.cassie.oneday.model.ReactionBody

val REACTION_PALETTE = listOf("\u2764\uFE0F", "\uD83D\uDE02", "\uD83E\uDD79", "\uD83D\uDC4D", "\uD83D\uDD25")

private val FrameSpacing = 12.dp
private val MinimumFrameHeight = 150.dp

// iOS RoomFrames.grid: one column for landscape rooms or a lone frame, otherwise two.
fun roomFrameGrid(count: Int, landscape: Boolean): Pair<Int, Int> =
    if (landscape || count <= 1) 1 to maxOf(count, 1) else 2 to (count + 1) / 2

// iOS RoomFrames.cellSize: frames grow to fill the space below the people row and only scroll
// once they'd shrink under 150 pt.
fun roomFrameCell(width: Dp, height: Dp, count: Int, aspect: Float, landscape: Boolean): Pair<Dp, Dp> {
    val (columns, rows) = roomFrameGrid(count, landscape)
    val byWidth = (width - FrameSpacing * (columns - 1)) / columns
    val byHeight = (height - FrameSpacing * (rows - 1)) / rows
    val h = maxOf(minOf(byWidth / aspect, byHeight), MinimumFrameHeight)
    return minOf(h * aspect, byWidth) to h
}

// iOS RoomFrames.filmedFirst: me, then people who filmed, keeping the original order otherwise.
fun filmedFirst(columns: List<RoomColumn>): List<RoomColumn> =
    columns.withIndex().sortedWith(
        compareBy({ if (it.value.isMine) 0 else if (it.value.clips.isEmpty()) 2 else 1 }, { it.index }),
    ).map { it.value }

class RoomFrameActions(
    val myId: String,
    val signedOut: Boolean,
    val slotTitle: (Int) -> String?,
    val onPlay: (ClipBody) -> Unit,
    val onFilm: () -> Unit,
    val canFilm: Boolean,
    val reactionsFor: (ClipBody) -> List<ReactionBody>,
    val latestCommentFor: (ClipBody) -> CommentBody?,
    val onReact: (ClipBody, String) -> Unit,
    val hasPoked: (String) -> Boolean,
    val onPoke: (String) -> Unit,
    val onSignIn: () -> Unit,
    val isLocked: (ClipBody) -> Boolean,
    val onUnlock: () -> Unit,
    val avatarFor: (String) -> java.io.File?,
)

@Composable
fun RoomClipGrid(code: String, columns: List<RoomColumn>, landscape: Boolean, actions: RoomFrameActions, modifier: Modifier = Modifier) {
    val shown = filmedFirst(columns).filter { it.clips.isNotEmpty() }
    val aspect = if (landscape) 4f / 3f else 3f / 4f
    val (gridColumns, gridRows) = roomFrameGrid(shown.size, landscape)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val (cellW, cellH) = roomFrameCell(maxWidth, maxHeight, shown.size, aspect, landscape)
        val total = cellH * gridRows + FrameSpacing * (gridRows - 1)
        val scroll = rememberScrollState()
        Column(
            Modifier.fillMaxWidth().then(if (total > maxHeight + 1.dp) Modifier.verticalScroll(scroll) else Modifier),
            verticalArrangement = Arrangement.spacedBy(FrameSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            shown.chunked(gridColumns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(FrameSpacing)) {
                    row.forEach { column ->
                        PersonFrame(code, column, actions, Modifier.size(cellW, cellH))
                    }
                }
            }
        }
    }
}
