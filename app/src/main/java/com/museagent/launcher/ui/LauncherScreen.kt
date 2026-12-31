package com.museagent.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.museagent.launcher.service.AgentAccessibilityService
import com.museagent.launcher.system.AppManager
import com.museagent.launcher.ui.components.CharacterStage
import com.museagent.launcher.ui.theme.LiquidGlassBackground
import com.museagent.launcher.ui.theme.LiquidGlassCard
import com.museagent.launcher.ui.theme.MuseColors

@Composable
fun LauncherScreen(
    viewModel: LauncherViewModel,
    onCaptureCamera: () -> Unit,
    onPickCustomVideo: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val apps by viewModel.installedApps.collectAsState()
    val history by viewModel.chatHistory.collectAsState()
    val isThinking by viewModel.isThinking.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val pendingImage by viewModel.pendingCameraImageBase64.collectAsState()
    val amplitude by viewModel.visualizerController.amplitude.collectAsState()
    val isAccessibilityOn by AgentAccessibilityService.isConnected.collectAsState()
    val geminiLiveBg by AgentAccessibilityService.geminiLiveActive.collectAsState()

    var inputText by remember { mutableStateOf("") }
    var showApps by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    LiquidGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Liquid Glass Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassCard(cornerRadius = 18.dp, tintAlpha = 0.16f) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (isAccessibilityOn) MuseColors.MintGlow else MuseColors.CyanGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    geminiLiveBg -> "Gemini Live بالخلفية"
                                    isAccessibilityOn -> "Muse × Gemini جاهز"
                                    else -> "Muse × Gemini"
                                },
                                color = MuseColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidGlassCard(cornerRadius = 18.dp, tintAlpha = 0.16f) {
                            IconButton(
                                onClick = {
                                    viewModel.refreshInstalledApps()
                                    showApps = true
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.Apps, contentDescription = "التطبيقات", tint = MuseColors.TextPrimary)
                            }
                        }
                        LiquidGlassCard(cornerRadius = 18.dp, tintAlpha = 0.16f) {
                            IconButton(
                                onClick = { showSettings = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = "الإعدادات", tint = MuseColors.TextPrimary)
                            }
                        }
                    }
                }

                // Center Interactive Muse Character (tap -> Gemini Live)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CharacterStage(
                        characterMode = settings.characterMode,
                        customVideoUri = settings.customVideoUri,
                        landmarks = settings.landmarks,
                        audioAmplitude = amplitude,
                        isListening = isListening,
                        isThinking = isThinking,
                        onTapCharacter = { viewModel.triggerGeminiLiveSession() }
                    )
                    Text(
                        text = when {
                            isListening -> "أستمع إليك..."
                            isThinking -> "Gemini يفكر وينفذ..."
                            else -> "اضغط على الشخصية لبدء Gemini Live"
                        },
                        color = MuseColors.TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }

                // Bottom Gemini Response + Action Dock
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (statusBanner != null) {
                        LiquidGlassCard(cornerRadius = 16.dp, tintAlpha = 0.20f, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = statusBanner.orEmpty(),
                                color = MuseColors.CyanGlow,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Latest Conversation Card
                    LiquidGlassCard(
                        cornerRadius = 22.dp,
                        tintAlpha = 0.15f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 76.dp, max = 165.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(14.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            history.takeLast(3).forEach { turn ->
                                Text(
                                    text = if (turn.isUser) "أنت: ${turn.text}" else turn.text,
                                    color = if (turn.isUser) MuseColors.CyanGlow else MuseColors.TextPrimary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                            }
                            if (isThinking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MuseColors.CyanGlow,
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                    }

                    // Action Dock: Voice Chat, One-Tap Voice Task (Gemini Agent), Camera, Apps
                    LiquidGlassCard(cornerRadius = 24.dp, tintAlpha = 0.18f, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = inputText,
                                    onValueChange = { inputText = it },
                                    placeholder = {
                                        Text(
                                            text = if (pendingImage != null) "اسأل Gemini عن الصورة..." else "اسأل Gemini أو اكتب أمراً...",
                                            color = MuseColors.TextSecondary,
                                            fontSize = 13.sp
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = MuseColors.TextPrimary,
                                        unfocusedTextColor = MuseColors.TextPrimary,
                                        focusedBorderColor = MuseColors.CyanGlow,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.20f)
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val txt = inputText
                                        inputText = ""
                                        viewModel.sendChatPrompt(txt)
                                    }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "إرسال",
                                        tint = MuseColors.CyanGlow
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DockActionButton(
                                    icon = Icons.Rounded.Mic,
                                    label = "سؤال صوتي",
                                    tint = if (isListening) MuseColors.MintGlow else MuseColors.TextPrimary,
                                    onClick = { viewModel.startVoiceListening(VoiceListenTarget.CHAT) }
                                )
                                DockActionButton(
                                    icon = Icons.Rounded.Bolt,
                                    label = "تنفيذ مهمة",
                                    tint = MuseColors.CyanGlow,
                                    onClick = { viewModel.triggerJoyrideOrVoiceAgent() }
                                )
                                DockActionButton(
                                    icon = Icons.Rounded.CameraAlt,
                                    label = "كاميرا",
                                    tint = if (pendingImage != null) MuseColors.MintGlow else MuseColors.TextPrimary,
                                    onClick = onCaptureCamera
                                )
                                DockActionButton(
                                    icon = Icons.Rounded.Apps,
                                    label = "التطبيقات",
                                    tint = MuseColors.TextPrimary,
                                    onClick = {
                                        viewModel.refreshInstalledApps()
                                        showApps = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // App Drawer Overlay
            AnimatedVisibility(
                visible = showApps,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                AppDrawerSheet(
                    apps = apps,
                    onLaunchApp = { app ->
                        showApps = false
                        viewModel.appManager.launchApp(app)
                    },
                    onClose = { showApps = false }
                )
            }

            // Settings Overlay
            AnimatedVisibility(
                visible = showSettings,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                SettingsSheet(
                    currentSettings = settings,
                    isAccessibilityEnabled = isAccessibilityOn,
                    isDefaultLauncher = viewModel.appManager.isDefaultHomeLauncher(),
                    isGeminiInstalled = viewModel.appManager.isPackageInstalled(AppManager.GEMINI_PACKAGE),
                    isMuseInstalled = viewModel.appManager.isPackageInstalled(AppManager.MUSE_PACKAGE),
                    isJoyrideInstalled = viewModel.appManager.isPackageInstalled(AppManager.JOYRIDE_PACKAGE),
                    onSave = { viewModel.updateSettings(it) },
                    onPickCustomVideo = onPickCustomVideo,
                    onOpenAccessibilitySettings = { viewModel.appManager.openAccessibilitySettings() },
                    onOpenDefaultLauncherSettings = { viewModel.appManager.openHomeLauncherSettings() },
                    onRequestBatteryExemption = { viewModel.appManager.requestIgnoreBatteryOptimizations() },
                    onClose = { showSettings = false }
                )
            }
        }
    }
}

@Composable
private fun DockActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LiquidGlassCard(cornerRadius = 50.dp, tintAlpha = 0.14f) {
            IconButton(onClick = onClick, modifier = Modifier.size(42.dp)) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            text = label,
            color = MuseColors.TextSecondary,
            fontSize = 10.sp,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}
