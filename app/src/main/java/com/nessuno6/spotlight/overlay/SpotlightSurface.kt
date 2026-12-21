package com.nessuno6.spotlight.overlay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.nessuno6.spotlight.R
import com.nessuno6.spotlight.data.SpotlightPreferences
import com.nessuno6.spotlight.search.SpotlightResult
import com.nessuno6.spotlight.search.SpotlightSearchEngine
import com.nessuno6.spotlight.search.SystemActionKind
import com.nessuno6.spotlight.ui.oneui.BlurTier
import com.nessuno6.spotlight.ui.oneui.OneUi
import com.nessuno6.spotlight.ui.oneui.OneUiDuration
import com.nessuno6.spotlight.ui.oneui.OneUiEasing
import com.nessuno6.spotlight.ui.oneui.OneUiShapes
import com.nessuno6.spotlight.ui.oneui.RecoilKind
import com.nessuno6.spotlight.ui.oneui.SampledPathEasing
import com.nessuno6.spotlight.ui.oneui.recoilClickable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Samsung One UI 9 elastic_30 curve [DECODED] — organic teardrop overshoot (peak 1.068). */
private const val SAMSUNG_ELASTIC_30_PATH =
    "M 0, 0 L 0.017, 0.11740989 L 0.035, 0.22548245 L 0.051, 0.335537 L 0.068, 0.43900385 " +
        "L 0.084, 0.5346939 L 0.101, 0.6169778 L 0.118, 0.69577265 L 0.135, 0.76558733 " +
        "L 0.151, 0.82322335 L 0.168, 0.8762024 L 0.185, 0.9211359 L 0.201, 0.9585958 " +
        "L 0.218, 0.98759586 L 0.235, 1.0124018 L 0.251, 1.0316912 L 0.268, 1.0461427 " +
        "L 0.285, 1.0559131 L 0.302, 1.0628173 L 0.318, 1.0667102 L 0.335, 1.0681036 " +
        "L 0.352, 1.067634 L 0.369, 1.0655816 L 0.385, 1.0623296 L 0.402, 1.0584719 " +
        "L 0.419, 1.053798 L 0.436, 1.0487679 L 0.453, 1.0438879 L 0.469, 1.0387027 " +
        "L 0.486, 1.0336441 L 0.503, 1.0288111 L 0.519, 1.0245341 L 0.536, 1.0203265 " +
        "L 0.553, 1.0164971 L 0.569, 1.0130615 L 0.586, 1.0101905 L 0.602, 1.0076646 " +
        "L 0.619, 1.0053447 L 0.636, 1.0033791 L 0.652, 1.0018299 L 0.669, 1.0004764 " +
        "L 0.686, 0.9993953 L 0.702, 0.9985994 L 0.72, 0.99796075 L 0.737, 0.99750686 " +
        "L 0.752, 0.99721026 L 0.77, 0.9970518 L 0.787, 0.9969892 L 0.803, 0.9970145 " +
        "L 0.819, 0.99710166 L 0.836, 0.9972454 L 0.853, 0.9974274 L 0.869, 0.99762243 " +
        "L 0.886, 0.99784476 L 0.903, 0.99807394 L 0.92, 0.99830294 L 0.936, 0.9985131 " +
        "L 0.953, 0.9987267 L 0.969, 0.9989271 L 0.987, 0.9991017 L 1, 1"

