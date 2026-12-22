package com.cassie.oneday.ui.settings

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.i18n.Strings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// The three confirmation/result dialogs from SettingsView.swift's confirmationDialog/alert modifiers.
@Composable
fun SettingsAccountDialogs(
    nav: NavController,
    scope: CoroutineScope,
    showSignOutConfirm: Boolean,
    onSignOutConfirmChange: (Boolean) -> Unit,
    showDeleteConfirm: Boolean,
    onDeleteConfirmChange: (Boolean) -> Unit,
    showDeleteFailed: Boolean,
    onDeleteFailedChange: (Boolean) -> Unit,
    onDeletingChange: (Boolean) -> Unit,
) {
    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { onSignOutConfirmChange(false) },
            title = { Text(Strings.pick("退出登录？", "Sign out?")) },
            text = {
                Text(
                    Strings.pick(
                        "房间会先隐藏，重新登录就回来",
                        "Shared rooms will be hidden on this device until you sign back in. Your own stories stay put.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    OneDayApp.instance.api.signOut()
                    onSignOutConfirmChange(false)
                }) { Text(Strings.pick("退出登录", "Sign out"), color = Color.Red) }
            },
            dismissButton = { TextButton(onClick = { onSignOutConfirmChange(false) }) { Text(Strings.pick("取消", "Cancel")) } },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { onDeleteConfirmChange(false) },
            title = { Text(Strings.pick("删除账号和所有内容？", "Delete your account and everything in it?")) },
            text = {
                Text(
                    Strings.pick(
                        "这会永久删除这台设备上的全部选题和片段，以及你在共享房间里上传的片段、回应和评论。朋友们自己的片段会保留，但你的名字会被移除。此操作无法撤销。",
                        "This permanently removes every story and clip on this device, plus the clips, reactions and comments you added to shared rooms. Your friends keep their own clips, but your name is removed. This cannot be undone.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteConfirmChange(false)
                    onDeletingChange(true)
                    scope.launch {
                        try {
                            deleteAccount()
                            onDeletingChange(false)
                            nav.popBackStack()
                        } catch (e: Exception) {
                            onDeletingChange(false)
                            onDeleteFailedChange(true)
                        }
                    }
                }) { Text(Strings.pick("永久删除", "Delete permanently"), color = Color.Red) }
            },
            dismissButton = { TextButton(onClick = { onDeleteConfirmChange(false) }) { Text(Strings.pick("取消", "Cancel")) } },
        )
    }

    if (showDeleteFailed) {
        AlertDialog(
            onDismissRequest = { onDeleteFailedChange(false) },
            title = { Text(Strings.pick("没有删干净", "Not fully deleted")) },
            text = {
                Text(
                    Strings.pick(
                        "还有一部分没删掉，连上网再试一次会接着删",
                        "The connection dropped and some of your records are still in the cloud. Nothing on this device has been touched. Try again when you're back online and it will pick up where it stopped.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteFailedChange(false)
                    onDeleteConfirmChange(true)
                }) { Text(Strings.pick("永久删除", "Delete permanently"), color = Color.Red) }
            },
            dismissButton = { TextButton(onClick = { onDeleteFailedChange(false) }) { Text(Strings.pick("取消", "Cancel")) } },
        )
    }
}
