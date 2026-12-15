package com.presently.app
import android.content.Context
import android.media.*
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator

object Sfx {
    private fun tone(c: Context, notes: List<Pair<Double, Int>>, wave: (Double) -> Double) {
        if (!Store.bool(c, "sound") || !Store.bool(c, "allsound")) return
        val vol = Store.num(c, "sfxvol", 80) / 100f
        Thread {
            try {
                val sr = 22050; val total = notes.sumOf { it.second } * sr / 1000
                val buf = ShortArray(total); var pos = 0
                for ((f, ms) in notes) { val n = ms * sr / 1000
                    for (i in 0 until n) {
                        val env = minOf(1.0, i / 200.0, (n - i) / 400.0).coerceAtLeast(0.0)
                        buf[pos++] = (wave(2 * Math.PI * f * i / sr) * env * 0.5 * Short.MAX_VALUE).toInt().toShort()
                    } }
                val at = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(buf.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
                at.write(buf, 0, buf.size); at.setVolume(vol); at.play(); Thread.sleep(total * 1000L / sr + 150); at.release()
            } catch (e: Exception) {}
        }.start()
    }
    /** Plays a bundled sound file (res/raw) on the media stream at the app's sound-effects volume. */
    private fun file(c: Context, name: String) {
        if (!Store.bool(c, "sound") || !Store.bool(c, "allsound")) return
        val id = c.resources.getIdentifier(name, "raw", c.packageName); if (id == 0) return
        try {
            val v = Store.num(c, "sfxvol", 80) / 100f
            val mp = MediaPlayer.create(c.applicationContext, id, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(), AudioManager.AUDIO_SESSION_ID_GENERATE) ?: return
            mp.setVolume(v, v); mp.setOnCompletionListener { it.release() }; mp.setOnErrorListener { m, _, _ -> m.release(); true }; mp.start()
        } catch (e: Exception) {}
    }
    fun good(c: Context) = file(c, "good")
    private val ladder = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 880.0, 1046.5, 1174.66, 1318.5, 1568.0, 1760.0)
    /** Short rising blip: the pitch climbs with the answer streak, like a combo meter you can hear. */
    fun pop(c: Context, streak: Int) { val f = ladder[(streak - 1).coerceIn(0, ladder.size - 1)]; tone(c, listOf(f to 60, f * 1.5 to 120)) { Math.sin(it) + 0.25 * Math.sin(2 * it) } }
    fun cheer(c: Context) = tone(c, listOf(659.25 to 70, 783.99 to 70, 987.77 to 70, 1318.5 to 220)) { Math.sin(it) + 0.3 * Math.sin(2 * it) }
    fun miss(c: Context) = tone(c, listOf(196.0 to 90, 146.8 to 160)) { Math.signum(Math.sin(it)) * 0.4 + Math.sin(it) * 0.5 }
    fun bad(c: Context) = file(c, "bad")
}

object Haptics {
    private fun vib(c: Context) = c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    private fun amp(c: Context) = maxOf(1, Store.num(c, "vibstr", 70) * 255 / 100)
    @Suppress("DEPRECATION")
    private fun go(c: Context, ms: Long, e: ((Int) -> VibrationEffect)?) {
        if (!Store.bool(c, "vibe")) return
        val v = vib(c); if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= 26 && e != null) v.vibrate(e(if (v.hasAmplitudeControl()) amp(c) else VibrationEffect.DEFAULT_AMPLITUDE)) else v.vibrate(ms)
    }
    fun tick(c: Context) = go(c, 12) { VibrationEffect.createOneShot(12, it) }
    fun cheer(c: Context) = go(c, 90) { a -> VibrationEffect.createWaveform(longArrayOf(0, 25, 40, 25, 40, 60), intArrayOf(0, a, 0, a, 0, a), -1) }
    fun miss(c: Context) = go(c, 70) { a -> VibrationEffect.createWaveform(longArrayOf(0, 35, 45, 35), intArrayOf(0, a, 0, a), -1) }
    fun test(c: Context) = go(c, 120) { VibrationEffect.createOneShot(120, it) }
    fun phase(c: Context, p: Int) = go(c, if (p == 0) 60L else if (p == 1) 30L else 250L) { a ->
        when (p) {
            0 -> VibrationEffect.createWaveform(longArrayOf(0, 40, 500, 40, 500, 40, 500, 40), intArrayOf(0, a, 0, a, 0, a, 0, a), -1)
            1 -> VibrationEffect.createOneShot(40, a)
            else -> VibrationEffect.createOneShot(450, a)
        }
    }
    /** Vibrates non-stop at amplitude [a] (1..255) until stop() is called. */
    @Suppress("DEPRECATION")
    fun loop(c: Context, a: Int) {
        if (!Store.bool(c, "vibe")) return
        val v = vib(c); if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 1000), intArrayOf(0, if (v.hasAmplitudeControl()) a else VibrationEffect.DEFAULT_AMPLITUDE), 0)) else v.vibrate(longArrayOf(0, 1000), 0)
    }
    fun loopStrength(c: Context) = loop(c, amp(c))
    fun calm(c: Context) = loop(c, 255)
    fun stop(c: Context) { vib(c).cancel() }
}
