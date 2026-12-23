package com.cassie.oneday.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.cassie.oneday.ui.onboarding.AvatarSetup
import com.cassie.oneday.ui.onboarding.FirstRunWelcome
import com.cassie.oneday.ui.onboarding.PermissionPrimer
import com.cassie.oneday.ui.theme.AppSkin
import com.cassie.oneday.ui.theme.OneDayTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// First-run pages sit outside RootShell, so ScreensTest can't reach them by route.
// Run: ./gradlew recordRoborazziDebug --tests '*OnboardingScreensTest*' --max-workers=2
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
class OnboardingScreensTest(private val page: Page) {
    class Page(val name: String, val skin: AppSkin = AppSkin.CREAM, val content: @Composable () -> Unit) {
        override fun toString() = name
    }

    @get:Rule val compose = createComposeRule()

    @Test
    fun capture() {
        compose.setContent { OneDayTheme(skin = page.skin, dark = false) { page.content() } }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("../screenshots/${page.name}.png")
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun pages() = listOf(
            Page("onboarding-1-welcome") { FirstRunWelcome(signedIn = false, onStart = {}, onSolo = {}, onHaveAccount = {}) },
            Page("onboarding-1-welcome-blue", AppSkin.BLUE) {
                FirstRunWelcome(signedIn = false, onStart = {}, onSolo = {}, onHaveAccount = {})
            },
            Page("onboarding-2-permissions") { PermissionPrimer(onDone = {}) },
            Page("onboarding-3-avatar") { AvatarSetup(onFinish = {}) },
        )
    }
}
