package com.nessuno6.spotlight.overlay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Size
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.nessuno6.spotlight.R
import com.nessuno6.spotlight.data.SpotlightPreferences
import com.nessuno6.spotlight.search.QuickActionType
import com.nessuno6.spotlight.search.SpotlightResult
import com.nessuno6.spotlight.search.SpotlightSearchEngine
import com.nessuno6.spotlight.search.SystemActionKind
import com.nessuno6.spotlight.ui.oneui.BlurTier
import com.nessuno6.spotlight.ui.oneui.OneUi
import com.nessuno6.spotlight.ui.oneui.OneUiShapes
import com.nessuno6.spotlight.ui.oneui.RecoilKind
import com.nessuno6.spotlight.ui.oneui.recoilClickable
import kotlin.math.roundToInt

@Composable
fun SpotlightCardSurface(
    preferences: SpotlightPreferences,
    searchEngine: SpotlightSearchEngine,
    blurTier: BlurTier,
    onRequestDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val c = OneUi.colors
    val settings by preferences.settings.collectAsState()

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SpotlightResult>>(emptyList()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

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
            listState.scrollToItem(selectedIndex)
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
                onRequestDismiss()
            }
            is SpotlightResult.QuickAction -> {
                searchEngine.actionProvider.execute(item)
                onRequestDismiss()
            }
            is SpotlightResult.SystemControl -> {
                val shouldDismiss = searchEngine.systemProvider.execute(item)
                if (shouldDismiss) onRequestDismiss() else refreshTrigger++
            }
            is SpotlightResult.App -> {
                searchEngine.appProvider.launch(item)
                onRequestDismiss()
            }
            is SpotlightResult.Contact -> {
                searchEngine.contactProvider.dial(item)
                onRequestDismiss()
            }
            is SpotlightResult.IntelligenceItem -> {
                searchEngine.intelligenceProvider.open(item)
                onRequestDismiss()
            }
            is SpotlightResult.FileItem -> {
                searchEngine.fileProvider.openFile(item)
                onRequestDismiss()
            }
            is SpotlightResult.WebSearch -> {
                searchEngine.openWebSearch(item.query)
                onRequestDismiss()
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

    // High-contrast frosted glass over live blur: Samsung QS BGCA reads as dark frosted glass,
    // so we pair it with crisp light text and a subtle dark glass veil + hairline top highlight.
    val cardBackground = when (blurTier) {
        BlurTier.Samsung -> Color(0x52121216)
        BlurTier.Android -> if (c.isDark) c.glass.copy(alpha = 0.56f) else c.glass.copy(alpha = 0.72f)
        BlurTier.Solid -> c.surface.copy(alpha = 0.94f)
    }
    val rimModifier = Modifier.border(
        width = 1.dp,
        brush = if (c.isDark || blurTier == BlurTier.Samsung) {
            Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x0DFFFFFF)))
        } else {
            Brush.linearGradient(listOf(c.glassRim, c.glassRim))
        },
        shape = OneUiShapes.Panel,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(OneUiShapes.Panel)
            .background(cardBackground)
            .then(rimModifier)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.Escape -> {
                        onRequestDismiss()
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
        // Compact Apple Spotlight-style Search Bar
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
                        color = if (blurTier == BlurTier.Samsung) Color(0xB3FCFCFF) else c.onSurfaceVariant,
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickActionPillButton(
                        onClick = { query = "brightness" },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Brightness6, // ONEUI-FALLBACK: brightness
                            contentDescription = "Brightness",
                            tint = if (blurTier == BlurTier.Samsung) Color(0xE6FCFCFF) else c.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    QuickActionPillButton(
                        onClick = { query = "volume" },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp, // ONEUI-FALLBACK: volume
                            contentDescription = "Volume",
                            tint = if (blurTier == BlurTier.Samsung) Color(0xE6FCFCFF) else c.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    QuickActionPillButton(
                        onClick = {
                            searchEngine.systemProvider.toggleFlashlight()
                            query = "flashlight"
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FlashlightOn, // ONEUI-FALLBACK: flashlight
                            contentDescription = "Flashlight",
                            tint = if (blurTier == BlurTier.Samsung) Color(0xE6FCFCFF) else c.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Instant single-relayout results list with clean fade (no choppy multi-frame WindowManager resize)
        AnimatedVisibility(
            visible = hasQuery,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(100)),
        ) {
            Column(Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.5.dp, color = c.divider)

                if (results.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp, horizontal = 20.dp),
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
                                onContactSms = { contact ->
                                    searchEngine.contactProvider.sendSms(contact.phoneNumber)
                                    onRequestDismiss()
                                },
                                onContactWhatsApp = { contact ->
                                    searchEngine.contactProvider.openWhatsApp(contact.phoneNumber)
                                    onRequestDismiss()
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
            }
        }
    }
}

@Composable
private fun QuickActionPillButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val c = OneUi.colors
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (c.isDark) Color(0x26FFFFFF) else c.surfaceContainer.copy(alpha = 0.65f))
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
    onContactSms: (SpotlightResult.Contact) -> Unit,
    onContactWhatsApp: (SpotlightResult.Contact) -> Unit,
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
            if (item is SpotlightResult.Contact && item.phoneNumber.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuickActionPillButton(onClick = { onContactSms(item) }) {
                        Icon(
                            imageVector = Icons.Rounded.Sms, // ONEUI-FALLBACK: sms
                            contentDescription = "SMS",
                            tint = c.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    QuickActionPillButton(onClick = { onContactWhatsApp(item) }) {
                        Icon(
                            imageVector = Icons.Rounded.Chat, // ONEUI-FALLBACK: chat
                            contentDescription = "WhatsApp",
                            tint = Color(0xFF25B871),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            } else if (item is SpotlightResult.SystemControl && item.isToggleOn != null) {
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
        is SpotlightResult.QuickAction -> {
            when (item.type) {
                QuickActionType.CALL -> IconBadge(color = Color(0xFF25B871)) {
                    Icon(painterResource(R.drawable.oui_ic_stat_sys_phone_call), null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp))
                }
                QuickActionType.SMS -> IconBadge(color = Color(0xFF387AFF)) {
                    Icon(Icons.Rounded.Sms, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: sms
                }
                QuickActionType.WHATSAPP -> IconBadge(color = Color(0xFF25B871)) {
                    Icon(Icons.Rounded.Chat, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: chat
                }
                QuickActionType.EMAIL -> IconBadge(color = Color(0xFF387AFF)) {
                    Icon(Icons.Rounded.Email, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: email
                }
                QuickActionType.TIMER -> IconBadge(color = Color(0xFFF59E1B)) {
                    Icon(Icons.Rounded.Timer, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: timer
                }
                QuickActionType.ALARM -> IconBadge(color = Color(0xFFE8453C)) {
                    Icon(Icons.Rounded.Alarm, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: alarm
                }
                QuickActionType.MAPS -> IconBadge(color = Color(0xFF25B871)) {
                    Icon(Icons.Rounded.Map, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: map
                }
                QuickActionType.YOUTUBE -> IconBadge(color = Color(0xFFE8453C)) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: play
                }
                QuickActionType.PLAY_MUSIC -> IconBadge(color = Color(0xFF197E70)) {
                    Icon(Icons.Rounded.MusicNote, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: music
                }
                QuickActionType.TRANSLATE -> IconBadge(color = Color(0xFF387AFF)) {
                    Icon(Icons.Rounded.Translate, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: translate
                }
                QuickActionType.NOTE -> IconBadge(color = Color(0xFFF59E1B)) {
                    Icon(Icons.Rounded.NoteAdd, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: note
                }
                QuickActionType.OPEN_URL -> IconBadge(color = Color(0xFF387AFF)) {
                    Icon(Icons.Rounded.Language, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: language
                }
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
        is SpotlightResult.IntelligenceItem -> {
            val ctx = LocalContext.current
            var thumb by remember(item.id) { mutableStateOf<Bitmap?>(null) }
            LaunchedEffect(item.id) {
                if (item.isMedia && item.uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    thumb = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { ctx.contentResolver.loadThumbnail(item.uri, Size(128, 128), null) }.getOrNull()
                    }
                }
            }
            val bmp = thumb
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = item.title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(OneUiShapes.Mini),
                )
            } else {
                IconBadge(color = Color(0xFF5B6CE2)) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFFCFCFF), modifier = Modifier.size(18.dp)) // ONEUI-FALLBACK: sparkle
                }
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
