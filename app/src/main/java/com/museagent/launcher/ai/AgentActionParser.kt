package com.museagent.launcher.ai

import org.json.JSONObject

sealed class AgentAction {
    data class OpenApp(val appNameOrPackage: String) : AgentAction()
    data class TapText(val targetText: String) : AgentAction()
    data class InputText(val targetHintOrId: String, val text: String) : AgentAction()
    data object ScrollDown : AgentAction()
    data object ScrollUp : AgentAction()
    data object GoBack : AgentAction()
    data object GoHome : AgentAction()
    data class WaitMs(val millis: Long) : AgentAction()
    data object Done : AgentAction()
}

data class AgentPlan(
    val reply: String,
    val actions: List<AgentAction>
)

object AgentActionParser {

    fun parsePlan(rawText: String): AgentPlan {
        val cleaned = extractJsonObject(rawText)
        return try {
            val root = JSONObject(cleaned)
            val reply = root.optString("reply", "").ifBlank { "تم فهم الأمر." }
            val actionsArray = root.optJSONArray("actions")
            val parsed = mutableListOf<AgentAction>()
            if (actionsArray != null) {
                for (i in 0 until actionsArray.length()) {
                    val item = actionsArray.optJSONObject(i) ?: continue
                    val type = item.optString("type", "").lowercase().trim()
                    when (type) {
                        "open_app" -> {
                            val target = item.optString("target", "").trim()
                            if (target.isNotEmpty()) parsed.add(AgentAction.OpenApp(target))
                        }
                        "tap_text" -> {
                            val target = item.optString("target", "").trim()
                            if (target.isNotEmpty()) parsed.add(AgentAction.TapText(target))
                        }
                        "input_text" -> {
                            val target = item.optString("target", "").trim()
                            val text = item.optString("text", "")
                            if (text.isNotEmpty()) parsed.add(AgentAction.InputText(target, text))
                        }
                        "scroll_down" -> parsed.add(AgentAction.ScrollDown)
                        "scroll_up" -> parsed.add(AgentAction.ScrollUp)
                        "back" -> parsed.add(AgentAction.GoBack)
                        "home" -> parsed.add(AgentAction.GoHome)
                        "wait" -> parsed.add(AgentAction.WaitMs(item.optLong("ms", 800L).coerceIn(100L, 5000L)))
                        "done" -> parsed.add(AgentAction.Done)
                    }
                }
            }
            AgentPlan(reply = reply, actions = parsed)
        } catch (_: Exception) {
            AgentPlan(reply = rawText.trim().ifEmpty { "لم أتمكن من قراءة الخطة." }, actions = emptyList())
        }
    }

    internal fun extractJsonObject(text: String): String {
        var trimmed = text.trim()
        if (trimmed.startsWith("```")) {
            val firstNewline = trimmed.indexOf('\n')
            if (firstNewline != -1) {
                trimmed = trimmed.substring(firstNewline + 1)
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length - 3)
            }
            trimmed = trimmed.trim()
        }
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start != -1 && end > start) {
            trimmed.substring(start, end + 1)
        } else {
            trimmed
        }
    }

    /**
     * Offline fallback parser for direct commands (e.g., opening apps or going home)
     * when no API key is configured or offline.
     */
    fun parseOfflineCommand(command: String): AgentPlan? {
        val normalized = command.trim()
        val openPrefixes = listOf("افتح ", "شغل ", "شغلي ", "open ", "launch ")
        for (prefix in openPrefixes) {
            if (normalized.startsWith(prefix, ignoreCase = true)) {
                val appTarget = normalized.substring(prefix.length).trim()
                if (appTarget.isNotEmpty()) {
                    return AgentPlan(
                        reply = "حاضر، جاري فتح $appTarget.",
                        actions = listOf(AgentAction.OpenApp(appTarget))
                    )
                }
            }
        }
        if (normalized.contains("ارجع للرئيسية") || normalized.equals("home", ignoreCase = true)) {
            return AgentPlan("جاري الرجوع للشاشة الرئيسية.", listOf(AgentAction.GoHome))
        }
        if (normalized.contains("رجوع") || normalized.equals("back", ignoreCase = true)) {
            return AgentPlan("تم الرجوع خطوة للخلف.", listOf(AgentAction.GoBack))
        }
        return null
    }
}
