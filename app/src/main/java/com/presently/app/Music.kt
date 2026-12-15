package com.presently.app
import android.content.Context
import android.media.*
import android.net.Uri

/** Focus music: 4 lyric-free tracks synthesised on the phone (no files, no copyright) + the user's own audio files. */
object Music {
    val builtIn = listOf("🌌 Deep Focus (soft pads)", "🌧️ Soft Rain", "🧠 Alpha Waves (headphones)", "🎐 Calm Drift", "🌊 Ocean Waves", "🔥 Fireplace", "💨 Mountain Wind", "✨ Starlight Drone", "🎹 Piano Dream", "🌲 Forest Night")
    var cur = -1; var file = -1
    @Volatile var paused = false
    @Volatile private var vol = 0.4f
    @Volatile private var token = 0
    @Volatile var previewing = false
    private val hh = android.os.Handler(android.os.Looper.getMainLooper())
    /** Plays a locked track for 25 seconds so you can hear what you are working towards. */
    fun preview(c: Context, i: Int) { playBuiltIn(c, i); if (cur != i) return; previewing = true; val t = token; hh.postDelayed({ if (previewing && token == t) stop() }, 25_000L) }
    private var mp: MediaPlayer? = null

    fun playing() = cur >= 0 || file >= 0
    fun togglePause() { if (!playing()) return; paused = !paused; mp?.let { try { if (paused) it.pause() else it.start() } catch (e: Exception) {} } }
    fun setVolume(v: Float) { vol = v; mp?.setVolume(v, v) }
    fun stop() {
        token++; cur = -1; file = -1; paused = false; previewing = false
        mp?.let { try { it.stop() } catch (e: Exception) {}; it.release() }; mp = null
    }
    fun playBuiltIn(c: Context, i: Int) {
        if (!Store.bool(c, "allsound")) return
        stop(); vol = Store.num(c, "musicvol", 40) / 100f; cur = i
        val my = ++token
        Thread { gen(i, my) }.start()
    }
    fun playFile(c: Context, idx: Int) {
        val files = Store.musicFiles(c); if (files.isEmpty() || !Store.bool(c, "allsound")) return
        stop(); vol = Store.num(c, "musicvol", 40) / 100f; file = idx % files.size
        val app = c.applicationContext
        try {
            val m = MediaPlayer()
            m.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            m.setDataSource(app, Uri.parse(files[file].first)); m.setVolume(vol, vol)
            m.setOnCompletionListener { playFile(app, file + 1) }
            m.setOnPreparedListener { it.start() }
            m.prepareAsync(); mp = m
        } catch (e: Exception) { mp = null; file = -1 }
    }

