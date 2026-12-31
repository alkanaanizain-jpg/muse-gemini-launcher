package com.museagent.launcher.ai

import com.museagent.launcher.data.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ChatTurn(
    val isUser: Boolean,
    val text: String,
    val hasImage: Boolean = false
)

class AiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun chat(
        settings: LauncherSettings,
        userPrompt: String,
        history: List<ChatTurn>,
        imageBase64Jpeg: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        if (settings.apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("يرجى إضافة مفتاح Gemini API في الإعدادات لتفعيل الدردشة وتحليل الكاميرا.")
            )
        }
        val systemPrompt = """
            أنت وكيل ذكاء اصطناعي شخصي (Gemini) داخل لانچر أندرويد بنمط Muse على هاتف Galaxy S8+.
            أجب باختصار، بوضوح، وبأسلوب ودود باللغة العربية (أو لغة المستخدم).
            إذا أرفق المستخدم صورة من الكاميرا، حلّل ما فيها بدقة واذكر التفاصيل المفيدة.
        """.trimIndent()

        runCatching {
            callGemini(settings, systemPrompt, userPrompt, history, imageBase64Jpeg)
        }
    }

    suspend fun planPhoneAutomation(
        settings: LauncherSettings,
        userCommand: String,
        installedAppNames: List<String>,
        currentScreenTree: String
    ): Result<AgentPlan> = withContext(Dispatchers.IO) {
        val offline = AgentActionParser.parseOfflineCommand(userCommand)
        if (settings.apiKey.isBlank()) {
            return@withContext if (offline != null) {
                Result.success(offline)
            } else {
                Result.failure(
                    IllegalStateException("مطلوب مفتاح Gemini API لتخطيط المهام المعقدة، أو استخدم أمراً مباشراً مثل: افتح واتساب.")
                )
            }
        }

        val appsSample = installedAppNames.take(60).joinToString(", ")
        val systemPrompt = """
            أنت وكيل تحكم بهاتف أندرويد (Android 9) يعمل عبر Gemini. مهمتك تحويل طلب المستخدم إلى خطوات JSON قابلة للتنفيذ.
            أعد JSON فقط بهذا الشكل بدون أي نص خارجي:
            {
              "reply": "جملة قصيرة للمستخدم بالعربية",
              "actions": [
                {"type": "open_app", "target": "اسم التطبيق أو الحزمة"},
                {"type": "wait", "ms": 1200},
                {"type": "tap_text", "target": "نص الزر الظاهر على الشاشة"},
                {"type": "input_text", "target": "تلميح الحقل", "text": "النص المطلوب كتابته"},
                {"type": "scroll_down"},
                {"type": "scroll_up"},
                {"type": "back"},
                {"type": "home"},
                {"type": "done"}
              ]
            }
            التطبيقات المثبتة المتاحة: [$appsSample]
            عناصر الشاشة الحالية:
            $currentScreenTree
        """.trimIndent()

        runCatching {
            val raw = callGemini(settings, systemPrompt, userCommand, emptyList(), null)
            AgentActionParser.parsePlan(raw)
        }
    }

    private fun callGemini(
        settings: LauncherSettings,
        systemPrompt: String,
        userPrompt: String,
        history: List<ChatTurn>,
        imageBase64Jpeg: String?
    ): String {
        val model = settings.modelName.ifBlank { LauncherSettings.DEFAULT_GEMINI_MODEL }
        val contents = JSONArray().apply {
            history.takeLast(6).forEach { turn ->
                put(
                    JSONObject()
                        .put("role", if (turn.isUser) "user" else "model")
                        .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                )
            }
            val currentParts = JSONArray().apply {
                put(JSONObject().put("text", userPrompt))
                if (imageBase64Jpeg != null) {
                    put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", "image/jpeg")
                                .put("data", imageBase64Jpeg)
                        )
                    )
                }
            }
            put(JSONObject().put("role", "user").put("parts", currentParts))
        }

        val payload = JSONObject()
            .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            .put("contents", contents)

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${settings.apiKey}"
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("خطأ Gemini (${resp.code}): ${extractErrorMessage(bodyStr)}")
            }
            val json = JSONObject(bodyStr)
            return json.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")
                .trim()
        }
    }

    private fun extractErrorMessage(body: String): String {
        return try {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty().ifBlank { body.take(180) }
        } catch (_: Exception) {
            body.take(180)
        }
    }
}
