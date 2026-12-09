package com.honeysgambit.app

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Two independent playback buses: one continuous score deck and one ambience/SFX deck.
 * Audio files are optional during development; missing resources fail silently and are
 * ignored safely so the player never crashes on an incomplete asset pack.
 */
class StoryAudioController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val musicPlayers = listOf(
        ExoPlayer.Builder(appContext).build(),
        ExoPlayer.Builder(appContext).build()
    )
    private val ambiencePlayer = ExoPlayer.Builder(appContext).build()
    private val effectPlayers = mutableMapOf<String, ExoPlayer>()
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    init {
        (musicPlayers + ambiencePlayer).forEach { it.setAudioAttributes(audioAttributes, true) }
    }

    private var activeMusic = 0
    private var currentMusicName = ""
    private var currentAmbienceName = ""
    private var preloadedMusicName = ""
    private var preloadedMusicIndex = -1
    private var musicBaseVolume = 0.82f
    private var ambienceBaseVolume = 0.62f
    private var muted = false
    private var musicMuted = false
    private var ambienceMuted = false
    private var musicPosition = 0L
    private var ambiencePosition = 0L
    private var stopped = false
    private var shouldResume = false

    private fun rawUri(resourceName: String): Uri? {
        val id = appContext.resources.getIdentifier(resourceName, "raw", appContext.packageName)
        if (id == 0) return null
        return Uri.parse("android.resource://${appContext.packageName}/$id")
    }

    fun setMuted(value: Boolean) {
        muted = value
        applyVolumes()
    }

    fun setMusicMuted(value: Boolean) {
        musicMuted = value
        applyVolumes()
    }

    fun setAmbienceMuted(value: Boolean) {
        ambienceMuted = value
        applyVolumes()
    }

    fun setMusicVolume(value: Float) {
        musicBaseVolume = value.coerceIn(0f, 1f)
        applyVolumes()
    }

    fun setAmbienceVolume(value: Float) {
        ambienceBaseVolume = value.coerceIn(0f, 1f)
        applyVolumes()
    }

    private fun applyVolumes() {
        val musicScale = if (muted || musicMuted) 0f else 1f
        val ambienceScale = if (muted || ambienceMuted) 0f else 1f
        musicPlayers.forEach { it.volume = musicBaseVolume * musicScale }
        ambiencePlayer.volume = ambienceBaseVolume * ambienceScale
        effectPlayers.values.forEach { it.volume = ambienceBaseVolume * ambienceScale }
    }

    fun playChapter(chapter: Int, restart: Boolean = false) {
        scope.launch {
            stopped = false
            shouldResume = true
            val suffix = chapter.toString().padStart(2, '0')
            val musicUri = rawUri("story_music_ch$suffix")
            val ambienceUri = rawUri("story_ambience_ch$suffix")
            if (musicUri != null) {
                crossfadeMusic(musicUri, "story_music_ch$suffix", restart)
                if (chapter < 7) preloadMusic(chapter + 1)
            }
            preloadEffectsForChapter(chapter)
            if (ambienceUri != null && (restart || currentAmbienceName != "story_ambience_ch$suffix")) {
                ambiencePlayer.repeatMode = Player.REPEAT_MODE_ONE
                ambiencePlayer.setMediaItem(MediaItem.fromUri(ambienceUri))
                ambiencePlayer.prepare()
                ambiencePlayer.playWhenReady = !stopped
                currentAmbienceName = "story_ambience_ch$suffix"
            }
            applyVolumes()
        }
    }

    private suspend fun crossfadeMusic(uri: Uri, resourceName: String, restart: Boolean) {
        val current = musicPlayers[activeMusic]
        if (!restart && currentMusicName == resourceName) return
        val nextIndex = 1 - activeMusic
        val next = musicPlayers[nextIndex]
        next.volume = 0f
        if (preloadedMusicName != resourceName || preloadedMusicIndex != nextIndex || restart) {
            next.setMediaItem(MediaItem.fromUri(uri))
            next.prepare()
        } else {
            next.seekTo(0L)
        }
        preloadedMusicName = ""
        preloadedMusicIndex = -1
        next.playWhenReady = !stopped
        val steps = 26
        for (step in 0..steps) {
            val fraction = step.toFloat() / steps
            val scale = if (muted || musicMuted) 0f else 1f
            current.volume = musicBaseVolume * (1f - fraction) * scale
            next.volume = musicBaseVolume * fraction * scale
            delay(25)
        }
        current.pause()
        current.clearMediaItems()
        activeMusic = nextIndex
        currentMusicName = resourceName
    }

    private suspend fun preloadMusic(chapter: Int) {
        val suffix = chapter.toString().padStart(2, '0')
        val name = "story_music_ch$suffix"
        if (currentMusicName == name || preloadedMusicName == name) return
        val uri = rawUri(name) ?: return
        val index = 1 - activeMusic
        val player = musicPlayers[index]
        player.volume = 0f
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        preloadedMusicName = name
        preloadedMusicIndex = index
    }

    fun playAnniversaryRain() {
        scope.launch {
            stopped = false
            shouldResume = true
            val uri = rawUri("story_ambience_ch01") ?: return@launch
            ambienceBaseVolume = .20f
            currentAmbienceName = "story_ambience_ch01"
            ambiencePlayer.repeatMode = Player.REPEAT_MODE_ONE
            ambiencePlayer.volume = 0f
            ambiencePlayer.setMediaItem(MediaItem.fromUri(uri))
            ambiencePlayer.prepare()
            ambiencePlayer.playWhenReady = true
            for (step in 0..24) {
                val scale = step.toFloat() / 24f
                ambiencePlayer.volume = ambienceBaseVolume * scale * if (muted || ambienceMuted) 0f else 1f
                delay(25)
            }
            applyVolumes()
        }
    }

    private fun preloadEffectsForChapter(chapter: Int) {
        val names = when (chapter) {
            2 -> listOf("story_sfx_page_turn")
            3 -> listOf("story_sfx_wood_click")
            4 -> listOf("story_sfx_clock_tick")
            5 -> listOf("story_sfx_queen_slide", "story_sfx_queen_capture_chime", "story_sfx_gentle_exhale")
            6 -> listOf("story_sfx_final_piece")
            7 -> listOf("story_sfx_honey_drop")
            else -> emptyList()
        }
        names.forEach { name ->
            if (effectPlayers.containsKey(name)) return@forEach
            val uri = rawUri(name) ?: return@forEach
            val player = ExoPlayer.Builder(appContext).build()
            player.setAudioAttributes(audioAttributes, true)
            player.volume = 0f
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            effectPlayers[name] = player
        }
    }

    fun playEffect(resourceName: String) {
        if (muted || ambienceMuted) return
        val uri = rawUri(resourceName) ?: return
        val player = effectPlayers.getOrPut(resourceName) {
            ExoPlayer.Builder(appContext).build().also { it.setAudioAttributes(audioAttributes, true) }
        }
        if (player.mediaItemCount == 0) {
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
        }
        player.seekTo(0L)
        player.volume = if (muted || ambienceMuted) 0f else ambienceBaseVolume
        player.playWhenReady = true
    }

    fun duckForCaption(durationMillis: Long = 1500L) {
        scope.launch {
            val musicScale = if (muted || musicMuted) 0f else 1f
            val ambienceScale = if (muted || ambienceMuted) 0f else 1f
            musicPlayers.forEach { it.volume = musicBaseVolume * .72f * musicScale }
            ambiencePlayer.volume = ambienceBaseVolume * .72f * ambienceScale
            delay(durationMillis)
            applyVolumes()
        }
    }

    fun fadeOutAndPause(durationMillis: Long = 600L, onFinished: () -> Unit = {}) {
        scope.launch {
            val startMusic = musicPlayers[activeMusic].volume
            val startAmbience = ambiencePlayer.volume
            val steps = 24
            for (step in 0..steps) {
                val fraction = 1f - step.toFloat() / steps
                musicPlayers.forEach { it.volume = startMusic * fraction }
                ambiencePlayer.volume = startAmbience * fraction
                delay(durationMillis / steps)
            }
            pause()
            shouldResume = false
            onFinished()
        }
    }

    fun pause() {
        if (musicPlayers.any { it.isPlaying } || ambiencePlayer.isPlaying) shouldResume = true
        stopped = true
        musicPosition = musicPlayers[activeMusic].currentPosition.coerceAtLeast(0L)
        ambiencePosition = ambiencePlayer.currentPosition.coerceAtLeast(0L)
        musicPlayers.forEach { it.pause() }
        ambiencePlayer.pause()
        effectPlayers.values.forEach { it.pause() }
    }

    fun resume() {
        if (!shouldResume) return
        stopped = false
        val music = musicPlayers[activeMusic]
        if (music.mediaItemCount > 0) {
            music.seekTo(musicPosition)
            music.playWhenReady = true
        }
        if (ambiencePlayer.mediaItemCount > 0) {
            ambiencePlayer.seekTo(ambiencePosition)
            ambiencePlayer.playWhenReady = true
        }
        applyVolumes()
    }

    fun restartFromBeginning(preserveRainIntro: Boolean = false) {
        scope.launch {
            stopped = false
            shouldResume = true
            musicPosition = 0L
            ambiencePosition = 0L
            val musicUri = rawUri("story_music_ch01")
            if (musicUri != null) crossfadeMusic(musicUri, "story_music_ch01", restart = true)
            val ambienceUri = rawUri("story_ambience_ch01")
            if (ambienceUri != null) {
                val keepIntroRain = preserveRainIntro &&
                    currentAmbienceName == "story_ambience_ch01" && ambiencePlayer.isPlaying
                if (!keepIntroRain) {
                    ambiencePlayer.repeatMode = Player.REPEAT_MODE_ONE
                    if (currentAmbienceName != "story_ambience_ch01" || ambiencePlayer.mediaItemCount == 0) {
                        ambiencePlayer.setMediaItem(MediaItem.fromUri(ambienceUri))
                        ambiencePlayer.prepare()
                        currentAmbienceName = "story_ambience_ch01"
                    } else {
                        ambiencePlayer.seekTo(0L)
                    }
                    ambiencePlayer.volume = 0f
                }
                ambiencePlayer.playWhenReady = true
                if (!keepIntroRain) {
                    for (step in 0..24) {
                        val scale = step.toFloat() / 24f
                        ambiencePlayer.volume = ambienceBaseVolume * scale * if (muted || ambienceMuted) 0f else 1f
                        delay(25)
                    }
                }
            }
            preloadMusic(2)
            preloadEffectsForChapter(1)
            applyVolumes()
        }
    }

    fun release() {
        stopped = true
        shouldResume = false
        scope.cancel()
        musicPlayers.forEach { it.release() }
        ambiencePlayer.release()
        effectPlayers.values.forEach { it.release() }
        effectPlayers.clear()
    }
}
