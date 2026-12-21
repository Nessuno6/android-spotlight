package com.nessuno6.spotlight.overlay

import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import com.nessuno6.spotlight.data.SpotlightPreferences
import com.nessuno6.spotlight.search.SpotlightSearchEngine
import com.nessuno6.spotlight.service.SpotlightAccessibilityService
import com.nessuno6.spotlight.ui.oneui.BlurTier
import com.nessuno6.spotlight.ui.oneui.OneUiTheme
import com.nessuno6.spotlight.ui.oneui.OneUiWindowBlur
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Lightweight host for Assistant / Quick Settings / in-app Launch triggers.
 * When SpotlightAccessibilityService is running, delegates directly to the floating
 * TYPE_ACCESSIBILITY_OVERLAY window; otherwise hosts a floating ComponentDialog with
 * 3-tier OneUiWindowBlur (Android cross-window blur / Samsung SemBlurInfo / Solid).
 */
class SpotlightOverlayActivity : ComponentActivity() {

    private var dialog: ComponentDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // If the accessibility service is active, use the true floating overlay window directly!
        val service = SpotlightAccessibilityService.current()
        if (service != null) {
            service.showSpotlightOverlay()
            finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
            return
        }

        showFallbackBlurDialog()
    }

    private fun showFallbackBlurDialog() {
        val preferences = SpotlightPreferences(this)
        val searchEngine = SpotlightSearchEngine(this)
        val blurTierState = mutableStateOf(BlurTier.Solid)
        val dismissSignalState = mutableIntStateOf(0)

        val density = resources.displayMetrics.density
        val screenWidthPx = resources.displayMetrics.widthPixels
        val screenHeightPx = resources.displayMetrics.heightPixels
        val cardWidthPx = min(screenWidthPx - (24f * density).roundToInt(), (620f * density).roundToInt())
        val cornerPx = 28f * density
        val androidBlurPx = (30f * density).roundToInt()

        val d = ComponentDialog(this).apply {
            setCancelable(true)
            setCanceledOnTouchOutside(true)
            setOnCancelListener {
                dismissSignalState.intValue++
            }
            setOnDismissListener {
                if (!isFinishing) {
                    finish()
                    @Suppress("DEPRECATION")
                    overridePendingTransition(0, 0)
                }
            }
        }

        d.window?.apply {
            setBackgroundDrawable(RoundedBlurOutlineDrawable(cornerPx))
            setWindowAnimations(0)
            setLayout(cardWidthPx, WindowManager.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            attributes = attributes.apply {
                y = (screenHeightPx * 0.14f).roundToInt()
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
            }
        }

        OneUiWindowBlur(
            dialog = d,
            androidRadiusPx = androidBlurPx,
            cornerPx = cornerPx,
            onTier = { tier -> blurTierState.value = tier },
        ).install()

        val composeView = ComposeView(this).apply {
            setContent {
                OneUiTheme {
                    SpotlightCardSurface(
                        preferences = preferences,
                        searchEngine = searchEngine,
                        blurTier = blurTierState.value,
                        dismissSignal = dismissSignalState.intValue,
                        onDismissFinished = { d.dismiss() },
                    )
                }
            }
        }
        d.setContentView(composeView)
        dialog = d
        d.show()
    }

    override fun onDestroy() {
        super.onDestroy()
        dialog?.dismiss()
        dialog = null
    }
}
