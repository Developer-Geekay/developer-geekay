package dev.focusos.agent

import android.content.res.AssetManager
import org.json.JSONObject

/** The shared command set from eval/commands.json. */
class EvalSet(val system: String, val tools: List<JSONObject>, val cases: List<Case>) {
    class Case(val id: String, val text: String, val tool: String?, val args: JSONObject)

    companion object {
        fun load(assets: AssetManager): EvalSet {
            val root = JSONObject(assets.open("commands.json").bufferedReader().use { it.readText() })
            val tools = root.getJSONArray("tools")
            val cases = root.getJSONArray("cases")
            return EvalSet(
                root.getString("system"),
                List(tools.length()) { tools.getJSONObject(it) },
                List(cases.length()) {
                    val c = cases.getJSONObject(it)
                    Case(
                        c.getString("id"), c.getString("text"),
                        if (c.isNull("tool")) null else c.getString("tool"), c.getJSONObject("args"),
                    )
                },
            )
        }
    }
}
