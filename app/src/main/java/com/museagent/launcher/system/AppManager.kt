package com.museagent.launcher.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.provider.Settings

data class InstalledApp(
    val label: String,
    val packageName: String,
    val componentName: ComponentName,
    val icon: Drawable?
)

class AppManager(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val launcherApps: LauncherApps? =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps

    companion object {
        const val GEMINI_PACKAGE = "com.google.android.apps.bard"
        const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"
        const val MUSE_PACKAGE = "com.facebook.aura"
        const val JOYRIDE_PACKAGE = "inc.fun.joyride"
        const val HOME_ALIAS_CLASS = "com.museagent.launcher.HomeLauncherAlias"

        private val ARABIC_APP_ALIASES = mapOf(
            "واتساب" to listOf("whatsapp"),
            "يوتيوب" to listOf("youtube"),
            "تليجرام" to listOf("telegram"),
            "تيليجرام" to listOf("telegram"),
            "انستغرام" to listOf("instagram"),
            "انستا" to listOf("instagram"),
            "فيسبوك" to listOf("facebook"),
            "كروم" to listOf("chrome"),
            "الاعدادات" to listOf("settings", "الضبط"),
            "الإعدادات" to listOf("settings", "الضبط"),
            "الضبط" to listOf("settings", "الضبط"),
            "الكاميرا" to listOf("camera", "الكاميرا"),
            "المنبه" to listOf("clock", "الساعة"),
            "الساعة" to listOf("clock", "الساعة"),
            "المتصفح" to listOf("chrome", "browser", "internet"),
            "جيميني" to listOf("gemini", "bard"),
            "جيمناي" to listOf("gemini", "bard"),
            "جمناي" to listOf("gemini", "bard"),
            "ميوز" to listOf("muse", "aura")
        )
    }

    fun getInstalledApps(): List<InstalledApp> {
        val userHandle: UserHandle = Process.myUserHandle()
        val activities = launcherApps?.getActivityList(null, userHandle).orEmpty()
        if (activities.isNotEmpty()) {
            return activities
                .filter { it.applicationInfo.packageName != context.packageName }
                .map { info ->
                    InstalledApp(
                        label = info.label.toString(),
                        packageName = info.applicationInfo.packageName,
                        componentName = info.componentName,
                        icon = runCatching { info.getBadgedIcon(0) }.getOrNull()
                    )
                }
                .sortedBy { it.label.lowercase() }
        }

        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = packageManager.queryIntentActivities(intent, 0)
        return resolved
            .filter { it.activityInfo.packageName != context.packageName }
            .map { ri ->
                InstalledApp(
                    label = ri.loadLabel(packageManager).toString(),
                    packageName = ri.activityInfo.packageName,
                    componentName = ComponentName(ri.activityInfo.packageName, ri.activityInfo.name),
                    icon = runCatching { ri.loadIcon(packageManager) }.getOrNull()
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    fun launchApp(app: InstalledApp): Boolean {
        return try {
            val la = launcherApps
            if (la != null) {
                la.startMainActivity(app.componentName, Process.myUserHandle(), null, null)
                true
            } else {
                launchPackage(app.packageName)
            }
        } catch (_: Exception) {
            launchPackage(app.packageName)
        }
    }

    fun launchPackage(packageName: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchAppByNameOrPackage(query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return false

        if (trimmed.contains('.') && launchPackage(trimmed)) {
            return true
        }

        val apps = getInstalledApps()
        val searchTerms = mutableListOf(trimmed.lowercase())
        ARABIC_APP_ALIASES[trimmed.lowercase()]?.let { searchTerms.addAll(it) }

        val match = apps.firstOrNull { app ->
            val labelLower = app.label.lowercase()
            val pkgLower = app.packageName.lowercase()
            searchTerms.any { term -> labelLower == term || labelLower.contains(term) || pkgLower.contains(term) }
        } ?: return false

        return launchApp(match)
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }

    /**
     * Launches Gemini Live / Voice shortcut via LauncherApps (available when this app is the
     * active default Home launcher), falling back to opening the official Gemini app or Google
     * Voice Assistant intent.
     */
    fun launchGeminiLiveShortcut(): Boolean {
        val la = launcherApps
        if (la != null && la.hasShortcutHostPermission()) {
            val targetPackages = listOf(GEMINI_PACKAGE, GOOGLE_APP_PACKAGE)
            for (pkg in targetPackages) {
                try {
                    val query = LauncherApps.ShortcutQuery().apply {
                        setPackage(pkg)
                        setQueryFlags(
                            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                                LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                        )
                    }
                    val shortcuts: List<ShortcutInfo> =
                        la.getShortcuts(query, Process.myUserHandle()).orEmpty()
                    val liveShortcut = shortcuts.firstOrNull { s ->
                        val label = (s.shortLabel?.toString().orEmpty() + " " +
                            s.longLabel?.toString().orEmpty() + " " + s.id).lowercase()
                        label.contains("live") || label.contains("voice") ||
                            label.contains("talk") || label.contains("مباشر") || label.contains("صوت")
                    }
                    if (liveShortcut != null) {
                        la.startShortcut(liveShortcut, null, null)
                        return true
                    }
                } catch (_: Exception) {
                    // Try next fallback
                }
            }
        }

        if (launchPackage(GEMINI_PACKAGE)) return true

        val assistIntent = Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(assistIntent)
            true
        }.getOrDefault(false)
    }

    fun launchJoyride(): Boolean = launchPackage(JOYRIDE_PACKAGE)

    fun isDefaultHomeLauncher(): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun setHomeLauncherAliasEnabled(enabled: Boolean) {
        val component = ComponentName(context.packageName, HOME_ALIAS_CLASS)
        val newState = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        packageManager.setComponentEnabledSetting(component, newState, PackageManager.DONT_KILL_APP)
    }

    fun openHomeLauncherSettings() {
        val intent = Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun requestIgnoreBatteryOptimizations() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
