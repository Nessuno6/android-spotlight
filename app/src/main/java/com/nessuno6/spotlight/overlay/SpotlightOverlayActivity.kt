package com.nessuno6.spotlight.overlay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.nessuno6.spotlight.R
import com.nessuno6.spotlight.data.SpotlightPreferences
import com.nessuno6.spotlight.search.ResultCategory
import com.nessuno6.spotlight.search.SpotlightResult
import com.nessuno6.spotlight.search.SpotlightSearchEngine
import com.nessuno6.spotlight.search.SystemActionKind
import com.nessuno6.spotlight.ui.oneui.OneUi
import com.nessuno6.spotlight.ui.oneui.OneUiDimens
import com.nessuno6.spotlight.ui.oneui.OneUiDuration
import com.nessuno6.spotlight.ui.oneui.OneUiEasing
import com.nessuno6.spotlight.ui.oneui.OneUiShapes
import com.nessuno6.spotlight.ui.oneui.OneUiTheme
import com.nessuno6.spotlight.ui.oneui.RecoilKind
import com.nessuno6.spotlight.ui.oneui.recoilClickable
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

class SpotlightOverlayActivity : ComponentActivity() {

    private lateinit var preferences: SpotlightPreferences
    private lateinit var searchEngine: SpotlightSearchEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        activeInstance = WeakReference(this)
        isVisible = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { window.setBackgroundBlurRadius(48) }
        }

        preferences = SpotlightPreferences(this)
        searchEngine = SpotlightSearchEngine(this)

        setContent {
            OneUiTheme {
                SpotlightOverlayScreen(
                    preferences = preferences,
                    searchEngine = searchEngine,
                    onCopyText = { value ->
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Spotlight Result", value))
                        Toast.makeText(this, "Copied $value", Toast.LENGTH_SHORT).show()
                    },
                    onDismiss = { dismissSmoothly() },
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        isVisible = false
    }

    private fun dismissSmoothly() {
        isVisible = false
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        @Volatile
        var isVisible: Boolean = false
            private set

        private var activeInstance: WeakReference<SpotlightOverlayActivity>? = null

        fun dismissActive() {
            activeInstance?.get()?.runOnUiThread {
                activeInstance?.get()?.dismissSmoothly()
            }
        }
    }
}

@Composable
private fun SpotlightOverlayScreen(
    preferences: SpotlightPreferences,
    searchEngine: SpotlightSearchEngine,
    onCopyText: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = OneUi.colors
    val settings by preferences.settings.collectAsState()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SpotlightResult>>(emptyList()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    // One UI popup entrance: scale 0.92 -> 1.0 + fade in 280ms default decelerate easing
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterProgress.animateTo(1f, tween(OneUiDuration.PopupEnter, easing = OneUiEasing.Default))
    }

    LaunchedEffect(Unit) {
        searchEngine.warmUp()
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(query, settings, refreshTrigger) {
        val next = searchEngine.search(query, settings)
        results = next
        selectedIndex = selectedIndex.coerceIn(0, (next.size - 1).coerceAtLeast(0))
    }

    LaunchedEffect(selectedIndex) {
        if (results.isNotEmpty() && selectedIndex in results.indices) {
            listState.animateScrollToItem(selectedIndex)
        }
    }

    fun executeResult(item: SpotlightResult) {
        when (item) {
            is SpotlightResult.Calculator -> {
                onCopyText(item.copyValue)
                onDismiss()
            }
            is SpotlightResult.SystemControl -> {
                val shouldDismiss = searchEngine.systemProvider.execute(item)
                if (shouldDismiss) onDismiss() else refreshTrigger++
            }
            is SpotlightResult.App -> {
                searchEngine.appProvider.launch(item)
                onDismiss()
            }
            is SpotlightResult.Contact -> {
                searchEngine.contactProvider.dial(item)
                onDismiss()
            }
            is SpotlightResult.FileItem -> {
                searchEngine.fileProvider.openFile(item)
                onDismiss()
            }
            is SpotlightResult.WebSearch -> {
                searchEngine.openWebSearch(item.query)
                onDismiss()
            }
        }
    }

    fun nudgeSelectedSlider(delta: Float): Boolean {
        val selected = results.getOrNull(selectedIndex) as? SpotlightResult.SystemControl ?: return false
        return when (selected.kind) {
            SystemActionKind.BRIGHTNESS_SLIDER -> {
                val cur = searchEngine.systemProvider.currentBrightnessFraction()
                searchEngine.systemProvider.setBrightnessFraction((cur + delta).coerceIn(0.05f, 1f))
                refreshTrigger++
                true
            }
            SystemActionKind.VOLUME_SLIDER -> {
                val cur = searchEngine.systemProvider.currentMediaVolumeFraction()
                searchEngine.systemProvider.setMediaVolumeFraction((cur + delta).coerceIn(0f, 1f))
                refreshTrigger++
                true
            }
            else -> false
        }
    }

    BackHandler(onBack = onDismiss)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = OneUiDimens.PageMargin, vertical = 18.dp),
    ) {
        val isWide = maxWidth >= 600.dp
        val topOffset = if (isWide) 64.dp else 20.dp

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = topOffset)
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val p = enterProgress.value
                    alpha = p
                    val scale = 0.92f + 0.08f * p
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = if (c.isDark) 0.dp else OneUiDimens.ElevationLg,
                    shape = OneUiShapes.Card,
                    clip = false,
                )
                .clip(OneUiShapes.Card)
                .background(c.surface.copy(alpha = if (c.isDark) 0.95f else 0.96f))
                .border(1.dp, c.glassRim, OneUiShapes.Card)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (keyEvent.key) {
                        Key.Escape -> {
                            onDismiss()
                            true
                        }
                        Key.DirectionDown, Key.Tab -> {
                            if (results.isNotEmpty()) {
                                selectedIndex = (selectedIndex + 1) % results.size
                            }
                            true
                        }
                        Key.DirectionUp -> {
                            if (results.isNotEmpty()) {
                                selectedIndex = if (selectedIndex <= 0) results.lastIndex else selectedIndex - 1
                            }
                            true
                        }
                        Key.Enter, Key.NumPadEnter -> {
                            results.getOrNull(selectedIndex)?.let { executeResult(it) }
                            true
                        }
                        Key.DirectionLeft -> nudgeSelectedSlider(-0.10f)
                        Key.DirectionRight -> nudgeSelectedSlider(0.10f)
                        else -> false
                    }
                },
        ) {
            // Spotlight Search Input Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search, // ONEUI-FALLBACK: search
                    contentDescription = "Spotlight Search",
                    tint = c.accent,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Spotlight Search — apps, files, math, brightness…",
                            style = OneUi.type.listPrimary,
                            color = c.onSurfaceTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            selectedIndex = 0
                        },
                        singleLine = true,
                        textStyle = OneUi.type.listPrimary.copy(color = c.onSurface),
                        cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = { results.getOrNull(selectedIndex)?.let { executeResult(it) } },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }
                if (query.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .recoilClickable(RecoilKind.Button, CircleShape) {
                                query = ""
                                selectedIndex = 0
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.oui_fab_sys_close),
                            contentDescription = "Clear",
                            tint = c.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.surfaceContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = settings.shortcut.label,
                            style = OneUi.type.caption.copy(fontWeight = FontWeight.Medium),
                            color = c.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = c.divider)

            // Results List
            if (results.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp, horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No matching results",
                        style = OneUi.type.body,
                        color = c.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .padding(vertical = 6.dp),
                ) {
                    itemsIndexed(results, key = { _, item -> item.id }) { index, item ->
                        val prevCategory = results.getOrNull(index - 1)?.category
                        if (prevCategory != item.category) {
                            Text(
                                text = item.category.title,
                                style = OneUi.type.sectionLabel,
                                color = c.onSurfaceVariant,
                                modifier = Modifier.padding(start = 18.dp, top = 8.dp, bottom = 4.dp),
                            )
                        }
                        SpotlightResultRow(
                            item = item,
                            isSelected = index == selectedIndex,
                            onClick = {
                                selectedIndex = index
                                executeResult(item)
                            },
                            onSliderChange = { newFraction ->
                                if (item is SpotlightResult.SystemControl) {
                                    when (item.kind) {
                                        SystemActionKind.BRIGHTNESS_SLIDER ->
                                            searchEngine.systemProvider.setBrightnessFraction(newFraction)
                                        SystemActionKind.VOLUME_SLIDER ->
                                            searchEngine.systemProvider.setMediaVolumeFraction(newFraction)
                                        else -> Unit
                                    }
                                }
                            },
                        )
                    }
                }
            }

            // Subtle keyboard hint footer
            HorizontalDivider(thickness = 0.5.dp, color = c.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "↑↓ Navigate  •  ↵ Open  •  ←→ Sliders  •  Esc Close",
                    style = OneUi.type.caption,
                    color = c.onSurfaceTertiary,
                )
            }
        }
    }
}

