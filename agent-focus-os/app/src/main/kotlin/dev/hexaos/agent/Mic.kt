package dev.hexaos.agent

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** Records 16 kHz mono PCM for a fixed time into a WAV file. Returns the peak level, 0 to 100% of full scale. */
object Mic {
    private const val RATE = 16_000

    @SuppressLint("MissingPermission") // the caller checks RECORD_AUDIO
    fun record(seconds: Int, out: File): Double {
        val pcm = ByteArray(RATE * 2 * seconds)
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, RATE,
        )
        check(recorder.state == AudioRecord.STATE_INITIALIZED) { "microphone unavailable" }
        var read = 0
        try {
            recorder.startRecording()
            while (read < pcm.size) {
                val n = recorder.read(pcm, read, pcm.size - read)
                check(n > 0) { "microphone read failed: $n" }
                read += n
            }
        } finally {
            recorder.release()
        }
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray()).putInt(36 + pcm.size).put("WAVE".toByteArray())
        header.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
        header.putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        header.put("data".toByteArray()).putInt(pcm.size)
        out.outputStream().use { it.write(header.array()); it.write(pcm) }
        val samples = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        var peak = 0
        while (samples.hasRemaining()) peak = maxOf(peak, abs(samples.get().toInt()))
        return peak * 100.0 / 32768
    }
}
