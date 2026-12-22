package com.cassie.oneday.screens

import android.graphics.Bitmap
import com.cassie.oneday.ui.theme.AppSkin
import com.cassie.oneday.ui.social.InviteCardContent
import com.cassie.oneday.ui.social.InviteCardRenderer
import com.cassie.oneday.ui.theme.oneDayColors
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

// The shared invite picture is drawn on a Canvas, not by Compose, so ScreensTest never sees it.
// Run: ./gradlew recordRoborazziDebug --tests '*InviteCardShotTest*' --max-workers=2  → android/screenshots/
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "zh-rCN")
class InviteCardShotTest {
    @Test
    fun creamWithInitial() = save("40-invite-cream", AppSkin.CREAM, InviteCardContent("一周早餐", "K7M2QX", "小悦", null))

    @Test
    fun blueWithLongTitle() = save(
        "41-invite-blue", AppSkin.BLUE,
        InviteCardContent("周末一起去爬山然后拍下每一个好看的瞬间", "A3B9CD", null, null),
    )

    private fun save(name: String, skin: AppSkin, content: InviteCardContent) {
        val context = RuntimeEnvironment.getApplication()
        val bitmap = InviteCardRenderer.render(context, content, oneDayColors(skin, dark = false))
        File("../screenshots").mkdirs()
        File("../screenshots/$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
