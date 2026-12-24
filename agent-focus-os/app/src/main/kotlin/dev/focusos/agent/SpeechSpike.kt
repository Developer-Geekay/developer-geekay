package dev.focusos.agent

import android.os.SystemClock
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.io.File

/** Speaks every command to WAV files and times it; the model spike then listens to those files. */
class SpeechSpike(private val set: EvalSet, private val ttsDir: File, private val log: (String) -> Unit) {

    fun synthesise(wavDir: File) {
        wavDir.mkdirs()
        val tts = OfflineTts(
            config = OfflineTtsConfig(
                model = OfflineTtsModelConfig(
                    vits = OfflineTtsVitsModelConfig(
                        model = ttsDir.resolve("en_US-amy-low.onnx").absolutePath,
                        tokens = ttsDir.resolve("tokens.txt").absolutePath,
                        dataDir = ttsDir.resolve("espeak-ng-data").absolutePath,
                    ),
                    numThreads = 2,
                ),
            ),
        )
        var spentMs = 0L
        var audioSeconds = 0.0
        try {
            for (case in set.cases) {
                val start = SystemClock.elapsedRealtime()
                val audio = tts.generate(case.text)
                spentMs += SystemClock.elapsedRealtime() - start
                audioSeconds += audio.samples.size.toDouble() / audio.sampleRate
                check(audio.save(wavDir.resolve("${case.id}.wav").absolutePath)) { "could not save ${case.id}" }
            }
        } finally {
            tts.release()
        }
        log("speech synthesis: real-time factor %.3f".format(spentMs / 1000.0 / audioSeconds))
    }
}
