package com.cassie.oneday.film

import com.cassie.oneday.data.LocalClip

// RootShell's NavHost recreates FilmScreen from a route string, so the selected clips (and the
// AI-picked title, if any) ride along in a process-wide singleton rather than as nav arguments.
object FilmSelectionHolder {
    @Volatile var clips: List<LocalClip> = emptyList()
    @Volatile var title: String? = null
}
