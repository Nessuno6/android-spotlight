package com.nessuno6.spotlight.search

import android.graphics.drawable.Drawable
import android.net.Uri

enum class ResultCategory(val title: String, val order: Int) {
    CALCULATOR("Calculator", 0),
    ACTIONS("Quick Actions", 1),
    SYSTEM("System Controls", 2),
    APPS("Apps", 3),
    INTELLIGENCE("Photos & Intelligence", 4),
    CONTACTS("Contacts", 5),
    FILES("Files", 6),
    WEB("Web", 7),
}

enum class QuickActionType {
    CALL,
    SMS,
    WHATSAPP,
    EMAIL,
    TIMER,
    ALARM,
    MAPS,
    YOUTUBE,
    PLAY_MUSIC,
    TRANSLATE,
    NOTE,
    OPEN_URL,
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

    data class QuickAction(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        val type: QuickActionType,
        val primaryArg: String,
        val secondaryArg: String = "",
        val intArg1: Int = 0,
        val intArg2: Int = 0,
        override val score: Int = 960,
    ) : SpotlightResult() {
        override val category: ResultCategory = ResultCategory.ACTIONS
    }

    data class SystemControl(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        val kind: SystemActionKind,
        val sliderValue: Float? = null,
        val targetPercent: Int? = null,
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
        val email: String = "",
        val lookupUri: Uri,
        override val score: Int,
    ) : SpotlightResult() {
        override val category: ResultCategory = ResultCategory.CONTACTS
    }

    data class IntelligenceItem(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        val itemType: String,
        val uri: Uri?,
        val mimeType: String,
        val tags: String,
        val matchSource: String,
        override val score: Int,
    ) : SpotlightResult() {
        override val category: ResultCategory = ResultCategory.INTELLIGENCE
        val isMedia: Boolean
            get() = itemType.equals("PHOTO", true) ||
                itemType.equals("VIDEO", true) ||
                mimeType.startsWith("image/", true) ||
                mimeType.startsWith("video/", true)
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
