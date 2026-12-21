package com.nessuno6.spotlight.data

import android.content.Context
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ShortcutPreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val keyCode: Int,
    val requireMeta: Boolean = false,
    val requireAlt: Boolean = false,
    val requireCtrl: Boolean = false,
) {
    CMD_O(
        id = "cmd_o",
        label = "Cmd + O",
        subtitle = "Meta / Command + O (default)",
        keyCode = KeyEvent.KEYCODE_O,
        requireMeta = true,
    ),
    CMD_SPACE(
        id = "cmd_space",
        label = "Cmd + Space",
        subtitle = "Meta / Command + Space",
        keyCode = KeyEvent.KEYCODE_SPACE,
        requireMeta = true,
    ),
    ALT_SPACE(
        id = "alt_space",
        label = "Alt + Space",
        subtitle = "Option / Alt + Space",
        keyCode = KeyEvent.KEYCODE_SPACE,
        requireAlt = true,
    ),
    CTRL_SPACE(
        id = "ctrl_space",
        label = "Ctrl + Space",
        subtitle = "Control + Space",
        keyCode = KeyEvent.KEYCODE_SPACE,
        requireCtrl = true,
    ),
    CMD_K(
        id = "cmd_k",
        label = "Cmd + K",
        subtitle = "Meta / Command + K",
        keyCode = KeyEvent.KEYCODE_K,
        requireMeta = true,
    );

    fun matches(event: KeyEvent): Boolean {
        if (event.keyCode != keyCode) return false
        val metaOk = !requireMeta || event.isMetaPressed
        val altOk = !requireAlt || event.isAltPressed
        val ctrlOk = !requireCtrl || event.isCtrlPressed
        return metaOk && altOk && ctrlOk
    }

    companion object {
        fun fromId(id: String?): ShortcutPreset = entries.firstOrNull { it.id == id } ?: CMD_O
    }
}

data class SpotlightSettings(
    val shortcut: ShortcutPreset = ShortcutPreset.CMD_O,
    val searchApps: Boolean = true,
    val searchContacts: Boolean = true,
    val searchFiles: Boolean = true,
    val searchCalculator: Boolean = true,
    val searchSystemControls: Boolean = true,
    val searchSystemIntelligence: Boolean = true,
    val lastUpdateCheckMs: Long = 0L,
)

class SpotlightPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<SpotlightSettings> = _settings.asStateFlow()

    private fun load(): SpotlightSettings = SpotlightSettings(
        shortcut = ShortcutPreset.fromId(prefs.getString(KEY_SHORTCUT, ShortcutPreset.CMD_O.id)),
        searchApps = prefs.getBoolean(KEY_APPS, true),
        searchContacts = prefs.getBoolean(KEY_CONTACTS, true),
        searchFiles = prefs.getBoolean(KEY_FILES, true),
        searchCalculator = prefs.getBoolean(KEY_CALC, true),
        searchSystemControls = prefs.getBoolean(KEY_SYSTEM, true),
        searchSystemIntelligence = prefs.getBoolean(KEY_INTELLIGENCE, true),
        lastUpdateCheckMs = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L),
    )

    fun setShortcut(preset: ShortcutPreset) {
        prefs.edit().putString(KEY_SHORTCUT, preset.id).apply()
        _settings.value = _settings.value.copy(shortcut = preset)
    }

    fun setSearchApps(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APPS, enabled).apply()
        _settings.value = _settings.value.copy(searchApps = enabled)
    }

    fun setSearchContacts(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CONTACTS, enabled).apply()
        _settings.value = _settings.value.copy(searchContacts = enabled)
    }

    fun setSearchFiles(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FILES, enabled).apply()
        _settings.value = _settings.value.copy(searchFiles = enabled)
    }

    fun setSearchCalculator(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CALC, enabled).apply()
        _settings.value = _settings.value.copy(searchCalculator = enabled)
    }

    fun setSearchSystemControls(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SYSTEM, enabled).apply()
        _settings.value = _settings.value.copy(searchSystemControls = enabled)
    }

    fun setSearchSystemIntelligence(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_INTELLIGENCE, enabled).apply()
        _settings.value = _settings.value.copy(searchSystemIntelligence = enabled)
    }

    fun setLastUpdateCheckMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, timestampMs).apply()
        _settings.value = _settings.value.copy(lastUpdateCheckMs = timestampMs)
    }

    companion object {
        private const val PREFS_NAME = "spotlight_prefs"
        private const val KEY_SHORTCUT = "shortcut_preset"
        private const val KEY_APPS = "provider_apps"
        private const val KEY_CONTACTS = "provider_contacts"
        private const val KEY_FILES = "provider_files"
        private const val KEY_CALC = "provider_calc"
        private const val KEY_SYSTEM = "provider_system"
        private const val KEY_INTELLIGENCE = "provider_intelligence"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check_ms"
    }
}