    private fun gen(kind: Int, my: Int) {
        val sr = 22050; val n = 2048
        val min = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val at = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(maxOf(min, n * 4) * 2).setTransferMode(AudioTrack.MODE_STREAM).build()
        at.play()
        val buf = ShortArray(n * 2); var t = 0.0; val rnd = java.util.Random(); val tau = 2 * Math.PI
        val chords = arrayOf(doubleArrayOf(110.0, 164.8, 220.0, 261.6), doubleArrayOf(87.3, 130.8, 174.6, 220.0), doubleArrayOf(130.8, 196.0, 261.6, 329.6), doubleArrayOf(98.0, 146.8, 196.0, 246.9))
        val ph = DoubleArray(8); var b1 = 0.0; var b2 = 0.0; var pop = 0.0; var lp = 0.0
        val voices = ArrayList<DoubleArray>(); val penta = doubleArrayOf(261.6, 293.7, 329.6, 392.0, 440.0, 523.3); var nextNote = 0.0
        while (token == my) {
            if (paused) { try { at.pause() } catch (e: Exception) {}; while (paused && token == my) Thread.sleep(80); if (token != my) break; try { at.play() } catch (e: Exception) {} }
            for (i in 0 until n) {
                var l = 0.0; var r = 0.0
                when (kind) {
                    0 -> { val seg = (t / 10.0).toInt() % 4; val x = (t % 10.0) / 10.0; val env = Math.sin(Math.PI * x).let { it * it }
                        for (k in 0..3) { ph[k] += tau * chords[seg][k] / sr; val s = Math.sin(ph[k]) * 0.17 * env * (0.8 + 0.2 * Math.sin(t * 0.3 + k)); l += s * (1 - k * 0.15); r += s * (0.55 + k * 0.15) } }
                    1 -> { b1 = b1 * 0.995 + 0.06 * (rnd.nextDouble() - 0.5); b2 = b2 * 0.995 + 0.06 * (rnd.nextDouble() - 0.5)
                        val hiss = 0.03 * (0.6 + 0.4 * Math.sin(t * 0.2)); l = b1 * 2.2 + (rnd.nextDouble() - 0.5) * hiss; r = b2 * 2.2 + (rnd.nextDouble() - 0.5) * hiss }
                    2 -> { ph[0] += tau * 200.0 / sr; ph[1] += tau * 210.0 / sr; ph[2] += tau * 100.0 / sr
                        val a = 0.85 + 0.15 * Math.sin(t * 0.2); l = (Math.sin(ph[0]) * 0.25 + Math.sin(ph[2]) * 0.12) * a; r = (Math.sin(ph[1]) * 0.25 + Math.sin(ph[2]) * 0.12) * a }
                    3 -> {
                        if (t >= nextNote) { voices.add(doubleArrayOf(penta[rnd.nextInt(6)] * (if (rnd.nextInt(4) == 0) 0.5 else 1.0), 0.0, 0.0)); nextNote = t + 0.9 + rnd.nextDouble() * 1.6; if (voices.size > 8) voices.removeAt(0) }
                        for (v in voices) { v[1] += 1.0 / sr; v[2] += tau * v[0] / sr; val s = (Math.sin(v[2]) + 0.3 * Math.sin(2 * v[2])) * 0.16 * Math.exp(-v[1] * 1.1); l += s; r += s * 0.85 }
                        ph[0] += tau * 65.4 / sr; val d = Math.sin(ph[0]) * 0.05; l += d; r += d
                    }
                    4 -> { val sw = 0.5 + 0.5 * Math.sin(t * 0.12); val sw2 = 0.5 + 0.5 * Math.sin(t * 0.12 + 1.2)
                        b1 = b1 * 0.995 + 0.06 * (rnd.nextDouble() - 0.5); b2 = b2 * 0.995 + 0.06 * (rnd.nextDouble() - 0.5)
                        l = b1 * 2.6 * (0.3 + 0.7 * sw * sw) + (rnd.nextDouble() - 0.5) * 0.04 * sw; r = b2 * 2.6 * (0.3 + 0.7 * sw2 * sw2) + (rnd.nextDouble() - 0.5) * 0.04 * sw2 }
                    5 -> { b1 = b1 * 0.995 + 0.06 * (rnd.nextDouble() - 0.5); if (rnd.nextDouble() < 0.0006) pop = 0.35 + 0.4 * rnd.nextDouble(); pop *= 0.996
                        l = b1 * 1.3 + (rnd.nextDouble() - 0.5) * pop * 2; r = b1 * 1.3 + (rnd.nextDouble() - 0.5) * pop * 2 }
                    6 -> { val g = 0.3 + 0.7 * (0.5 + 0.5 * Math.sin(t * 0.07) * Math.sin(t * 0.11)); lp += ((rnd.nextDouble() - 0.5) - lp) * (0.01 + 0.04 * g); l = lp * 7 * g; r = lp * 6.2 * g }
                    7 -> { val fr = doubleArrayOf(55.0, 82.5, 110.0, 165.0, 220.0, 330.0)
                        for (k in 0..5) { ph[k] += tau * fr[k] / sr; val s = Math.sin(ph[k]) * (0.12 / (1 + k * 0.5)) * (0.7 + 0.3 * Math.sin(t * 0.15 + k)); l += s * (0.6 + 0.08 * k); r += s * (1 - 0.08 * k) } }
                    8 -> {
                        if (t >= nextNote) { voices.add(doubleArrayOf(doubleArrayOf(220.0, 261.6, 329.6, 392.0, 493.9)[rnd.nextInt(5)], 0.0, 0.0)); nextNote = t + 1.8 + rnd.nextDouble() * 1.4; if (voices.size > 6) voices.removeAt(0) }
                        for (v in voices) { v[1] += 1.0 / sr; v[2] += tau * v[0] / sr; val s = (Math.sin(v[2]) + 0.5 * Math.sin(2 * v[2]) + 0.25 * Math.sin(3 * v[2])) * 0.13 * Math.exp(-v[1] * 0.8); l += s * 0.9; r += s }
                    }
                    9 -> { b1 = b1 * 0.995 + 0.06 * (rnd.nextDouble() - 0.5); ph[0] += tau * 4300.0 / sr
                        val gate = if (Math.sin(tau * 6.0 * t) > 0.6 && Math.sin(tau * 0.4 * t) > -0.2) 1.0 else 0.0
                        val ck = Math.sin(ph[0]) * gate * 0.035 * (0.7 + 0.3 * Math.sin(tau * 1.1 * t)); l = b1 * 0.9 + ck; r = b1 * 0.9 + ck * 0.8 }
                }
                buf[2 * i] = (l.coerceIn(-0.95, 0.95) * 32767).toInt().toShort(); buf[2 * i + 1] = (r.coerceIn(-0.95, 0.95) * 32767).toInt().toShort()
                t += 1.0 / sr
            }
            at.setVolume(vol); at.write(buf, 0, buf.size)
        }
        try { at.stop() } catch (e: Exception) {}; at.release()
    }
}
