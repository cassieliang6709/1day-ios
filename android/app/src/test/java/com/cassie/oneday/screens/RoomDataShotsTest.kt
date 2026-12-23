package com.cassie.oneday.screens

import androidx.compose.ui.test.ExperimentalTestApi
import coil3.ImageLoader
import coil3.SingletonImageLoader
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.api.OneDayApi
import com.cassie.oneday.api.RoomApi
import com.cassie.oneday.api.Session
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.ui.shell.RootShell
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.shell.Tab
import com.cassie.oneday.ui.theme.OneDayTheme
import com.github.takahirom.roborazzi.captureRoboImage
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// ScreensTest draws a signed-out app with no rooms; this one signs in a fake account in a busy
// room so the pages can be checked with members, clips, reactions and chat on them.
// Run: ./gradlew recordRoborazziDebug --tests '*RoomDataShotsTest*' --max-workers=2  → android/screenshots/
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
class RoomDataShotsTest(private val page: Page) {
    data class Page(val name: String, val route: String?, val probe: String, val dark: Boolean = false) {
        override fun toString() = name
    }

    @get:Rule val compose = createComposeRule()

    private val backend = FakeRoomBackend(CODE)

    @Before
    fun signInToFakeRoom() {
        FakeAndroidKeyStore.install()
        val app = OneDayApp.instance
        val client = OkHttpClient.Builder().addInterceptor(backend.interceptor).build()
        val api = OneDayApi(app.sessions, "https://rooms.fake.test/", client)
        replace(app, "api", api)
        replace(app, "rooms", RoomApi(api))
        app.sessions.save(Session("fake-token", backend.me, System.currentTimeMillis() / 1000 + 30L * 24 * 3600))
        app.account.setDisplayName(backend.myName)
        backend.drawImages(app.filesDir)
        // Robolectric's native graphics hung the JVM when Coil decoded on its own threads.
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(app).coroutineContext(Dispatchers.Main.immediate).build())
    }

    @After
    fun tearDown() {
        // Signing out goes through the app's own reset, so later screenshot tests start signed out.
        OneDayApp.instance.sessions.delete()
        SingletonImageLoader.reset()
        FakeAndroidKeyStore.uninstall()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun capture() {
        compose.setContent {
            OneDayTheme(dark = page.dark) {
                RootShell(pendingJoin = null, onJoinHandled = {}, startTab = Tab.ROOMS, openOnStart = page.route)
            }
        }
        compose.waitUntilAtLeastOneExists(hasText(page.probe, substring = true), timeoutMillis = 20_000)
        if (page.route == Routes.room(CODE)) {
            compose.waitUntil(20_000) {
                RoomRepository.clips(CODE).value.size == backend.clips.size && RoomRepository.members(CODE).value.size == 4
            }
        }
        // Covers and avatars decode on IO threads after the data lands.
        repeat(4) {
            Thread.sleep(250)
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
        }
        compose.onRoot().captureRoboImage("../screenshots/${page.name}.png")
    }

    private fun replace(app: OneDayApp, field: String, value: Any) {
        OneDayApp::class.java.getDeclaredField(field).apply { isAccessible = true }.set(app, value)
    }

    companion object {
        private const val CODE = "SHOTS1"

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun pages() = listOf(
            Page("30-rooms-data", null, "一周早餐"),
            Page("31-room-data", Routes.room(CODE), "阿美"),
            Page("32-room-data-dark", Routes.room(CODE), "阿美", dark = true),
            Page("33-chat-data", Routes.chat(CODE), "我起晚了"),
            Page("34-person-data", "person/$CODE/google%3Aamy", "阿美"),
        ).map { arrayOf<Any>(it) }
    }
}
