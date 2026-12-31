package com.museagent.launcher.ui

import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.museagent.launcher.ai.AiClient
import com.museagent.launcher.ai.ChatTurn
import com.museagent.launcher.audio.AudioVisualizerController
import com.museagent.launcher.data.LauncherSettings
import com.museagent.launcher.data.SettingsStore
import com.museagent.launcher.service.AgentAccessibilityService
import com.museagent.launcher.system.AppManager
import com.museagent.launcher.system.InstalledApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

enum class VoiceListenTarget {
    CHAT,
    PHONE_AUTOMATION
}

class LauncherViewModel(application: Application) : AndroidViewModel(application), TextToSpeech.OnInitListener {

    private val settingsStore = SettingsStore(application)
    private val aiClient = AiClient()
    val appManager = AppManager(application)
    val visualizerController = AudioVisualizerController(application)

    private val _settings = MutableStateFlow(settingsStore.load())
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _chatHistory = MutableStateFlow(
        listOf(
            ChatTurn(
                isUser = false,
                text = "أهلاً بك في Muse AI! اضغط على الشخصية لبدء محادثة Gemini Live الصوتية، أو اكتب سؤالك لـ Gemini، أو استخدم الكاميرا أو زر الأوامر الصوتية."
            )
        )
    )
    val chatHistory: StateFlow<List<ChatTurn>> = _chatHistory.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _listenTarget = MutableStateFlow(VoiceListenTarget.CHAT)
    val listenTarget: StateFlow<VoiceListenTarget> = _listenTarget.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingCameraImageBase64 = MutableStateFlow<String?>(null)
    val pendingCameraImageBase64: StateFlow<String?> = _pendingCameraImageBase64.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null

    init {
        tts = TextToSpeech(application, this)
        refreshInstalledApps()
        visualizerController.start()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale("ar"))
            ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            if (!ttsReady) {
                tts?.setLanguage(Locale.US)
                ttsReady = true
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    visualizerController.setTtsSpeaking(true, viewModelScope)
                }

