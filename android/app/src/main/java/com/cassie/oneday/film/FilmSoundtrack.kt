package com.cassie.oneday.film

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.cassie.oneday.model.Mood
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Port of ios/AISetlog/Services/Media/FilmSoundtrack.swift. Looping the music sequence
// (EditedMediaItemSequence.setIsLooping) lets Transformer repeat and trim it to the film's length,
// so there is no manual insertTimeRange loop. iOS's 1 s fade-out at the end is not ported yet.
object FilmSoundtrack {
    enum class Mode { ORIGINAL, MUSIC, MIX }

    data class Track(val id: String, val moods: List<Mood>)

    val catalog = listOf(
        Track("sunny", listOf(Mood.HAPPY)),
        Track("spark", listOf(Mood.HAPPY, Mood.ANGRY)),
        Track("breeze", listOf(Mood.CALM)),
        Track("drift", listOf(Mood.TIRED, Mood.CALM)),
        Track("rain", listOf(Mood.SAD, Mood.TIRED)),
        Track("film", emptyList()),
    )

    private const val ORIGINAL_UNDER_MUSIC = 0.3f

    fun pick(mood: Mood?, excluding: Track? = null): Track {
        val suited = catalog.filter { mood == null || it.moods.isEmpty() || it.moods.contains(mood) }
        return suited.filter { it != excluding }.randomOrNull()
            ?: catalog.firstOrNull { it != excluding }
            ?: catalog.first()
    }

    suspend fun render(context: Context, film: File, mode: Mode, track: Track?): File {
        if (mode == Mode.ORIGINAL || track == null) return film
        val music = withContext(Dispatchers.IO) { assetFile(context, track) }
        val filmItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(film)))
            .setRemoveAudio(mode == Mode.MUSIC)
            .setEffects(Effects(if (mode == Mode.MIX) listOf(volume(ORIGINAL_UNDER_MUSIC)) else emptyList(), emptyList()))
            .build()
        val musicItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(music))).setRemoveVideo(true).build()
        val composition = Composition.Builder(
            EditedMediaItemSequence.Builder(listOf(filmItem)).build(),
            EditedMediaItemSequence.Builder(listOf(musicItem)).setIsLooping(true).build(),
        ).build()
        val out = File(context.cacheDir, "oneday_film_sound_${System.currentTimeMillis()}.mp4")
        FilmMaker.runTransformer(context, composition, out.path)
        return out
    }

    // Camera clips are mono or stereo; a matrix per layout keeps either one at the same gain.
    private fun volume(gain: Float): AudioProcessor = ChannelMixingAudioProcessor().apply {
        putChannelMixingMatrix(ChannelMixingMatrix.create(1, 1).scaleBy(gain))
        putChannelMixingMatrix(ChannelMixingMatrix.create(2, 2).scaleBy(gain))
    }

    // Transformer's default asset loader is least likely to trip on scheme handling with a real file:// URI,
    // so the asset is copied to cache once rather than relied on via an asset:/// Uri.
    private fun assetFile(context: Context, track: Track): File {
        val dest = File(context.cacheDir, "oneday_music_${track.id}.m4a")
        if (!dest.exists() || dest.length() == 0L) {
            context.assets.open("music/${track.id}.m4a").use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
        }
        return dest
    }
}
