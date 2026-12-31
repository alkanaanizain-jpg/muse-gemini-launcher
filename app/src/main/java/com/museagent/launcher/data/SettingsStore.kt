package com.museagent.launcher.data

import android.content.Context

enum class CharacterMode(val displayName: String) {
    BUILT_IN_ORB("الشخصية التفاعلية المدمجة"),
    CUSTOM_VIDEO("فيديو شخصية مخصص (Muse Loop)")
}

data class CharacterLandmarks(
    val leftEyeX: Float = 0.43f,
    val leftEyeY: Float = 0.42f,
    val rightEyeX: Float = 0.57f,
    val rightEyeY: Float = 0.42f,
    val mouthX: Float = 0.50f,
    val mouthY: Float = 0.56f,
    val mouthWidthRatio: Float = 0.14f
)

data class LauncherSettings(
    val apiKey: String = "",
    val modelName: String = DEFAULT_GEMINI_MODEL,
    val characterMode: CharacterMode = CharacterMode.BUILT_IN_ORB,
    val customVideoUri: String = "",
    val landmarks: CharacterLandmarks = CharacterLandmarks(),
    val autoReturnGeminiLive: Boolean = true,
    val speakRepliesAloud: Boolean = true,
    val launcherAliasEnabled: Boolean = true
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("muse_launcher_prefs", Context.MODE_PRIVATE)

    fun load(): LauncherSettings {
        val charModeName = prefs.getString("character_mode", CharacterMode.BUILT_IN_ORB.name)
            ?: CharacterMode.BUILT_IN_ORB.name
        val charMode = runCatching { CharacterMode.valueOf(charModeName) }
            .getOrDefault(CharacterMode.BUILT_IN_ORB)

        val savedModel = prefs.getString("model_name", LauncherSettings.DEFAULT_GEMINI_MODEL)
            ?.takeIf { it.startsWith("gemini") }
            ?: LauncherSettings.DEFAULT_GEMINI_MODEL

        return LauncherSettings(
            apiKey = prefs.getString("api_key", "") ?: "",
            modelName = savedModel,
            characterMode = charMode,
            customVideoUri = prefs.getString("custom_video_uri", "") ?: "",
            landmarks = CharacterLandmarks(
                leftEyeX = prefs.getFloat("left_eye_x", 0.43f),
                leftEyeY = prefs.getFloat("left_eye_y", 0.42f),
                rightEyeX = prefs.getFloat("right_eye_x", 0.57f),
                rightEyeY = prefs.getFloat("right_eye_y", 0.42f),
                mouthX = prefs.getFloat("mouth_x", 0.50f),
                mouthY = prefs.getFloat("mouth_y", 0.56f),
                mouthWidthRatio = prefs.getFloat("mouth_w", 0.14f)
            ),
            autoReturnGeminiLive = prefs.getBoolean("auto_return_gemini_live", true),
            speakRepliesAloud = prefs.getBoolean("speak_replies", true),
            launcherAliasEnabled = prefs.getBoolean("launcher_alias_enabled", true)
        )
    }

    fun save(settings: LauncherSettings) {
        prefs.edit()
            .putString("api_key", settings.apiKey.trim())
            .putString(
                "model_name",
                settings.modelName.trim().ifEmpty { LauncherSettings.DEFAULT_GEMINI_MODEL }
            )
            .putString("character_mode", settings.characterMode.name)
            .putString("custom_video_uri", settings.customVideoUri)
            .putFloat("left_eye_x", settings.landmarks.leftEyeX)
            .putFloat("left_eye_y", settings.landmarks.leftEyeY)
            .putFloat("right_eye_x", settings.landmarks.rightEyeX)
            .putFloat("right_eye_y", settings.landmarks.rightEyeY)
            .putFloat("mouth_x", settings.landmarks.mouthX)
            .putFloat("mouth_y", settings.landmarks.mouthY)
            .putFloat("mouth_w", settings.landmarks.mouthWidthRatio)
            .putBoolean("auto_return_gemini_live", settings.autoReturnGeminiLive)
            .putBoolean("speak_replies", settings.speakRepliesAloud)
            .putBoolean("launcher_alias_enabled", settings.launcherAliasEnabled)
            .apply()
    }
}
