package com.nessuno6.spotlight.service

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.nessuno6.spotlight.data.SpotlightPreferences
import com.nessuno6.spotlight.overlay.SpotlightOverlayWindow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

class SpotlightAccessibilityService : AccessibilityService() {

    private lateinit var preferences: SpotlightPreferences
    private lateinit var overlayWindow: SpotlightOverlayWindow
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastTriggerMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        preferences = SpotlightPreferences(this)
        overlayWindow = SpotlightOverlayWindow(this).also { it.warmUpInBackground() }
        instanceRef = WeakReference(this)
        _isRunning.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // We do not inspect window content; this service only listens for the configured shortcut.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        if (::overlayWindow.isInitialized) {
            overlayWindow.removeImmediately()
        }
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
                val now = SystemClock.uptimeMillis()
                if (now - lastTriggerMs > 450L) {
                    lastTriggerMs = now
                    mainHandler.post { toggleSpotlightOverlay() }
                }
            }
            return true
        }
        return super.onKeyEvent(event)
    }

    fun toggleSpotlightOverlay() {
        if (::overlayWindow.isInitialized) {
            overlayWindow.toggle()
        }
    }

    fun showSpotlightOverlay() {
        if (::overlayWindow.isInitialized) {
            if (!overlayWindow.isShowing) {
                overlayWindow.show()
            }
        }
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