                override fun onDone(utteranceId: String?) {
                    visualizerController.setTtsSpeaking(false, viewModelScope)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    visualizerController.setTtsSpeaking(false, viewModelScope)
                }
            })
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = appManager.getInstalledApps()
            _installedApps.value = apps
        }
    }

    fun onPermissionsGranted() {
        visualizerController.start()
    }

    fun updateSettings(newSettings: LauncherSettings) {
        settingsStore.save(newSettings)
        _settings.value = newSettings
        appManager.setHomeLauncherAliasEnabled(newSettings.launcherAliasEnabled)
    }

    fun setCameraImage(base64Jpeg: String?) {
        _pendingCameraImageBase64.value = base64Jpeg
        if (base64Jpeg != null) {
            _statusBanner.value = "تم التقاط الصورة! اكتب سؤالك أو اضغط إرسال ليتعرف عليها Gemini."
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun sendChatPrompt(rawInput: String) {
        val image = _pendingCameraImageBase64.value
        val prompt = rawInput.trim().ifEmpty {
            if (image != null) "ماذا ترى في هذه الصورة؟ اشرح لي باختصار." else return
        }
        _pendingCameraImageBase64.value = null
        _chatHistory.value = _chatHistory.value + ChatTurn(isUser = true, text = prompt, hasImage = image != null)
        _isThinking.value = true

        viewModelScope.launch {
            val result = aiClient.chat(_settings.value, prompt, _chatHistory.value, image)
            _isThinking.value = false
            result.onSuccess { reply ->
                _chatHistory.value = _chatHistory.value + ChatTurn(isUser = false, text = reply)
                if (_settings.value.speakRepliesAloud) {
                    speakText(reply)
                }
            }.onFailure { err ->
                val msg = err.message ?: "تعذر الاتصال بـ Gemini."
                _chatHistory.value = _chatHistory.value + ChatTurn(isUser = false, text = msg)
            }
        }
    }

    fun runPhoneAutomation(command: String) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return

        _chatHistory.value = _chatHistory.value + ChatTurn(isUser = true, text = "أمر للجهاز: $trimmed")
        _isThinking.value = true

        viewModelScope.launch {
            val appNames = _installedApps.value.map { it.label }
            val service = AgentAccessibilityService.instance
            val screenSummary = service?.captureScreenSummary() ?: "خدمة الوصول غير مفعّلة."
            val planResult = aiClient.planPhoneAutomation(_settings.value, trimmed, appNames, screenSummary)
            _isThinking.value = false

            planResult.onSuccess { plan ->
                val execSummary = if (plan.actions.isEmpty()) {
                    ""
                } else if (service != null) {
                    withContext(Dispatchers.Main) {
                        service.executeActions(plan.actions, appManager)
                    }
                } else {
                    val openAction = plan.actions.filterIsInstance<com.museagent.launcher.ai.AgentAction.OpenApp>().firstOrNull()
                    if (openAction != null && appManager.launchAppByNameOrPackage(openAction.appNameOrPackage)) {
                        "تم فتح ${openAction.appNameOrPackage} (فعّل AccessibilityService للتحكم الكامل داخل التطبيقات)"
                    } else {
                        "يرجى تفعيل خدمة الوصول (Accessibility) من الإعدادات لتنفيذ النقرات تلقائياً."
                    }
                }
                val finalMsg = listOf(plan.reply, execSummary).filter { it.isNotBlank() }.joinToString("\n")
                _chatHistory.value = _chatHistory.value + ChatTurn(isUser = false, text = finalMsg)
                if (_settings.value.speakRepliesAloud) {
                    speakText(plan.reply)
                }
            }.onFailure { err ->
                _chatHistory.value = _chatHistory.value + ChatTurn(
                    isUser = false,
                    text = err.message ?: "تعذر تنفيذ الأمر."
                )
            }
        }
    }

    fun triggerGeminiLiveSession() {
        val geminiInstalled = appManager.isPackageInstalled(AppManager.GEMINI_PACKAGE) ||
            appManager.isPackageInstalled(AppManager.GOOGLE_APP_PACKAGE)
        if (!geminiInstalled) {
            _statusBanner.value = "تطبيق Gemini الرسمي غير مثبت — يمكنك التحدث مباشرة عبر Gemini API من هنا."
            startVoiceListening(VoiceListenTarget.CHAT)
            return
        }

        val accessibilityOn = AgentAccessibilityService.instance != null
        if (_settings.value.autoReturnGeminiLive && accessibilityOn) {
            AgentAccessibilityService.armGeminiLiveWatch(autoReturn = true)
            _statusBanner.value = "جاري تشغيل محادثة Gemini Live والعودة لواجهة Muse..."
        } else {
            _statusBanner.value = if (!accessibilityOn) {
                "تم فتح Gemini. فعّل AccessibilityService من الإعدادات للعودة التلقائية لواجهة Muse."
            } else {
                "تم فتح Gemini Live."
            }
        }
        val launched = appManager.launchGeminiLiveShortcut()
        if (!launched) {
            _statusBanner.value = "تعذر فتح تطبيق Gemini، تم التحويل للاستماع الصوتي المباشر."
            startVoiceListening(VoiceListenTarget.CHAT)
        }
    }

    fun triggerJoyrideOrVoiceAgent() {
        if (appManager.isPackageInstalled(AppManager.JOYRIDE_PACKAGE)) {
            val launched = appManager.launchJoyride()
            if (launched) {
                _statusBanner.value = "تم تشغيل Joyride."
                return
            }
        }
        startVoiceListening(VoiceListenTarget.PHONE_AUTOMATION)
    }

    fun startVoiceListening(target: VoiceListenTarget) {
        val ctx = getApplication<Application>()
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            _statusBanner.value = "التعرف على الصوت غير متاح على هذا الجهاز. يمكنك الكتابة مباشرة."
            return
        }
        _listenTarget.value = target
        stopVoiceListening()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(ctx)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
                _statusBanner.value = if (target == VoiceListenTarget.PHONE_AUTOMATION) {
                    "تحدث بأمر للجهاز (مثال: افتح يوتيوب)..."
                } else {
                    "تحدث مع Gemini الآن..."
                }
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                _isListening.value = false
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _statusBanner.value = "لم ألتقط الصوت بوضوح، حاول مرة أخرى."
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!spoken.isNullOrEmpty()) {
                    _statusBanner.value = null
                    when (target) {
                        VoiceListenTarget.CHAT -> sendChatPrompt(spoken)
                        VoiceListenTarget.PHONE_AUTOMATION -> runPhoneAutomation(spoken)
                    }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-IQ")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        runCatching {
            recognizer.startListening(intent)
        }.onFailure {
            _isListening.value = false
            _statusBanner.value = "تعذر تشغيل الميكروفون."
        }
    }

    fun stopVoiceListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        _isListening.value = false
    }

    private fun speakText(text: String) {
        if (!ttsReady) return
        tts?.speak(text.take(450), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    override fun onCleared() {
        super.onCleared()
        stopVoiceListening()
        visualizerController.release()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
    }
}
