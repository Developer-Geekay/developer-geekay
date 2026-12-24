package dev.focusos.agent

import android.os.SystemClock
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.OpenApiTool
import com.google.ai.edge.litertlm.tool
import java.io.File

/** Loads the model and measures which tool it picks and how long it takes. No tool is ever executed. */
class LlmSpike(private val set: EvalSet, model: File, cacheDir: File, private val log: (String) -> Unit) :
    AutoCloseable {

    private class Declared(private val spec: String) : OpenApiTool {
        override fun getToolDescriptionJsonString() = spec
        override fun execute(paramsJsonString: String) = "ok"
    }

    private val engine: Engine

    init {
        val start = SystemClock.elapsedRealtime()
        engine = Engine(
            EngineConfig(
                modelPath = model.absolutePath,
                backend = Backend.CPU(),
                audioBackend = Backend.CPU(),
                cacheDir = cacheDir.absolutePath,
            ),
        )
        engine.initialize()
        log("model loaded in ${SystemClock.elapsedRealtime() - start} ms")
    }

    /** One command in a fresh conversation, so earlier ones cannot influence it. */
    fun ask(input: Contents): Message {
        val config = ConversationConfig(
            systemInstruction = Contents.of(set.system),
            tools = set.tools.map { tool(Declared(it.toString())) },
            automaticToolCalling = false,
        )
        return engine.createConversation(config).use { it.sendMessage(input) }
    }

    /** Runs every case, from its text or, with [wavDir], from the recording named after it. */
    fun evaluate(wavDir: File? = null) {
        var passed = 0
        var run = 0
        for (case in set.cases) {
            val wav = wavDir?.resolve("${case.id}.wav")
            if (wav != null && !wav.isFile) continue
            val input = if (wav == null) Contents.of(case.text) else Contents.of(Content.AudioFile(wav.absolutePath))
            val start = SystemClock.elapsedRealtime()
            val reply = ask(input)
            val ms = SystemClock.elapsedRealtime() - start
            val ok = matches(case, reply)
            run++
            if (ok) passed++
            log("${if (ok) "PASS" else "FAIL"} ${case.id} ${ms}ms ${describe(reply)}")
        }
        log("${if (wavDir == null) "text" else "audio"}: $passed/$run correct")
    }

    private fun matches(case: EvalSet.Case, reply: Message): Boolean {
        if (case.tool == null) return reply.toolCalls.isEmpty()
        val call = reply.toolCalls.singleOrNull() ?: return false
        if (call.name != case.tool) return false
        return case.args.keys().asSequence().all { key ->
            val want = case.args.get(key)
            val got = call.arguments[key]
            when {
                want is String -> got.toString().contains(want, ignoreCase = true)
                want is Number && got is Number -> want.toDouble() == got.toDouble()
                else -> want == got
            }
        }
    }

    fun describe(reply: Message): String =
        if (reply.toolCalls.isNotEmpty()) {
            reply.toolCalls.joinToString { "${it.name}${it.arguments}" }
        } else {
            reply.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }
        }

    override fun close() = engine.close()
}
