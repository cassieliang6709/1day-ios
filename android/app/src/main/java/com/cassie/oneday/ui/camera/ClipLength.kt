package com.cassie.oneday.ui.camera

import com.cassie.oneday.i18n.Strings

// Mirrors iOS Challenge.ClipLength (tiny/story/scene): the shutter auto-stops at this many seconds.
enum class ClipLength(val seconds: Int) {
    TINY(2),
    STORY(5),
    SCENE(10),
    ;

    val label: String get() = Strings.pick("$seconds 秒", "${seconds}s")
}
