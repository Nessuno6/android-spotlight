package com.nessuno6.spotlight.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.nessuno6.spotlight.data.SpotlightPreferences
import com.nessuno6.spotlight.search.SpotlightSearchEngine
import com.nessuno6.spotlight.ui.oneui.BlurMath
import com.nessuno6.spotlight.ui.oneui.BlurTier
import com.nessuno6.spotlight.ui.oneui.OneUiTheme
import com.nessuno6.spotlight.ui.oneui.SemBlur
import java.util.function.Consumer
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Transparent drawable whose getOutline() provides the rounded rect for Android & Samsung
 * live window blur (references/05-materials-blur.md §C3).
 */
class RoundedBlurOutlineDrawable(private val cornerPx: Float) : Drawable() {
    override fun draw(canvas: Canvas) = Unit
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    override fun getOutline(outline: Outline) {
        outline.setRoundRect(bounds, cornerPx)
    }
}

/**
 * Floating TYPE_ACCESSIBILITY_OVERLAY Spotlight window with 3-tier live window blur
 * (Android cross-window blur -> Samsung SemBlurInfo -> solid fallback) and teardrop animation.
 */
class SpotlightOverlayWindow(private val serviceContext: Context) {

    private val windowManager = serviceContext.getSystemService(WindowManager::class.java)
    private val preferences = SpotlightPreferences(serviceContext)
    private val searchEngine = SpotlightSearchEngine(serviceContext)

    private var rootView: FrameLayout? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var blurListener: Consumer<Boolean>? = null
    private var openedAtMs: Long = 0L

    private val blurTierState = mutableStateOf(BlurTier.Solid)
    private val dismissSignalState = mutableIntStateOf(0)

    val isShowing: Boolean
        get() = rootView != null

    fun toggle() {
        val now = SystemClock.uptimeMillis()
        if (isShowing) {
            if (now - openedAtMs > 350L) {
                requestAnimatedDismiss()
            }
        } else {
            show()
        }
    }

    fun show() {
        if (rootView != null) return
        openedAtMs = SystemClock.uptimeMillis()
        dismissSignalState.intValue = 0

        val density = serviceContext.resources.displayMetrics.density
        val screenWidthPx = serviceContext.resources.displayMetrics.widthPixels
        val screenHeightPx = serviceContext.resources.displayMetrics.heightPixels
        val maxCardWidthPx = (620f * density).roundToInt()
        val horizontalMarginPx = (24f * density).roundToInt()
        val cardWidthPx = min(screenWidthPx - horizontalMarginPx, maxCardWidthPx).coerceAtLeast((280f * density).roundToInt())
        val topOffsetPx = (screenHeightPx * 0.14f).roundToInt()
        val cornerPx = 28f * density
        val androidBlurPx = (64f * density).roundToInt()

        val owner = OverlayLifecycleOwner()
        owner.onCreate()

        val container = object : FrameLayout(serviceContext) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    if (SystemClock.uptimeMillis() - openedAtMs > 350L) {
                        requestAnimatedDismiss()
                    }
                    return true
                }
                return super.onTouchEvent(event)
            }
        }.apply {
            background = RoundedBlurOutlineDrawable(cornerPx)
            clipToOutline = true
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
        }

        val composeView = ComposeView(serviceContext).apply {
            setContent {
                OneUiTheme {
                    SpotlightCardSurface(
                        preferences = preferences,
                        searchEngine = searchEngine,
                        blurTier = blurTierState.value,
                        dismissSignal = dismissSignalState.intValue,
                        onDismissFinished = { removeImmediately() },
                    )
                }
            }
        }
        container.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        val params = WindowManager.LayoutParams(
            cardWidthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = topOffsetPx
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
            windowAnimations = 0
        }

        // Apply live blur BEFORE addView and reinforce after attach for Samsung One UI
        applyLiveBlur(container, params, androidBlurPx, cornerPx)

        runCatching {
            windowManager.addView(container, params)
            rootView = container
            lifecycleOwner = owner
            owner.onResume()
            // Re-apply Samsung blur once attached to WindowManager so ViewRootImpl picks it up
            container.post {
                rootView?.let { v -> applyLiveBlur(v, params, androidBlurPx, cornerPx, forceReapply = true) }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val listener = Consumer<Boolean> {
                    rootView?.let { v ->
                        applyLiveBlur(v, params, androidBlurPx, cornerPx)
                        runCatching { windowManager.updateViewLayout(v, params) }
                    }
                }
                windowManager.addCrossWindowBlurEnabledListener(serviceContext.mainExecutor, listener)
                blurListener = listener
            }
        }.onFailure { e ->
            Log.e("SpotlightOverlay", "Failed to add accessibility overlay window", e)
            owner.onDestroy()
        }
    }

    fun requestAnimatedDismiss() {
        if (rootView != null) {
            dismissSignalState.intValue++
        }
    }

    fun removeImmediately() {
        val view = rootView ?: return
        rootView = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            blurListener?.let { runCatching { windowManager.removeCrossWindowBlurEnabledListener(it) } }
            blurListener = null
        }

        lifecycleOwner?.onDestroy()
        lifecycleOwner = null

        runCatching { windowManager.removeViewImmediate(view) }
        // Clear Samsung blur AFTER removal (never while visible — references/05 §C5)
        SemBlur.apply(view, 0, 0f)
    }

    private fun applyLiveBlur(
        view: View,
        params: WindowManager.LayoutParams,
        androidBlurPx: Int,
        cornerPx: Float,
        forceReapply: Boolean = false,
    ) {
        // Deep frosted glass radius on Samsung One UI (450 = stronger than QS 300)
        val deepSamsungRadius = 450
        if (SemBlur.available && SemBlur.apply(view, if (forceReapply) deepSamsungRadius + 1 else deepSamsungRadius, cornerPx)) {
            blurTierState.value = BlurTier.Samsung
            return
        }
        val crossEnabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowManager.isCrossWindowBlurEnabled
        val tier = BlurMath.chooseTier(crossEnabled, false)
        when (tier) {
            BlurTier.Android -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                    params.blurBehindRadius = androidBlurPx
                }
                blurTierState.value = BlurTier.Android
            }
            else -> {
                blurTierState.value = BlurTier.Solid
            }
        }
    }

    private class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val store = ViewModelStore()
        private val savedStateController = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore: ViewModelStore get() = store
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

        fun onCreate() {
            savedStateController.performAttach()
            savedStateController.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }

        fun onResume() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun onDestroy() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            store.clear()
        }
    }
}
