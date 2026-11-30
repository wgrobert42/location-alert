package com.miparada.app.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.miparada.core.ChimeSynth
import com.miparada.core.SoundRoute
import kotlin.math.max
import kotlin.math.min

/**
 * Streams the synthesized chime. With headphones it uses a navigation-guidance
 * stream pinned to the headphones (never the speaker) and ducks the user's music;
 * otherwise it uses the alarm stream on the speaker.
 */
class ChimePlayer(context: Context, private val route: SoundRoute, private val device: AudioDeviceInfo?) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(
            if (route == SoundRoute.HEADPHONES) AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE
            else AudioAttributes.USAGE_ALARM,
        )
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .build()

    @Volatile private var running = false
    private var thread: Thread? = null

    /** Plays until [stop]; with [loops] set, stops by itself after that many repetitions. */
    fun start(loops: Int = Int.MAX_VALUE) {
        if (route == SoundRoute.NONE || running) return
        running = true
        audio.requestAudioFocus(focus)
        thread = Thread({ play(loops) }, "chime").apply { start() }
    }

    private fun play(loops: Int) {
        val minBuffer = AudioTrack.getMinBufferSize(ChimeSynth.SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(ChimeSynth.SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(max(minBuffer, ChimeSynth.SAMPLE_RATE / 2))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        try {
            if (device != null) track.setPreferredDevice(device)
            track.play()
            val buffers = HashMap<Float, ShortArray>()
            var i = 0
            while (running && i < loops) {
                val gain = ChimeSynth.loopGain(i++)
                val samples = buffers.getOrPut(gain) { ChimeSynth.chime(gain) }
                var offset = 0
                while (running && offset < samples.size) {
                    val written = track.write(samples, offset, min(4096, samples.size - offset))
                    if (written <= 0) break
                    offset += written
                }
            }
            if (running) Thread.sleep(300) // let the last buffer drain
        } catch (_: Exception) {
        } finally {
            runCatching { track.pause(); track.flush() }
            track.release()
            audio.abandonAudioFocusRequest(focus)
            running = false
        }
    }

    fun stop() {
        running = false
        thread?.join(600)
        thread = null
    }
}