@Composable
private fun SpotlightResultRow(
    item: SpotlightResult,
    isSelected: Boolean,
    onClick: () -> Unit,
    onSliderChange: (Float) -> Unit,
) {
    val c = OneUi.colors
    val rowBg = if (isSelected) c.selectedCapsule else Color.Transparent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(OneUiShapes.TileSmall)
            .background(rowBg)
            .recoilClickable(RecoilKind.List, OneUiShapes.TileSmall, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ResultLeadingIcon(item)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = if (item is SpotlightResult.Calculator) {
                        OneUi.type.sectionHeader
                    } else {
                        OneUi.type.listPrimary
                    },
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.subtitle,
                    style = OneUi.type.listSecondary,
                    color = if (item is SpotlightResult.SystemControl && item.needsWriteSettings) {
                        c.warning
                    } else {
                        c.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item is SpotlightResult.SystemControl && item.isToggleOn != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (item.isToggleOn) c.accent else c.surfaceContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (item.isToggleOn) "ON" else "OFF",
                        style = OneUi.type.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = if (item.isToggleOn) Color(0xFFFCFCFF) else c.onSurfaceVariant,
                    )
                }
            }
        }

        if (item is SpotlightResult.SystemControl && item.sliderValue != null && !item.needsWriteSettings) {
            var localSlider by remember(item.id, item.sliderValue) {
                mutableFloatStateOf(item.sliderValue)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 46.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Slider(
                    value = localSlider,
                    onValueChange = { v ->
                        localSlider = v
                        onSliderChange(v)
                    },
                    valueRange = if (item.kind == SystemActionKind.BRIGHTNESS_SLIDER) 0.02f..1f else 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = c.accent,
                        activeTrackColor = c.accent,
                        inactiveTrackColor = c.surfaceContainerHigh,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "${(localSlider * 100).roundToInt()}%",
                    style = OneUi.type.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = c.accent,
                )
            }
        }
    }
}

