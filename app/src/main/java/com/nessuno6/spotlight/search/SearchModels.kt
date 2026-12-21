package com.nessuno6.spotlight.search

import android.graphics.drawable.Drawable
import android.net.Uri

enum class ResultCategory(val title: String, val order: Int) {
    CALCULATOR("Calculator", 0),
    SYSTEM("System Controls", 1),
    APPS("Apps", 2),
    CONTACTS("Contacts", 3),
    FILES("Files", 4),
    WEB("Web", 5),
}

enum class SystemActionKind {
    BRIGHTNESS_SLIDER,
    BRIGHTNESS_SET,
    AUTO_BRIGHTNESS_TOGGLE,
    VOLUME_SLIDER,
    VOLUME_SET,
    FLASHLIGHT_TOGGLE,
    WIFI_SETTINGS,
    BLUETOOTH_SETTINGS,
    DND_SETTINGS,
    LOCK_SCREEN,
    SCREENSHOT,
    DISPLAY_SETTINGS,
    SOUND_SETTINGS,
    BATTERY_SETTINGS,
    MAIN_SETTINGS,
}

sealed class SpotlightResult {
    abstract val id: String
    abstract val title: String
    abstract val subtitle: String
    abstract val category: ResultCategory
    abstract val score: Int

    data class Calculator(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        val expression: String,
        val copyValue: String,
        override val score: Int = 1000,
    ) : SpotlightResult() {
        override val category: ResultCategory = ResultCategory.CALCULATOR
    }

    data class SystemControl(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        val kind: SystemActionKind,
        val sliderValue: Float? = null, // 0f..1f for brightness/volume sliders
        val targetPercent: Int? = null, // direct value for "brightness 40"
        val isToggleOn: Boolean? = null,
        val needsWriteSettings: Boolean = false,
        override val score: Int = 900,
    ) : SpotlightResult() {
        override val category: ResultCategory = ResultCategory.SYSTEM
    }

    data class App(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        val packageName: String,
        val activityName: String,
        val icon: Drawable?,
        override val score: Int,
    ) : SpotlightResult() {
        override val category: ResultCategory = ResultCategory.APPS
    }

    data class Contact(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        val phoneNumber: String,
        val lookupUri: Uri,
        override val score: Int,
    ) : SpotlightResult() {
        override val category: ResultCategory = ResultCategory.CONTACTS
    }

    data class FileItem(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        val uri: Uri,
        val mimeType: String,
        override val score: Int,
    ) : SpotlightResult() {
        override val category: ResultCategory = ResultCategory.FILES
    }

    data class WebSearch(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        val query: String,
        override val score: Int = 10,
    ) : SpotlightResult() {
        override val category: ResultCategory = ResultCategory.WEB
    }
}
