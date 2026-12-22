package com.cassie.oneday.film

import android.content.Context
import com.cassie.oneday.model.Mood
import java.io.File
import java.io.FileOutputStream

// Port of ios/AISetlog/Services/Media/FilmSoundtrack.swift's catalog + mood matching. Looping the music
// sequence (EditedMediaItemSequence.setIsLooping) lets Transformer trim/repeat it to the video's length,
// so unlike iOS there is no manual insertTimeRange loop or fade-out ramp here.
object FilmSoundtrack {
    data class Track(val id: String, val moods: List<Mood>)

    val catalog = listOf(
        Track("sunny", listOf(Mood.HAPPY)),
        Track("spark", listOf(Mood.HAPPY, Mood.ANGRY)),
        Track("breeze", listOf(Mood.CALM)),
        Track("drift", listOf(Mood.TIRED, Mood.CALM)),
        Track("rain", listOf(Mood.SAD, Mood.TIRED)),
        Track("film", emptyList()),
    )

    fun pick(mood: Mood?): Track {
        val suited = catalog.filter { mood == null || it.moods.isEmpty() || it.moods.contains(mood) }
        return suited.randomOrNull() ?: catalog.last()
    }

    // Transformer's default asset loader is least likely to trip on scheme handling with a real file:// URI,
    // so the asset is copied to cache once rather than relied on via an asset:/// Uri.
    fun assetFile(context: Context, track: Track): File {
        val dest = File(context.cacheDir, "oneday_music_${track.id}.m4a")
        if (!dest.exists() || dest.length() == 0L) {
            context.assets.open("music/${track.id}.m4a").use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
        }
        return dest
    }
}