@Composable
private fun ResultLeadingIcon(item: SpotlightResult) {
    val c = OneUi.colors
    when (item) {
        is SpotlightResult.App -> {
            val bitmap = remember(item.packageName, item.activityName) {
                runCatching { item.icon?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull()
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = item.title,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(OneUiShapes.Mini),
                )
            } else {
                IconBadge(color = c.accent) {
                    Icon(
                        painter = painterResource(R.drawable.oui_subscreen_notification_icon_open_app),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        is SpotlightResult.Calculator -> {
            IconBadge(color = Color(0xFFF59E1B)) {
                Icon(Icons.Rounded.Calculate, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: calculate
            }
        }
        is SpotlightResult.Contact -> {
            IconBadge(color = Color(0xFF25B871)) {
                Icon(
                    painter = painterResource(R.drawable.oui_ic_stat_sys_phone_call),
                    contentDescription = null,
                    tint = Color(0xFFFCFCFF),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        is SpotlightResult.FileItem -> {
            IconBadge(color = Color(0xFF5B6CE2)) {
                Icon(Icons.Rounded.Description, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: description
            }
        }
        is SpotlightResult.SystemControl -> {
            when (item.kind) {
                SystemActionKind.BRIGHTNESS_SLIDER,
                SystemActionKind.BRIGHTNESS_SET,
                SystemActionKind.AUTO_BRIGHTNESS_TOGGLE -> {
                    IconBadge(color = Color(0xFFF59E1B)) {
                        Icon(Icons.Rounded.Brightness6, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: brightness
                    }
                }
                SystemActionKind.VOLUME_SLIDER,
                SystemActionKind.VOLUME_SET,
                SystemActionKind.SOUND_SETTINGS -> {
                    IconBadge(color = Color(0xFF387AFF)) {
                        Icon(Icons.Rounded.VolumeUp, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: volume
                    }
                }
                SystemActionKind.FLASHLIGHT_TOGGLE -> {
                    IconBadge(color = Color(0xFFE8453C)) {
                        Icon(Icons.Rounded.FlashlightOn, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: flashlight
                    }
                }
                SystemActionKind.WIFI_SETTINGS -> {
                    IconBadge(color = Color(0xFF387AFF)) {
                        Icon(painterResource(R.drawable.oui_quick_panel_icon_wifi), null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp))
                    }
                }
                SystemActionKind.BLUETOOTH_SETTINGS -> {
                    IconBadge(color = Color(0xFF2962FF)) {
                        Icon(painterResource(R.drawable.oui_ic_audio_bluetooth), null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp))
                    }
                }
                SystemActionKind.LOCK_SCREEN -> {
                    IconBadge(color = Color(0xFF636368)) {
                        Icon(Icons.Rounded.Lock, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: lock
                    }
                }
                SystemActionKind.SCREENSHOT -> {
                    IconBadge(color = Color(0xFF197E70)) {
                        Icon(Icons.Rounded.Screenshot, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: screenshot
                    }
                }
                else -> {
                    IconBadge(color = Color(0xFF636368)) {
                        Icon(painterResource(R.drawable.oui_ic_quick_settings), null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        is SpotlightResult.WebSearch -> {
            IconBadge(color = c.surfaceContainerHigh) {
                Icon(Icons.Rounded.Language, null, tint = c.onSurface, modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: language
            }
        }
    }
}

@Composable
private fun IconBadge(color: Color, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
