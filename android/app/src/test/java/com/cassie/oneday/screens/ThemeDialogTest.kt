package com.cassie.oneday.screens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.junit4.createComposeRule
import com.cassie.oneday.ui.theme.AppSkin
import com.cassie.oneday.ui.theme.OneDayTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Material dialogs read colour slots the app never touches directly; this draws one per skin so a
// theme change that makes dialog text unreadable shows up in the screenshots.
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
class ThemeDialogTest(private val case: Case) {
    data class Case(val skin: AppSkin, val dark: Boolean) {
        override fun toString() = "${skin.name.lowercase()}${if (dark) "-dark" else ""}"
    }

    @get:Rule val compose = createComposeRule()

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun dialog() {
        compose.setContent {
            OneDayTheme(skin = case.skin, dark = case.dark) {
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text("把邀请码发出去") },
                    text = { Text("朋友输入邀请码就能进这个房间。") },
                    confirmButton = { TextButton(onClick = {}) { Text("分享") } },
                    dismissButton = { TextButton(onClick = {}) { Text("稍后") } },
                )
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("../screenshots/dialog-$case.png")
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases() = AppSkin.entries.flatMap { listOf(Case(it, false), Case(it, true)) }
    }
}