@Composable
fun SpotlightCardSurface(
    preferences: SpotlightPreferences,
    searchEngine: SpotlightSearchEngine,
    blurTier: BlurTier,
    dismissSignal: Int,
    onDismissFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val c = OneUi.colors
    val settings by preferences.settings.collectAsState()

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SpotlightResult>>(emptyList()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var isDismissing by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val elastic30 = remember { SampledPathEasing(SAMSUNG_ELASTIC_30_PATH) }

    // Teardrop entrance/exit animatables: starts as a droplet above, blooms into pill
    val scaleXAnim = remember { Animatable(0.24f) }
    val scaleYAnim = remember { Animatable(0.62f) }
    val offsetYAnim = remember { Animatable(-34f) }
    val alphaAnim = remember { Animatable(0f) }

    fun triggerAnimatedDismiss() {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            coroutineScope {
                launch { scaleXAnim.animateTo(0.32f, tween(170, easing = OneUiEasing.Exit)) }
                launch { scaleYAnim.animateTo(0.70f, tween(170, easing = OneUiEasing.Exit)) }
                launch { offsetYAnim.animateTo(-24f, tween(170, easing = OneUiEasing.Exit)) }
                launch { alphaAnim.animateTo(0f, tween(150, easing = OneUiEasing.Exit)) }
            }
            onDismissFinished()
        }
    }

    // Play teardrop bloom on first composition
    LaunchedEffect(Unit) {
        launch { searchEngine.warmUp() }
        launch { scaleXAnim.animateTo(1f, tween(460, easing = elastic30)) }
        launch { scaleYAnim.animateTo(1f, tween(420, easing = elastic30)) }
        launch { offsetYAnim.animateTo(0f, tween(340, easing = OneUiEasing.Default)) }
        launch { alphaAnim.animateTo(1f, tween(180, easing = OneUiEasing.Default)) }
        delay(60)
        runCatching { focusRequester.requestFocus() }
    }

    // External dismiss signal (from Cmd+O toggle or outside tap)
    LaunchedEffect(dismissSignal) {
        if (dismissSignal > 0) {
            triggerAnimatedDismiss()
        }
    }

    // Apple Spotlight behavior: stay as a sleek compact pill while query is empty;
    // morph smoothly into the results panel as soon as the user types!
    val hasQuery = query.isNotBlank()

    LaunchedEffect(query, settings, refreshTrigger) {
        if (query.isBlank()) {
            results = emptyList()
            selectedIndex = 0
        } else {
            val next = searchEngine.search(query, settings)
            results = next
            selectedIndex = selectedIndex.coerceIn(0, (next.size - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(selectedIndex) {
        if (results.isNotEmpty() && selectedIndex in results.indices) {
            listState.animateScrollToItem(selectedIndex)
        }
    }

    fun copyToClipboard(value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Spotlight Result", value))
        Toast.makeText(context, "Copied $value", Toast.LENGTH_SHORT).show()
    }

    fun executeResult(item: SpotlightResult) {
        when (item) {
            is SpotlightResult.Calculator -> {
                copyToClipboard(item.copyValue)
                triggerAnimatedDismiss()
            }
            is SpotlightResult.SystemControl -> {
                val shouldDismiss = searchEngine.systemProvider.execute(item)
                if (shouldDismiss) triggerAnimatedDismiss() else refreshTrigger++
            }
            is SpotlightResult.App -> {
                searchEngine.appProvider.launch(item)
                triggerAnimatedDismiss()
            }
            is SpotlightResult.Contact -> {
                searchEngine.contactProvider.dial(item)
                triggerAnimatedDismiss()
            }
            is SpotlightResult.FileItem -> {
                searchEngine.fileProvider.openFile(item)
                triggerAnimatedDismiss()
            }
            is SpotlightResult.WebSearch -> {
                searchEngine.openWebSearch(item.query)
                triggerAnimatedDismiss()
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

    // One UI 9 3-tier glass surface adaptation (references/05 §C6):
    // - Samsung tier: translucent QS-style veil over live SemBlurInfo, no harsh border
    // - Android tier: 80% One UI glass fill + subtle 1dp rim
    // - Solid tier: 94% frosted fallback fill + rim
    val cardBackground = when (blurTier) {
        BlurTier.Samsung -> if (c.isDark) c.surface.copy(alpha = 0.42f) else c.surface.copy(alpha = 0.56f)
        BlurTier.Android -> if (c.isDark) c.glass.copy(alpha = 0.72f) else c.glass.copy(alpha = 0.78f)
        BlurTier.Solid -> c.surface.copy(alpha = 0.94f)
    }
    val rimModifier = if (blurTier == BlurTier.Samsung) {
        Modifier
    } else {
        Modifier.border(
            width = 1.dp,
            brush = if (c.isDark) {
                Brush.verticalGradient(listOf(c.glassRim, Color.Transparent))
            } else {
                Brush.linearGradient(listOf(c.glassRim, c.glassRim))
            },
            shape = OneUiShapes.Panel,
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0f)
                scaleX = scaleXAnim.value
                scaleY = scaleYAnim.value
                translationY = with(density) { offsetYAnim.value.dp.toPx() }
                alpha = alphaAnim.value
            }
            .clip(OneUiShapes.Panel)
            .background(cardBackground)
            .then(rimModifier)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.Escape -> {
                        triggerAnimatedDismiss()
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
        // Compact Apple-style Floating Search Capsule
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
                        text = "Spotlight Search",
                        style = OneUi.type.toolbarTitle.copy(fontWeight = FontWeight.Normal),
                        color = c.onSurfaceVariant,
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
                    textStyle = OneUi.type.toolbarTitle.copy(
                        fontWeight = FontWeight.Normal,
                        color = c.onSurface,
                    ),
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
                // Quick-action capsule triggers (Apple Spotlight Actions style, adapted to One UI)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickActionPillButton(
                        contentDescription = "Brightness",
                        onClick = { query = "brightness" },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Brightness6, // ONEUI-FALLBACK: brightness
                            contentDescription = "Brightness",
                            tint = c.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    QuickActionPillButton(
                        contentDescription = "Volume",
                        onClick = { query = "volume" },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp, // ONEUI-FALLBACK: volume
                            contentDescription = "Volume",
                            tint = c.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    QuickActionPillButton(
                        contentDescription = "Flashlight",
                        onClick = {
                            searchEngine.systemProvider.toggleFlashlight()
                            query = "flashlight"
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FlashlightOn, // ONEUI-FALLBACK: flashlight
                            contentDescription = "Flashlight",
                            tint = c.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Morphing Results Drawer (only expands when typing or tapping a quick action)
        AnimatedVisibility(
            visible = hasQuery,
            enter = fadeIn(tween(OneUiDuration.PopupAlpha)) +
                expandVertically(
                    animationSpec = tween(280, easing = OneUiEasing.Default),
                    expandFrom = Alignment.Top,
                ),
            exit = fadeOut(tween(120)) +
                shrinkVertically(
                    animationSpec = tween(180, easing = OneUiEasing.Exit),
                    shrinkTowards = Alignment.Top,
                ),
        ) {
            Column(Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.5.dp, color = c.divider)

                if (results.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 20.dp),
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
                            .heightIn(max = 390.dp)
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
                    Text(
                        text = settings.shortcut.label,
                        style = OneUi.type.caption.copy(fontWeight = FontWeight.Medium),
                        color = c.onSurfaceTertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionPillButton(
    contentDescription: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(OneUi.colors.surfaceContainer.copy(alpha = 0.55f))
            .recoilClickable(RecoilKind.Button, CircleShape, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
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
                        tint = Color(0xFFFCFCFF),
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
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: volume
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
