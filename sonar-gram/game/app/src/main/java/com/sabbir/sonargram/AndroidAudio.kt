package com.sabbir.sonargram

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock

private fun gameAttributes(): AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

/** One stream, including UI. Partial writes and unavailable/dead devices are handled by AudioPlayer. */
internal class TrackOutput : StereoOutput {
    private val track: AudioTrack
    private var written = 0L
    init {
        val minimum = AudioTrack.getMinBufferSize(RATE,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT)
        check(minimum > 0 && minimum <= RATE*4)
        track = AudioTrack.Builder().setAudioAttributes(gameAttributes())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(maxOf(4096,minimum)).setTransferMode(AudioTrack.MODE_STREAM).build()
        try {
            check(track.state == AudioTrack.STATE_INITIALIZED)
            track.play()
        } catch (t: Throwable) { close(); throw t }
    }
    override fun write(pcm: ShortArray, count: Int) {
        var pos = 0
        while (pos < count) {
            val n = track.write(pcm,pos,count-pos,AudioTrack.WRITE_BLOCKING)
            check(n > 0) { "AudioTrack.write returned $n" }
            pos += n
        }
        written += count/2
    }
    override fun drain() {
        val end = SystemClock.elapsedRealtime()+135
        while (SystemClock.elapsedRealtime() < end && (track.playbackHeadPosition.toLong() and 0xffffffffL) < written) {
            Thread.sleep(5)
        }
    }
    override fun close() {
        try { track.pause(); track.flush() } finally { track.release() }
    }
}

/** Owned by one view. Call lifecycle/settings methods on the main thread. */
@Suppress("DEPRECATION")
internal class GameFocus(private val context: Context, private val player: AudioPlayer) {
    private var manager: AudioManager? = null
    // Keep API 26 types out of fields on devices running the manual minSdk 24 build.
    private var request: Any? = null
    private var listener: AudioManager.OnAudioFocusChangeListener? = null
    private var foreground = false
    private var enabled = false
    private var generation = 0L
    fun resume() { foreground = true; acquire() }
    fun pause() { foreground = false; release() }
    fun enable(on: Boolean) {
        if (enabled == on) return
        enabled = on
        if (on) acquire() else release()
    }
    private fun acquire() {
        if (!foreground || !enabled || listener != null) return
        try {
            val service = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            manager = service
            val token = ++generation
            val callback = AudioManager.OnAudioFocusChangeListener { change ->
                if (token == generation && foreground && enabled) {
                    if (change == AudioManager.AUDIOFOCUS_GAIN) player.resume() else player.pause()
                    if (change == AudioManager.AUDIOFOCUS_LOSS) release()
                }
            }
            listener = callback
            val result = if (Build.VERSION.SDK_INT >= 26) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(gameAttributes())
                    .setOnAudioFocusChangeListener(callback).setWillPauseWhenDucked(true).build()
                request = req
                service.requestAudioFocus(req)
            } else service.requestAudioFocus(callback,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)
            if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) player.resume() else release()
        } catch (_: Throwable) { release() }
    }
    private fun release() {
        generation++; player.pause()
        try {
            if (Build.VERSION.SDK_INT >= 26) (request as? AudioFocusRequest)?.let { manager?.abandonAudioFocusRequest(it) }
            else listener?.let { manager?.abandonAudioFocus(it) }
        } catch (_: Throwable) { /* an absent audio service cannot stop the game */ }
        request = null; manager = null; listener = null
    }
}
