package com.nessuno6.spotlight.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.nessuno6.spotlight.data.SpotlightPreferences
import com.nessuno6.spotlight.overlay.SpotlightOverlayActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

class SpotlightAccessibilityService : AccessibilityService() {

    private lateinit var preferences: SpotlightPreferences
    private var lastTriggerMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        preferences = SpotlightPreferences(this)
        instanceRef = WeakReference(this)
        _isRunning.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // We do not inspect window content; this service only listens for the configured shortcut.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        _isRunning.value = false
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val preset = if (::preferences.isInitialized) {
            preferences.settings.value.shortcut
        } else {
            SpotlightPreferences(this).settings.value.shortcut
        }

        if (preset.matches(event)) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                val now = System.currentTimeMillis()
                if (now - lastTriggerMs > 250L) {
                    lastTriggerMs = now
                    toggleSpotlightOverlay()
                }
            }
            return true
        }
        return super.onKeyEvent(event)
    }

    private fun toggleSpotlightOverlay() {
        if (SpotlightOverlayActivity.isVisible) {
            SpotlightOverlayActivity.dismissActive()
            return
        }
        val intent = Intent(this, SpotlightOverlayActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
        }
        startActivity(intent)
    }

    fun lockScreen(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }
    }

    fun takeScreenshot(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        } else {
            false
        }
    }

    companion object {
        private var instanceRef: WeakReference<SpotlightAccessibilityService>? = null
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun current(): SpotlightAccessibilityService? = instanceRef?.get()
    }
}
