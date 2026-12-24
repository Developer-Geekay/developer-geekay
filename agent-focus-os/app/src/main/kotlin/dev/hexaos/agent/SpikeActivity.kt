package dev.hexaos.agent

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.ScrollView
import android.widget.TextView
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import java.io.File
import java.util.concurrent.Executors

/**
 * Phase 0 test bench, driven from adb:
 *   am start -n dev.hexaos.agent/.SpikeActivity --es run perms|speech|llm|audio|mic
 * Results go to logcat (tag AgentSpike) and the screen.
 */
class SpikeActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var output: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        output = TextView(this).apply { setPadding(32, 96, 32, 32) }
        setContentView(ScrollView(this).apply { addView(output) })
        getExternalFilesDir(null) // the app must create its own folder before models are pushed into it
        start(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        start(intent)
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }

    private fun start(intent: Intent) {
        val run = intent.getStringExtra("run") ?: "perms"
        worker.execute {
            try {
                log("--- $run ---")
                run(run)
            } catch (e: Throwable) { // includes missing native libraries
                log("ERROR $e")
                Log.e(TAG, run, e)
            }
            log("--- done $run ---")
        }
    }

    private fun run(what: String) {
        if (what == "perms") return reportPermissions()
        val set = EvalSet.load(assets)
        val models = File(getExternalFilesDir(null), "models")
        val wavs = File(getExternalFilesDir(null), "wav")
        if (what == "speech") return SpeechSpike(set, models.resolve("tts"), ::log).synthesise(wavs)

        val model = models.resolve("gemma-4-E2B-it.litertlm")
        check(model.isFile) { "model missing: run scripts/push-models.sh" }
        LlmSpike(set, model, cacheDir, ::log).use { llm ->
            when (what) {
                "llm" -> llm.evaluate()
                "audio" -> llm.evaluate(wavs)
                "mic" -> {
                    check(checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        "grant RECORD_AUDIO first"
                    }
                    val wav = File(cacheDir, "mic.wav")
                    log("speak now (5 s)")
                    val peak = Mic.record(5, wav)
                    log("thinking (peak level %.1f%%)".format(peak))
                    log(llm.describe(llm.ask(Contents.of(Content.AudioFile(wav.absolutePath)))))
                    wav.delete()
                }
                else -> log("unknown run: $what")
            }
        }
    }

    private fun reportPermissions() {
        val info = packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        val privileged = applicationInfo.sourceDir.contains("/priv-app/")
        val system = applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
        log("installed at ${applicationInfo.sourceDir} (system=$system, priv-app=$privileged)")
        info.requestedPermissions?.forEach { name ->
            val granted = checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED
            log("${if (granted) "GRANTED" else "denied "} ${name.removePrefix("android.permission.")}")
        }
    }

    private fun log(line: String) {
        Log.i(TAG, line)
        runOnUiThread { output.append("$line\n") }
    }

    private companion object {
        const val TAG = "AgentSpike"
    }
}
