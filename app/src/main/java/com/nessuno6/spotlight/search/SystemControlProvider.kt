package com.nessuno6.spotlight.search

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.nessuno6.spotlight.service.SpotlightAccessibilityService
import java.util.Locale
import kotlin.math.roundToInt

class SystemControlProvider(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    @Volatile
    private var torchEnabled: Boolean = false

    fun canWriteSettings(): Boolean = Settings.System.canWrite(context)

    fun currentBrightnessFraction(): Float {
        val raw = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(128)
        return (raw / 255f).coerceIn(0f, 1f)
    }

    fun isAutoBrightnessEnabled(): Boolean {
        val mode = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE)
        }.getOrDefault(Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        return mode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    }

    fun setBrightnessFraction(fraction: Float): Boolean {
        if (!canWriteSettings()) {
            openWriteSettingsPermission()
            return false
        }
        val clamped = fraction.coerceIn(0.01f, 1f)
        val value = (clamped * 255f).roundToInt().coerceIn(1, 255)
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value,
            )
            true
        }.getOrDefault(false)
    }

    fun toggleAutoBrightness(): Boolean {
        if (!canWriteSettings()) {
            openWriteSettingsPermission()
            return false
        }
        val next = if (isAutoBrightnessEnabled()) {
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        } else {
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }
        return runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, next)
            true
        }.getOrDefault(false)
    }

    fun currentMediaVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun setMediaVolumeFraction(fraction: Float): Boolean {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
        return runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            true
        }.getOrDefault(false)
    }

    fun toggleFlashlight(): Boolean {
        return runCatching {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            val next = !torchEnabled
            cameraManager.setTorchMode(cameraId, next)
            torchEnabled = next
            true
        }.getOrDefault(false)
    }

    fun openWriteSettingsPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun search(query: String): List<SpotlightResult.SystemControl> {
        val q = query.trim().lowercase(Locale.US)
        val results = mutableListOf<SpotlightResult.SystemControl>()
        val brightnessPct = (currentBrightnessFraction() * 100).roundToInt()
        val volumePct = (currentMediaVolumeFraction() * 100).roundToInt()
        val needsPerm = !canWriteSettings()

        if (q.isEmpty()) {
            // Show quick controls when Spotlight opens empty
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:brightness_slider",
                    title = "Brightness ($brightnessPct%)",
                    subtitle = if (needsPerm) "Tap to grant Modify System Settings permission" else "Drag slider or use Left / Right arrows",
                    kind = SystemActionKind.BRIGHTNESS_SLIDER,
                    sliderValue = currentBrightnessFraction(),
                    needsWriteSettings = needsPerm,
                    score = 920,
                ),
            )
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:volume_slider",
                    title = "Media Volume ($volumePct%)",
                    subtitle = "Drag slider or use Left / Right arrows",
                    kind = SystemActionKind.VOLUME_SLIDER,
                    sliderValue = currentMediaVolumeFraction(),
                    score = 910,
                ),
            )
            return results
        }

        // Direct brightness command: "brightness 45", "bright 80%", "dim", "max brightness"
        val brightNumMatch = Regex("""^(?:bright(?:ness)?|screen|br)\s+(\d{1,3})%?$""").matchEntire(q)
        if (brightNumMatch != null) {
            val pct = brightNumMatch.groupValues[1].toInt().coerceIn(1, 100)
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:brightness_set:$pct",
                    title = "Set Brightness to $pct%",
                    subtitle = if (needsPerm) "Requires Modify System Settings permission" else "Current: $brightnessPct%  •  Press Enter",
                    kind = SystemActionKind.BRIGHTNESS_SET,
                    targetPercent = pct,
                    needsWriteSettings = needsPerm,
                    score = 980,
                ),
            )
        } else if (q == "dim" || q == "low brightness") {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:brightness_set:15",
                    title = "Dim Screen (15%)",
                    subtitle = "Press Enter to lower brightness",
                    kind = SystemActionKind.BRIGHTNESS_SET,
                    targetPercent = 15,
                    needsWriteSettings = needsPerm,
                    score = 970,
                ),
            )
        } else if (q == "max brightness" || q == "full brightness") {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:brightness_set:100",
                    title = "Max Brightness (100%)",
                    subtitle = "Press Enter to set full brightness",
                    kind = SystemActionKind.BRIGHTNESS_SET,
                    targetPercent = 100,
                    needsWriteSettings = needsPerm,
                    score = 970,
                ),
            )
        }

        if (matchesAny(q, listOf("brightness", "bright", "screen", "dim", "light", "br"))) {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:brightness_slider",
                    title = "Brightness ($brightnessPct%)",
                    subtitle = if (needsPerm) "Tap to grant Modify System Settings permission" else "Type 'brightness 50' or adjust slider",
                    kind = SystemActionKind.BRIGHTNESS_SLIDER,
                    sliderValue = currentBrightnessFraction(),
                    needsWriteSettings = needsPerm,
                    score = 950,
                ),
            )
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:auto_brightness",
                    title = "Auto-Brightness",
                    subtitle = if (isAutoBrightnessEnabled()) "Currently On  •  Enter to turn off" else "Currently Off  •  Enter to turn on",
                    kind = SystemActionKind.AUTO_BRIGHTNESS_TOGGLE,
                    isToggleOn = isAutoBrightnessEnabled(),
                    needsWriteSettings = needsPerm,
                    score = 880,
                ),
            )
        }

        // Direct volume command: "volume 60", "vol 30%", "mute"
        val volNumMatch = Regex("""^(?:vol(?:ume)?|sound)\s+(\d{1,3})%?$""").matchEntire(q)
        if (volNumMatch != null) {
            val pct = volNumMatch.groupValues[1].toInt().coerceIn(0, 100)
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:volume_set:$pct",
                    title = "Set Media Volume to $pct%",
                    subtitle = "Current: $volumePct%  •  Press Enter",
                    kind = SystemActionKind.VOLUME_SET,
                    targetPercent = pct,
                    score = 980,
                ),
            )
        } else if (q == "mute" || q == "silent") {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:volume_set:0",
                    title = "Mute Media Volume (0%)",
                    subtitle = "Press Enter to mute media audio",
                    kind = SystemActionKind.VOLUME_SET,
                    targetPercent = 0,
                    score = 970,
                ),
            )
        }

        if (matchesAny(q, listOf("volume", "vol", "sound", "audio", "mute"))) {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:volume_slider",
                    title = "Media Volume ($volumePct%)",
                    subtitle = "Type 'volume 50' or adjust slider",
                    kind = SystemActionKind.VOLUME_SLIDER,
                    sliderValue = currentMediaVolumeFraction(),
                    score = 940,
                ),
            )
        }

        if (matchesAny(q, listOf("flashlight", "torch", "flash", "light"))) {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:flashlight",
                    title = "Flashlight",
                    subtitle = if (torchEnabled) "On  •  Enter to turn off" else "Off  •  Enter to turn on",
                    kind = SystemActionKind.FLASHLIGHT_TOGGLE,
                    isToggleOn = torchEnabled,
                    score = 930,
                ),
            )
        }

        if (matchesAny(q, listOf("wifi", "wi-fi", "internet", "network"))) {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:wifi",
                    title = "Wi-Fi",
                    subtitle = "Open Wi-Fi panel / settings",
                    kind = SystemActionKind.WIFI_SETTINGS,
                    score = 900,
                ),
            )
        }

        if (matchesAny(q, listOf("bluetooth", "bt", "headphones", "earbuds"))) {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:bluetooth",
                    title = "Bluetooth",
                    subtitle = "Open Bluetooth settings",
                    kind = SystemActionKind.BLUETOOTH_SETTINGS,
                    score = 900,
                ),
            )
        }

        if (matchesAny(q, listOf("dnd", "do not disturb", "focus", "quiet"))) {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:dnd",
                    title = "Do Not Disturb",
                    subtitle = "Open Do Not Disturb settings",
                    kind = SystemActionKind.DND_SETTINGS,
                    score = 890,
                ),
            )
        }

        if (matchesAny(q, listOf("lock", "sleep", "screen off"))) {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:lock",
                    title = "Lock Screen",
                    subtitle = "Lock device immediately",
                    kind = SystemActionKind.LOCK_SCREEN,
                    score = 910,
                ),
            )
        }

        if (matchesAny(q, listOf("screenshot", "capture", "snap"))) {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:screenshot",
                    title = "Take Screenshot",
                    subtitle = "Capture current screen",
                    kind = SystemActionKind.SCREENSHOT,
                    score = 910,
                ),
            )
        }

        if (matchesAny(q, listOf("display", "dark mode", "theme", "wallpaper"))) {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:display",
                    title = "Display Settings",
                    subtitle = "Dark mode, refresh rate, timeout",
                    kind = SystemActionKind.DISPLAY_SETTINGS,
                    score = 860,
                ),
            )
        }

        if (matchesAny(q, listOf("battery", "power", "charging"))) {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:battery",
                    title = "Battery Settings",
                    subtitle = "Battery usage and power saving",
                    kind = SystemActionKind.BATTERY_SETTINGS,
                    score = 860,
                ),
            )
        }

        if (matchesAny(q, listOf("settings", "preferences", "system"))) {
            results.add(
                SpotlightResult.SystemControl(
                    id = "sys:settings",
                    title = "Android Settings",
                    subtitle = "Open system settings",
                    kind = SystemActionKind.MAIN_SETTINGS,
                    score = 840,
                ),
            )
        }

        return results.sortedByDescending { it.score }
    }

    /** Returns true if Spotlight should dismiss after executing the action. */
    fun execute(item: SpotlightResult.SystemControl): Boolean {
        return when (item.kind) {
            SystemActionKind.BRIGHTNESS_SLIDER -> {
                if (!canWriteSettings()) openWriteSettingsPermission()
                false
            }
            SystemActionKind.BRIGHTNESS_SET -> {
                val pct = item.targetPercent ?: 50
                setBrightnessFraction(pct / 100f)
                true
            }
            SystemActionKind.AUTO_BRIGHTNESS_TOGGLE -> {
                toggleAutoBrightness()
                false
            }
            SystemActionKind.VOLUME_SLIDER -> false
            SystemActionKind.VOLUME_SET -> {
                val pct = item.targetPercent ?: 50
                setMediaVolumeFraction(pct / 100f)
                true
            }
            SystemActionKind.FLASHLIGHT_TOGGLE -> {
                toggleFlashlight()
                false
            }
            SystemActionKind.WIFI_SETTINGS -> {
                val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Settings.Panel.ACTION_INTERNET_CONNECTIVITY
                } else {
                    Settings.ACTION_WIFI_SETTINGS
                }
                openSettings(action)
                true
            }
            SystemActionKind.BLUETOOTH_SETTINGS -> {
                openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
                true
            }
            SystemActionKind.DND_SETTINGS -> {
                openSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                true
            }
            SystemActionKind.LOCK_SCREEN -> {
                SpotlightAccessibilityService.current()?.lockScreen()
                true
            }
            SystemActionKind.SCREENSHOT -> {
                SpotlightAccessibilityService.current()?.takeScreenshot()
                true
            }
            SystemActionKind.DISPLAY_SETTINGS -> {
                openSettings(Settings.ACTION_DISPLAY_SETTINGS)
                true
            }
            SystemActionKind.SOUND_SETTINGS -> {
                openSettings(Settings.ACTION_SOUND_SETTINGS)
                true
            }
            SystemActionKind.BATTERY_SETTINGS -> {
                openSettings(Intent.ACTION_POWER_USAGE_SUMMARY)
                true
            }
            SystemActionKind.MAIN_SETTINGS -> {
                openSettings(Settings.ACTION_SETTINGS)
                true
            }
        }
    }

    private fun openSettings(action: String) {
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(intent) }
    }

    private fun matchesAny(query: String, keywords: List<String>): Boolean {
        return keywords.any { kw -> kw.startsWith(query) || query.startsWith(kw) || kw.contains(query) }
    }
}
