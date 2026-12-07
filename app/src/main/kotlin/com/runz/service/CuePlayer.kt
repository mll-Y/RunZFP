package com.runz.service

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.runz.run.Closeness
import com.runz.run.Cue
import com.runz.run.vibrationFor

/**
 * Plays the run's cues (RunCues) as a short tone and a vibration, from RunService, so they also play with the
 * screen off and the phone in a pocket (FR-18, NFR-04). The tones are Android's own (ToneGenerator), so there are no
 * sound files. They play at the media volume, through headphones when they're in, and the runner's music dips for
 * the length of each tone.
 *
 * @param soundOn and [vibrationOn] are asked at every cue (the settings), so a change counts straight away.
 */
class CuePlayer(
    context: Context,
    private val soundOn: () -> Boolean,
    private val vibrationOn: () -> Boolean,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val tones: ToneGenerator? = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, VOLUME) }.getOrNull()
    private val vibrator: Vibrator? = (
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
        )?.takeIf { it.hasVibrator() }
    private val handler = Handler(Looper.getMainLooper())

    /** The music dips while a tone plays (other apps lower their volume), and comes back after. */
    private val dip = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val musicBack = Runnable { audio?.abandonAudioFocusRequest(dip) }

    // The app has no Timber. The log line says only which cue played: how the cues are checked on the emulator.
    @SuppressLint("LogNotTimber")
    fun play(cue: Cue) {
        val sound = soundOn()
        val vibration = vibrationOn()
        Log.d(TAG, "$cue sound=$sound vibration=$vibration")
        if (sound) sound(cue)
        if (vibration) vibrationFor(cue)?.let { vibrate(it) }
    }

    /**
     * Vibrates as a game's (media) vibration. Without saying so, Android counts it as touch feedback, which a runner
     * may have turned off in Android's settings (seen on the emulator, 7 Dec 2026).
     */
    private fun vibrate(pattern: LongArray) {
        val phone = vibrator ?: return
        val effect = VibrationEffect.createWaveform(pattern, -1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            phone.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
        } else {
            @Suppress("DEPRECATION")
            phone.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
        }
    }

    private fun sound(cue: Cue) {
        val generator = tones ?: return
        val (tone, ms) = toneFor(cue)
        audio?.requestAudioFocus(dip)
        generator.startTone(tone, ms)
        handler.removeCallbacks(musicBack)
        handler.postDelayed(musicBack, ms + 200L)
    }

    /** Lets go of the tone generator once the last cue (the end of the chase) has had time to play. */
    fun release() {
        handler.postDelayed({
            handler.removeCallbacks(musicBack)
            audio?.abandonAudioFocusRequest(dip)
            tones?.release()
        }, 2_000)
    }

    private companion object {
        const val TAG = "RunZCues"

        /** Of the media volume, in percent. */
        const val VOLUME = 80

        /** Which of Android's tones each cue is, and for how long in milliseconds. */
        fun toneFor(cue: Cue): Pair<Int, Int> = when (cue) {
            is Cue.Beep ->
                if (cue.closeness == Closeness.Danger) ToneGenerator.TONE_PROP_BEEP2 to 250 else ToneGenerator.TONE_PROP_BEEP to 150
            is Cue.Caught -> ToneGenerator.TONE_PROP_NACK to 600
            Cue.SupplyTaken -> ToneGenerator.TONE_PROP_ACK to 400
            Cue.Escaped -> ToneGenerator.TONE_SUP_CONFIRM to 1_000
            Cue.OutOfLives -> ToneGenerator.TONE_SUP_ERROR to 1_200
            Cue.SignalLost, Cue.Frozen -> ToneGenerator.TONE_PROP_PROMPT to 300
        }
    }
}
