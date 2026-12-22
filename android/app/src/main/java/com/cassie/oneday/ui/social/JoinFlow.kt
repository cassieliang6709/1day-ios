package com.cassie.oneday.ui.social

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.api.ApiFailure
import com.cassie.oneday.api.Ids
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.cancel
import com.cassie.oneday.i18n.couldntJoin
import com.cassie.oneday.i18n.errorNetwork
import com.cassie.oneday.i18n.errorNoRoom
import com.cassie.oneday.i18n.errorRoomFull
import com.cassie.oneday.i18n.errorRoomJoinFailed
import com.cassie.oneday.i18n.joinTimedOut
import com.cassie.oneday.i18n.joining
import com.cassie.oneday.i18n.ok
import com.cassie.oneday.model.RoomBody
import com.cassie.oneday.ui.design.glassSurface
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.io.IOException

class JoinFailure(val userMessage: String) : Exception(userMessage)

// iOS ChallengeStore.joinRoom + PlansHomeView.startJoin: already-joined rooms open straight away,
// a full room is refused before writing the membership, and the whole attempt gives up after 20 s.
suspend fun joinRoomByCode(raw: String): RoomBody {
    val code = Ids.normalizeInvite(raw) ?: throw JoinFailure(Strings.errorNoRoom)
    RoomRepository.rooms.value.firstOrNull { it.code == code }?.let { return it }
    val me = OneDayApp.instance.account.authorId
    try {
        return withTimeout(20_000) {
            val members = OneDayApp.instance.rooms.members(code)
            if (members.none { it.userID == me } && members.size >= Ids.ROOM_CAPACITY) {
                throw JoinFailure(Strings.errorRoomFull)
            }
            RoomRepository.joinRoom(code, OneDayApp.instance.account.displayName.value)
        }
    } catch (e: TimeoutCancellationException) {
        throw JoinFailure(Strings.joinTimedOut)
    } catch (e: ApiFailure.NotFound) {
        throw JoinFailure(Strings.errorNoRoom)
    } catch (e: ApiFailure.Unavailable) {
        throw JoinFailure(Strings.errorNetwork)
    } catch (e: IOException) {
        throw JoinFailure(Strings.errorNetwork)
    } catch (e: ApiFailure) {
        throw JoinFailure(Strings.errorRoomJoinFailed)
    }
}

// iOS PlansHomeView.joiningOverlay: spinner + cancel on a glass card while the join runs.
@Composable
fun JoiningOverlay(onCancel: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.glassSurface().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(Modifier.size(34.dp), color = OneDay.colors.inkSoft, strokeWidth = 3.dp)
        Spacer(Modifier.height(8.dp))
        Text(Strings.joining, style = OneDayType.body, color = OneDay.colors.inkSoft)
        Spacer(Modifier.height(14.dp))
        TextButton(onClick = onCancel) {
            Text(
                Strings.cancel, color = OneDay.colors.brandText,
                style = OneDayType.subhead.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
fun JoinErrorAlert(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.couldntJoin) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(Strings.ok) } },
    )
}
