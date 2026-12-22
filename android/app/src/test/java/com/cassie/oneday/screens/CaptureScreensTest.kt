package com.cassie.oneday.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.model.RoomBody
import com.cassie.oneday.ui.camera.CameraChromeState
import com.cassie.oneday.ui.camera.CameraLiveLayout
import com.cassie.oneday.ui.camera.CameraLoadingView
import com.cassie.oneday.ui.camera.CameraUnavailableView
import com.cassie.oneday.ui.camera.ReviewScreen
import com.cassie.oneday.ui.design.OneDayCanvas
import com.cassie.oneday.model.Mood
import com.cassie.oneday.ui.mine.DailyCheckIn
import com.cassie.oneday.ui.mine.DayPicker
import com.cassie.oneday.ui.mine.FilmArrange
import com.cassie.oneday.ui.mine.MoodEntry
import com.cassie.oneday.ui.mine.dayKey
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.mine.FilmSoundPanel
import com.cassie.oneday.ui.mine.MineClipPlayer
import com.cassie.oneday.ui.shell.RootShell
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.OneDayTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.util.Date
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Draws the capture, review, Mine and film pages with fake state, since the shell alone can't
// reach a live camera or a library with clips on the JVM.
// Run: ./gradlew recordRoborazziDebug --tests '*CaptureScreensTest*' --max-workers=2
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
class CaptureScreensTest(private val page: Page) {
    class Page(val name: String, val dialog: Boolean = false, val seed: Boolean = false, val content: @Composable () -> Unit) {
        override fun toString() = name
    }

    @get:Rule val compose = createComposeRule()

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun capture() {
        if (page.seed) seedLibrary()
        compose.setContent { OneDayTheme(dark = false) { page.content() } }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        val path = "../screenshots/capture/${page.name}.png"
        if (page.dialog) captureScreenRoboImage(path) else compose.onRoot().captureRoboImage(path)
    }

    companion object {
        private val now = System.currentTimeMillis()

        private fun clip(id: String, ageMinutes: Long, landscape: Boolean = false, caption: String? = null) = LocalClip(
            id = id, fileName = "$id.mp4", recordedAt = now - ageMinutes * 60_000,
            overlayText = caption, orientation = if (landscape) "landscape" else "portrait",
        )

        private fun seedLibrary() {
            val library = OneDayApp.instance.library
            listOf(
                clip("a", 5), clip("b", 30, caption = "早上的咖啡"), clip("c", 60, landscape = true),
                clip("d", 90), clip("e", 120), clip("f", 60 * 26), clip("g", 60 * 27, landscape = true),
            ).forEach(library::add)
        }

        private fun chrome(recording: Boolean = false, hasAudio: Boolean = true, zoom: Float = 1f, slider: Boolean = false) =
            CameraChromeState(
                title = "一天 · 第 3 天", recording = recording, ready = true, stopRequested = false,
                recordedAt = if (recording) Date(now - 800) else null, hasAudio = hasAudio, torchOn = false,
                hasFlash = true, zoom = zoom, zoomRange = 0.5f..10f, showsZoomSlider = slider,
            )

        @Composable
        private fun Live(state: CameraChromeState) = CameraLiveLayout(
            chrome = state, bottomInset = 96.dp, onClose = {}, onOpenSettings = {}, onCapture = {}, onFlip = {},
            onTorch = {}, onZoom = {}, onPinch = {}, onShowsZoomSlider = {},
        ) { Box(Modifier.fillMaxSize().background(Color(0xFF6E7B74))) }

        private val rooms = listOf(
            RoomBody(code = "DEMO42", title = "一周早餐", ownerName = "我"),
            RoomBody(code = "WALK07", title = "下班路上", ownerName = "小林"),
        )

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun pages() = listOf(
            Page("c01-live-idle") { Live(chrome()) },
            Page("c02-live-recording") { Live(chrome(recording = true)) },
            Page("c03-live-no-audio-zoom") { Live(chrome(hasAudio = false, zoom = 2f, slider = true)) },
            Page("c04-loading") { CameraLoadingView(title = "一天 · 第 3 天", onClose = {}) },
            Page("c05-denied") { CameraUnavailableView(title = "一天", denied = true, onClose = {}, onAction = {}) },
            Page("c06-unavailable") { CameraUnavailableView(title = "一天", denied = false, onClose = {}, onAction = {}) },
            Page("c07-review") {
                ReviewScreen(
                    file = File("missing.mp4"), title = "一天 · 第 3 天", recordedAt = Date(now), caption = "",
                    onCaptionChange = {}, rooms = rooms, picked = setOf("DEMO42"), onToggleRoom = {},
                    bottomInset = 96.dp, onClose = {}, onRetake = {}, onDiscard = {}, onDone = {},
                )
            },
            Page("c08-mine", seed = true) {
                RootShell(pendingJoin = null, onJoinHandled = {}, openOnStart = Routes.MINE)
            },
            Page("c09-mine-player", dialog = true) {
                MineClipPlayer(clip = clip("b", 30, caption = "早上的咖啡"), onDismiss = {})
            },
            Page("c10-film", seed = true) {
                RootShell(pendingJoin = null, onJoinHandled = {}, openOnStart = Routes.FILM)
            },
            Page("c11-film-sound") {
                OneDayCanvas {
                    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.Bottom) {
                        FilmSoundPanel(File("missing.mp4"), mood = null, onMixed = {})
                    }
                }
            },
            Page("c12-film-arrange", seed = true) {
                val clips = OneDayApp.instance.library.clips.collectAsState().value
                OneDayCanvas { FilmArrange(clips, 3f / 4f, onDone = {}) }
            },
            Page("c13-day-picker", seed = true) {
                val today = java.time.LocalDate.now()
                Box(Modifier.fillMaxSize().background(OneDay.colors.surface)) {
                    DayPicker(
                        selected = today, today = today,
                        hasSomething = { it == today || it == today.minusDays(1) || it == today.minusDays(2) },
                        mood = { day -> if (day == today.minusDays(1)) Mood.CALM else null },
                        onPick = {},
                    )
                }
            },
            Page("c14-mood-empty") {
                Box(Modifier.fillMaxSize().background(OneDay.colors.surface)) { DailyCheckIn(null, {}, {}, {}) }
            },
            Page("c15-mood-picked") {
                val entry = MoodEntry(dayKey(now), Mood.HAPPY, updatedAt = now)
                Box(Modifier.fillMaxSize().background(OneDay.colors.surface)) { DailyCheckIn(entry, {}, {}, {}) }
            },
        ).map { arrayOf<Any>(it) }
    }
}
