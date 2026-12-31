package com.museagent.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.museagent.launcher.data.CharacterMode
import com.museagent.launcher.data.LauncherSettings
import com.museagent.launcher.ui.theme.LiquidGlassCard
import com.museagent.launcher.ui.theme.MuseColors

@Composable
fun SettingsSheet(
    currentSettings: LauncherSettings,
    isAccessibilityEnabled: Boolean,
    isDefaultLauncher: Boolean,
    isGeminiInstalled: Boolean,
    isMuseInstalled: Boolean,
    isJoyrideInstalled: Boolean,
    onSave: (LauncherSettings) -> Unit,
    onPickCustomVideo: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenDefaultLauncherSettings: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember(currentSettings) { mutableStateOf(currentSettings) }
    val presetModels = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash")

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.9f)
            .padding(12.dp),
        cornerRadius = 28.dp,
        tintAlpha = 0.24f
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "إعدادات Muse × Gemini",
                    color = MuseColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = MuseColors.TextPrimary)
                }
            }

            // 1. Launcher Mode vs Standalone App
            Text("وضع التشغيل (لانچر أو تطبيق مستقل)", color = MuseColors.CyanGlow, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (draft.launcherAliasEnabled) "مفعّل كخيار لانچر أساسي" else "وضع التطبيق المستقل فقط",
                    color = MuseColors.TextPrimary,
                    fontSize = 13.sp
                )
                Switch(
                    checked = draft.launcherAliasEnabled,
                    onCheckedChange = { draft = draft.copy(launcherAliasEnabled = it) }
                )
            }
            OutlinedButton(
                onClick = onOpenDefaultLauncherSettings,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isDefaultLauncher) "اللانچر الحالي هو الأساسي (تغيير من النظام)" else "تعيين كلانچر أساسي من إعدادات النظام",
                    color = MuseColors.TextPrimary
                )
            }

            // 2. System Permissions for Android 9 / Galaxy S8+
            Text("صلاحيات الوكيل (Galaxy S8+ / Android 9)", color = MuseColors.CyanGlow, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onOpenAccessibilitySettings,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isAccessibilityEnabled) "Accessibility ✅" else "تفعيل Accessibility",
                        color = if (isAccessibilityEnabled) MuseColors.MintGlow else MuseColors.TextPrimary,
                        fontSize = 12.sp
                    )
                }
                OutlinedButton(
                    onClick = onRequestBatteryExemption,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("استثناء البطارية (S8+)", color = MuseColors.TextPrimary, fontSize = 12.sp)
                }
            }

            // 3. Gemini API Configuration
            Text("إعدادات Gemini (المحادثة + الكاميرا + التحكم)", color = MuseColors.CyanGlow, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = draft.apiKey,
                onValueChange = { draft = draft.copy(apiKey = it) },
                label = { Text("مفتاح Gemini API Key", color = MuseColors.TextSecondary) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MuseColors.TextPrimary,
                    unfocusedTextColor = MuseColors.TextPrimary,
                    focusedBorderColor = MuseColors.CyanGlow,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presetModels.forEach { preset ->
                    FilterChip(
                        selected = draft.modelName == preset,
                        onClick = { draft = draft.copy(modelName = preset) },
                        label = { Text(preset.removePrefix("gemini-"), fontSize = 11.sp) }
                    )
                }
            }
            OutlinedTextField(
                value = draft.modelName,
                onValueChange = { draft = draft.copy(modelName = it) },
                label = { Text("اسم موديل Gemini", color = MuseColors.TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MuseColors.TextPrimary,
                    unfocusedTextColor = MuseColors.TextPrimary,
                    focusedBorderColor = MuseColors.CyanGlow,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // 4. Muse Character & Custom Video Loop
            Text("شخصية Muse المتحركة", color = MuseColors.CyanGlow, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CharacterMode.entries.forEach { mode ->
                    FilterChip(
                        selected = draft.characterMode == mode,
                        onClick = { draft = draft.copy(characterMode = mode) },
                        label = { Text(mode.displayName, fontSize = 11.sp) }
                    )
                }
            }
            if (draft.characterMode == CharacterMode.CUSTOM_VIDEO) {
                OutlinedButton(onClick = onPickCustomVideo, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (draft.customVideoUri.isBlank()) "اختيار فيديو MP4 مقصوص لشخصية Muse" else "تغيير فيديو الشخصية ✅",
                        color = MuseColors.TextPrimary
                    )
                }
                Text(
                    text = "ضبط موضع الفم التفاعلي على الفيديو (Y): ${(draft.landmarks.mouthY * 100).toInt()}%",
                    color = MuseColors.TextSecondary,
                    fontSize = 12.sp
                )
                Slider(
                    value = draft.landmarks.mouthY,
                    onValueChange = { y ->
                        draft = draft.copy(landmarks = draft.landmarks.copy(mouthY = y))
                    },
                    valueRange = 0.30f..0.80f
                )
            }

            // 5. Gemini Live & Voice Options
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("عودة تلقائية لواجهة Muse بعد تشغيل Gemini Live", color = MuseColors.TextPrimary, fontSize = 13.sp)
                Switch(
                    checked = draft.autoReturnGeminiLive,
                    onCheckedChange = { draft = draft.copy(autoReturnGeminiLive = it) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("قراءة ردود Gemini صوتياً", color = MuseColors.TextPrimary, fontSize = 13.sp)
                Switch(
                    checked = draft.speakRepliesAloud,
                    onCheckedChange = { draft = draft.copy(speakRepliesAloud = it) }
                )
            }

            Text(
                text = "التطبيقات على جهازك: Gemini (${if (isGeminiInstalled) "مثبت ✅" else "غير مثبت"}) • Muse (${if (isMuseInstalled) "مثبت ✅" else "الوضع المدمج ✅"}) • Joyride (${if (isJoyrideInstalled) "مثبت ✅" else "البديل المدمج ✅"})",
                color = MuseColors.TextSecondary,
                fontSize = 11.sp
            )

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    onSave(draft)
                    onClose()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MuseColors.VioletGlow),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("حفظ الإعدادات", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
