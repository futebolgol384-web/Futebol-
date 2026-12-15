package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.example.engine.PitchConfig
import com.example.engine.SoundCue
import com.example.model.MatchSettings
import com.example.model.PitchSurface

class VnxAudioEngine(context: Context) {
    private val appContext = context.applicationContext
    private var soundPool: SoundPool? = null
    private val soundIds = HashMap<SoundCue, Int>()
    private var musicPlayer: MediaPlayer? = null
    private var currentMusicAsset: String? = null
    private var soundEnabled = true
    private var musicEnabled = true
    private var sfxVolume = 0.85f

    init {
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(10)
                .setAudioAttributes(attrs)
                .build()
            soundPool = pool

            val assetMap = mapOf(
                SoundCue.KICK to "stickman2014/audio/Kick.ogg",
                SoundCue.BOUNCE to "stickman2014/audio/Bounce.ogg",
                SoundCue.POLE to "stickman2014/audio/Pole.ogg",
                SoundCue.FENCE to "stickman2014/audio/Fence.ogg",
                SoundCue.STOP to "stickman2014/audio/Stop.ogg",
                SoundCue.CLICK to "stickman2014/audio/Click.ogg",
                SoundCue.WHISTLE to "stickman2014/audio/Whistle.ogg",
                SoundCue.WHISTLE_END to "stickman2014/audio/WhistleEnd.ogg",
                SoundCue.CROWD_GOAL to "stickman2014/audio/CrowdGoal.ogg",
                SoundCue.CROWD_EXCITE to "stickman2014/audio/CrowdExcite.ogg"
            )
            for ((cue, path) in assetMap) {
                try {
                    appContext.assets.openFd(path).use { afd ->
                        soundIds[cue] = pool.load(afd, 1)
                    }
                } catch (_: Throwable) {
                    // Asset missing or headless test environment
                }
            }
        } catch (_: Throwable) {
            soundPool = null
        }
    }

    fun applySettings(settings: MatchSettings) {
        soundEnabled = settings.soundEnabled
        val prevMusic = musicEnabled
        musicEnabled = settings.musicEnabled
        sfxVolume = settings.sfxVolume.coerceIn(0f, 1f)
        if (!musicEnabled && prevMusic) {
            stopAmbientOrMusic()
        } else if (musicEnabled && !prevMusic && currentMusicAsset != null) {
            val target = currentMusicAsset!!
            currentMusicAsset = null
            playLoopAsset(target, if (target.contains("soundtrack")) 0.42f else 0.32f)
        }
    }

    fun playCue(cue: SoundCue) {
        if (!soundEnabled) return
        val pool = soundPool ?: return
        val id = soundIds[cue] ?: return
        val vol = when (cue) {
            SoundCue.CROWD_GOAL -> (sfxVolume * 0.95f)
            SoundCue.BOUNCE -> (sfxVolume * 0.55f)
            SoundCue.CLICK -> (sfxVolume * 0.7f)
            else -> sfxVolume
        }
        try {
            pool.play(id, vol, vol, 1, 0, 1f)
        } catch (_: Throwable) {
        }
    }

    fun playMenuMusic() {
        playLoopAsset("stickman2014/audio/soundtrack.ogg", 0.40f)
    }

    fun playMatchAmbience(pitchConfig: PitchConfig) {
        val asset = when (pitchConfig.surface) {
            PitchSurface.STREET -> "stickman2014/audio/CrowdStreet.ogg"
            else -> "stickman2014/audio/Crowd.ogg"
        }
        playLoopAsset(asset, 0.28f)
    }

    private fun playLoopAsset(assetPath: String, baseVolume: Float) {
        if (!musicEnabled) {
            currentMusicAsset = assetPath
            return
        }
        if (currentMusicAsset == assetPath && musicPlayer?.isPlaying == true) return
        stopAmbientOrMusic()
        currentMusicAsset = assetPath
        try {
            appContext.assets.openFd(assetPath).use { afd ->
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                mp.isLooping = true
                val v = (baseVolume * sfxVolume).coerceIn(0.05f, 1f)
                mp.setVolume(v, v)
                mp.prepare()
                mp.start()
                musicPlayer = mp
            }
        } catch (_: Throwable) {
            musicPlayer = null
        }
    }

    fun stopAmbientOrMusic() {
        try {
            musicPlayer?.stop()
            musicPlayer?.release()
        } catch (_: Throwable) {
        }
        musicPlayer = null
    }

    fun release() {
        stopAmbientOrMusic()
        try {
            soundPool?.release()
        } catch (_: Throwable) {
        }
        soundPool = null
    }
}
