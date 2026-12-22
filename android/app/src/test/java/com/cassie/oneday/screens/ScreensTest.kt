package com.cassie.oneday.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.cassie.oneday.ui.shell.RootShell
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.shell.Tab
import com.cassie.oneday.ui.theme.OneDayTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Draws every main page on the JVM so layout work can be checked without an emulator.
// Run: ./gradlew recordRoborazziDebug --tests '*ScreensTest*' --max-workers=2  → android/screenshots/
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
class ScreensTest(private val page: Page) {
    data class Page(val name: String, val tab: Tab = Tab.ROOMS, val route: String? = null, val dark: Boolean = false) {
        override fun toString() = name
    }

    @get:Rule val compose = createComposeRule()

    @Test
    fun capture() {
        compose.setContent {
            OneDayTheme(dark = page.dark) {
                RootShell(pendingJoin = null, onJoinHandled = {}, startTab = page.tab, openOnStart = page.route)
            }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("../screenshots/${page.name}.png")
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun pages() = listOf(
            Page("01-rooms"),
            Page("02-rooms-dark", dark = true),
            Page("03-camera", tab = Tab.CAMERA),
            Page("04-mine", route = Routes.MINE),
            Page("05-film", route = Routes.FILM),
            Page("06-room", route = Routes.room("DEMO42")),
            Page("07-chat", route = Routes.chat("DEMO42")),
            Page("08-person", route = "person/DEMO42/google%3Afriend"),
            Page("09-settings", route = Routes.SETTINGS),
            Page("10-signin", route = Routes.SIGN_IN),
            Page("11-signin-email", route = Routes.EMAIL_SIGN_IN),
            Page("12-join", route = Routes.join(null)),
            Page("13-create", route = Routes.CREATE),
        ).map { arrayOf<Any>(it) }
    }
}
