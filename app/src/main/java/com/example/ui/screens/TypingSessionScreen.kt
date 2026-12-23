package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.ActiveSessionConfig
import com.example.domain.AppSettings
import com.example.domain.DraftSession
import com.example.domain.KeyboardLayout
import com.example.domain.TypingMetrics
import com.example.ui.components.VisualKeyboardGuide
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.TypingColors
import com.example.ui.theme.typingFontFamilyById
import com.example.utils.KeyboardConnectionState
import com.example.utils.SoundFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TypingSessionScreen(
    config: ActiveSessionConfig,
    resumeDraft: DraftSession?,
    settings: AppSettings,
    keyboardState: KeyboardConnectionState,
    soundFeedback: SoundFeedback,
    onRetryKeyboard: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleKeyboardGuide: () -> Unit,
    onSaveDraft: (DraftSession) -> Unit,
    onExit: () -> Unit,
    onComplete: (
        wpm: Int,
        rawWpm: Int,
        accuracy: Double,
        errorCount: Int,
        charCount: Int,
        durationSeconds: Int,
        keyAttempts: Map<Char, Int>,
        keyErrors: Map<Char, MutableMap<Char, Int>>,
    ) -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val focusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var pageIndex by remember { mutableIntStateOf(resumeDraft?.pageIndex ?: 0) }
    val currentText = config.pages.getOrElse(pageIndex) { config.pages.firstOrNull().orEmpty() }

    // High-speed mutable buffer avoids allocating full copy Strings on every keystroke.
    val typedBuffer = remember(config.sourceId, pageIndex) {
        StringBuilder(if (resumeDraft != null && pageIndex == resumeDraft.pageIndex) resumeDraft.typedText else "")
    }
    var typedLen by remember { mutableIntStateOf(typedBuffer.length) }
    var typedRevision by remember { mutableIntStateOf(0) }

    var uncorrectedCount by remember {
        mutableIntStateOf(
            if (resumeDraft != null) {
                val t = resumeDraft.typedText
                val src = config.pages.getOrElse(resumeDraft.pageIndex) { "" }
                var errs = 0
                for (i in 0 until minOf(t.length, src.length)) {
                    if (t[i] != src[i]) errs++
                }
                errs
            } else 0
        )
    }

    var totalKeystrokes by remember { mutableIntStateOf(resumeDraft?.typedText?.length ?: 0) }
    var correctKeystrokes by remember {
        mutableIntStateOf(
            if (resumeDraft != null) {
                val t = resumeDraft.typedText
                val src = config.pages.getOrElse(resumeDraft.pageIndex) { "" }
                var ok = 0
                for (i in 0 until minOf(t.length, src.length)) {
                    if (t[i] == src[i]) ok++
                }
                ok
            } else 0
        )
    }
    var errorCount by remember { mutableIntStateOf(resumeDraft?.errorCount ?: 0) }
    var elapsedSeconds by remember { mutableIntStateOf(resumeDraft?.elapsedSeconds ?: 0) }
    var started by remember { mutableStateOf(resumeDraft != null) }
    var finished by remember { mutableStateOf(false) }
    var hardwareKeyDetected by remember { mutableStateOf(keyboardState.isConnected) }
    var showOtgPrompt by remember { mutableStateOf(false) }
    var touchFallbackEnabled by remember { mutableStateOf(false) }
    var lastPressedKeyId by remember { mutableStateOf<String?>(null) }

    // Per-page cumulative totals for multi-page stories (plain non-observable collections)
    var cumulativeChars by remember { mutableIntStateOf(0) }
    var cumulativeUncorrected by remember { mutableIntStateOf(0) }
    var cumulativeKeystrokes by remember { mutableIntStateOf(0) }
    var cumulativeCorrectKeys by remember { mutableIntStateOf(0) }
    var cumulativeErrors by remember { mutableIntStateOf(0) }
    val keyAttempts = remember { HashMap<Char, Int>(64) }
    val keyErrors = remember { HashMap<Char, MutableMap<Char, Int>>(32) }
    val totalSessionChars = remember(config.pages) { config.pages.sumOf { it.length }.coerceAtLeast(1) }

    val allowBackspaceNow = settings.allowBackspace && !config.forceDisableBackspace
    val typingFont = remember(settings.typingFontFamily) { typingFontFamilyById(settings.typingFontFamily) }

    // Reusable cached SpanStyles — zero allocation during rapid typing
    val correctColor = if (isDark) TypingColors.SuccessDark else TypingColors.SuccessLight
    val errorColor = if (isDark) TypingColors.ErrorDark else TypingColors.ErrorLight
    val errorBg = if (isDark) TypingColors.ErrorBgDark else TypingColors.ErrorBgLight
    val caretColor = if (isDark) TypingColors.CaretDark else TypingColors.CaretLight
    val caretBg = if (isDark) TypingColors.CaretBgDark else TypingColors.CaretBgLight
    val pendingColor = if (isDark) TypingColors.PendingDark else TypingColors.PendingLight

    val correctStyle = remember(correctColor) { SpanStyle(color = correctColor) }
    val errorStyle = remember(errorColor, errorBg) {
        SpanStyle(color = errorColor, background = errorBg, fontWeight = FontWeight.Bold)
    }
    val caretStyle = remember(caretColor, caretBg) {
        SpanStyle(
            color = caretColor,
            background = caretBg,
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline,
        )
    }
    val pendingStyle = remember(pendingColor) { SpanStyle(color = pendingColor) }

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    fun restoreFocus() {
        runCatching { focusRequester.requestFocus() }
    }

    fun finishSessionNow() {
        if (finished) return
        finished = true
        val finalElapsed = elapsedSeconds.coerceAtLeast(1)
        val totalTyped = cumulativeChars + typedBuffer.length
        val totalKeys = cumulativeKeystrokes + totalKeystrokes
        val totalCorrect = cumulativeCorrectKeys + correctKeystrokes
        val totalErrs = cumulativeErrors + errorCount
        val totalUncorrected = cumulativeUncorrected + uncorrectedCount
        val netWpm = TypingMetrics.calculateNetWpm(totalTyped, totalUncorrected, finalElapsed.toDouble())
        val rawWpm = TypingMetrics.calculateRawWpm(totalKeys, finalElapsed.toDouble())
        val acc = TypingMetrics.calculateAccuracy(totalCorrect, totalKeys)
        onComplete(netWpm, rawWpm, acc, totalErrs, totalTyped, finalElapsed, keyAttempts.toMap(), keyErrors)
    }

    fun handleChar(ch: Char) {
        if (finished || currentText.isEmpty()) return
        if (!started) started = true
        val idx = typedBuffer.length
        if (idx >= currentText.length) return

        val expected = currentText[idx]
        totalKeystrokes++
        keyAttempts[expected] = (keyAttempts[expected] ?: 0) + 1

        if (ch == expected) {
            correctKeystrokes++
            typedBuffer.append(ch)
            typedLen = typedBuffer.length
            typedRevision++
            if (settings.soundEnabled) soundFeedback.playClick()
            lastPressedKeyId = KeyboardLayout.hintForChar(ch)?.primaryKeyId
        } else {
            errorCount++
            val inner = keyErrors.getOrPut(expected) { HashMap() }
            inner[ch] = (inner[ch] ?: 0) + 1
            if (settings.soundEnabled) soundFeedback.playError()
            lastPressedKeyId = KeyboardLayout.hintForChar(ch)?.primaryKeyId
            if (!settings.stopOnError) {
                typedBuffer.append(ch)
                uncorrectedCount++
                typedLen = typedBuffer.length
                typedRevision++
            }
        }

        if (typedBuffer.length >= currentText.length) {
            if (pageIndex < config.pages.lastIndex) {
                cumulativeChars += typedBuffer.length
                cumulativeUncorrected += uncorrectedCount
                cumulativeKeystrokes += totalKeystrokes
                cumulativeCorrectKeys += correctKeystrokes
                cumulativeErrors += errorCount
                pageIndex++
                typedBuffer.setLength(0)
                typedLen = 0
                uncorrectedCount = 0
                totalKeystrokes = 0
                correctKeystrokes = 0
                errorCount = 0
                typedRevision++
                coroutineScope.launch { scrollState.scrollTo(0) }
            } else {
                finishSessionNow()
            }
        }
    }

    fun handleBackspace() {
        if (finished || !allowBackspaceNow || typedBuffer.isEmpty()) return
        val lastIdx = typedBuffer.length - 1
        val removed = typedBuffer[lastIdx]
        if (lastIdx < currentText.length && removed != currentText[lastIdx]) {
            uncorrectedCount = (uncorrectedCount - 1).coerceAtLeast(0)
        }
        typedBuffer.deleteCharAt(lastIdx)
        typedLen = typedBuffer.length
        typedRevision++
        lastPressedKeyId = "BACKSPACE"
        if (settings.soundEnabled) soundFeedback.playClick()
    }

    fun saveDraftIfNeeded() {
        if (!finished && started && typedBuffer.isNotEmpty()) {
            onSaveDraft(
                DraftSession(
                    mode = config.mode.name,
                    sourceId = config.sourceId,
                    title = config.title,
                    pageIndex = pageIndex,
                    text = currentText,
                    typedText = typedBuffer.toString(),
                    elapsedSeconds = elapsedSeconds,
                    errorCount = errorCount,
                )
            )
        }
    }

    BackHandler {
        saveDraftIfNeeded()
        onExit()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                saveDraftIfNeeded()
            } else if (event == Lifecycle.Event.ON_RESUME) {
                restoreFocus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) { restoreFocus() }

    LaunchedEffect(keyboardState.isConnected) {
        if (keyboardState.isConnected) {
            hardwareKeyDetected = true
            showOtgPrompt = false
            restoreFocus()
        }
    }

    LaunchedEffect(Unit) {
        delay(5000)
        if (!hardwareKeyDetected && !touchFallbackEnabled && typedLen == 0) {
            showOtgPrompt = true
        }
    }

    LaunchedEffect(started, finished) {
        while (started && !finished) {
            delay(1000)
            elapsedSeconds++
            if (config.timeLimitSeconds > 0 && elapsedSeconds >= config.timeLimitSeconds) {
                finishSessionNow()
            }
        }
    }

    // Smooth auto-scroll so the active typing line always stays comfortably inside view.
    LaunchedEffect(typedLen, textLayoutResult) {
        val layout = textLayoutResult ?: return@LaunchedEffect
        val maxIdx = (layout.layoutInput.text.length - 1).coerceAtLeast(0)
        if (maxIdx == 0) return@LaunchedEffect
        val clamped = typedLen.coerceIn(0, maxIdx)
        val lineTop = layout.getLineTop(layout.getLineForOffset(clamped)).toInt()
        val targetScroll = (lineTop - 160).coerceIn(0, scrollState.maxValue)
        if (kotlin.math.abs(scrollState.value - targetScroll) > 40) {
            scrollState.scrollTo(targetScroll)
        }
    }

    // Build contiguous-run AnnotatedString (typically 3-15 spans instead of 1 per character!)
    val annotated = remember(currentText, typedRevision, correctStyle, errorStyle, caretStyle, pendingStyle) {
        buildRunAnnotatedString(
            target = currentText,
            typed = typedBuffer,
            correctStyle = correctStyle,
            errorStyle = errorStyle,
            caretStyle = caretStyle,
            pendingStyle = pendingStyle,
        )
    }

    val liveChars = cumulativeChars + typedLen
    val liveKeystrokes = cumulativeKeystrokes + totalKeystrokes
    val liveCorrectKeys = cumulativeCorrectKeys + correctKeystrokes
    val liveErrors = cumulativeErrors + errorCount
    val liveUncorrected = cumulativeUncorrected + uncorrectedCount
    val liveWpm = TypingMetrics.calculateNetWpm(liveChars, liveUncorrected, elapsedSeconds.toDouble())
    val liveRawWpm = TypingMetrics.calculateRawWpm(liveKeystrokes, elapsedSeconds.toDouble())
    val liveAccuracy = TypingMetrics.calculateAccuracy(liveCorrectKeys, liveKeystrokes)
    val displayTime = if (config.timeLimitSeconds > 0) {
        TypingMetrics.formatDuration((config.timeLimitSeconds - elapsedSeconds).coerceAtLeast(0))
    } else {
        TypingMetrics.formatDuration(elapsedSeconds)
    }

    val nextChar = currentText.getOrNull(typedLen)
    val nextHint = remember(nextChar) { KeyboardLayout.hintForChar(nextChar) }
    val overallProgress = (liveChars.toFloat() / totalSessionChars.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .focusRequester(focusRequester)
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { restoreFocus() }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val nativeEvent = keyEvent.nativeKeyEvent

                hardwareKeyDetected = true
                showOtgPrompt = false

                when (keyEvent.key) {
                    Key.Backspace -> {
                        // Allow holding Backspace smoothly to delete; ignore repeats for character keys.
                        handleBackspace()
                        true
                    }
                    Key.ShiftLeft, Key.ShiftRight, Key.CapsLock, Key.CtrlLeft, Key.CtrlRight,
                    Key.AltLeft, Key.AltRight, Key.MetaLeft, Key.MetaRight, Key.Escape -> false
                    else -> {
                        if (nativeEvent.repeatCount > 0) return@onPreviewKeyEvent true
                        when (keyEvent.key) {
                            Key.Enter, Key.NumPadEnter -> {
                                handleChar('\n')
                                true
                            }
                            Key.Tab -> {
                                handleChar('\t')
                                true
                            }
                            Key.Spacebar -> {
                                handleChar(' ')
                                true
                            }
                            else -> {
                                val unicode = nativeEvent.getUnicodeChar(nativeEvent.metaState)
                                if (unicode in 32..126) {
                                    handleChar(unicode.toChar())
                                    true
                                } else {
                                    false
                                }
                            }
                        }
                    }
                }
            },
    ) {
        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    saveDraftIfNeeded()
                    onExit()
                },
                modifier = Modifier.testTag("typing_back_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = config.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                val sub = if (config.pages.size > 1) {
                    "Page ${pageIndex + 1} of ${config.pages.size}  •  ${config.subtitle}"
                } else config.subtitle
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            IconButton(
                onClick = {
                    onToggleSound()
                    restoreFocus()
                },
                modifier = Modifier.testTag("toggle_sound_button"),
            ) {
                Icon(
                    if (settings.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = "Toggle typing sound",
                )
            }
            IconButton(
                onClick = {
                    onToggleKeyboardGuide()
                    restoreFocus()
                },
                modifier = Modifier.testTag("toggle_keyboard_button"),
            ) {
                Icon(
                    if (settings.showKeyboardGuide) Icons.Rounded.Keyboard else Icons.Rounded.KeyboardHide,
                    contentDescription = "Toggle keyboard guide",
                )
            }
        }

        LinearProgressIndicator(
            progress = { overallProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
        )

        // Live Stats Strip
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LiveMetric("WPM", "$liveWpm", MaterialTheme.colorScheme.primary)
                LiveMetric("RAW", "$liveRawWpm", MaterialTheme.colorScheme.onSurfaceVariant)
                LiveMetric("ACC", "${liveAccuracy.toInt()}%", MaterialTheme.colorScheme.secondary)
                LiveMetric("ERR", "$liveErrors", if (liveErrors > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                LiveMetric("TIME", displayTime, MaterialTheme.colorScheme.tertiary)
                LiveMetric("CHR", "$liveChars", MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // OTG Prompt Banner
        AnimatedVisibility(visible = showOtgPrompt && !touchFallbackEnabled) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Usb,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Connect keyboard via OTG",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "No hardware key press detected yet. Plug in a USB OTG or Bluetooth keyboard, or tap below to use on-screen keys.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onRetryKeyboard()
                                restoreFocus()
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("otg_prompt_retry"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Retry")
                        }
                        Button(
                            onClick = {
                                touchFallbackEnabled = true
                                showOtgPrompt = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("otg_prompt_touch"),
                        ) {
                            Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Use Touch Keys")
                        }
                    }
                }
            }
        }

        // Practice Text Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = annotated,
                        fontFamily = typingFont,
                        fontSize = settings.typingFontSizeSp.sp,
                        lineHeight = (settings.typingFontSizeSp * 1.55f).sp,
                        letterSpacing = 0.4.sp,
                        onTextLayout = { textLayoutResult = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("typing_passage_text"),
                    )

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (settings.stopOnError) {
                            SmallModeTag("Stop-on-error ON")
                        }
                        if (!allowBackspaceNow) {
                            SmallModeTag("No Backspace")
                        }
                        if (touchFallbackEnabled) {
                            SmallModeTag("Touch keys active")
                        } else if (!started) {
                            Text(
                                text = "Start typing any key to begin timer",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Visual On-Screen Keyboard Guide
        if (settings.showKeyboardGuide || touchFallbackEnabled) {
            VisualKeyboardGuide(
                hint = nextHint,
                lastPressedKeyId = lastPressedKeyId,
                showFingerHints = settings.showFingerHints,
                interactive = true,
                onVirtualKeyPress = { ch ->
                    touchFallbackEnabled = true
                    showOtgPrompt = false
                    handleChar(ch)
                },
                onVirtualBackspace = { handleBackspace() },
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

/**
 * Builds an AnnotatedString by grouping consecutive matching / error / pending characters
 * into single SpanStyle runs. For a 3,000-character timed test this cuts span objects
 * from ~3,000 down to ~5-15, keeping fast 100+ WPM typing silky smooth with zero jank.
 */
private fun buildRunAnnotatedString(
    target: String,
    typed: CharSequence,
    correctStyle: SpanStyle,
    errorStyle: SpanStyle,
    caretStyle: SpanStyle,
    pendingStyle: SpanStyle,
): AnnotatedString {
    val builder = AnnotatedString.Builder(target.length)
    val typedCount = minOf(typed.length, target.length)

    var i = 0
    while (i < typedCount) {
        val isCorrect = typed[i] == target[i]
        val start = i
        i++
        while (i < typedCount && (typed[i] == target[i]) == isCorrect) {
            i++
        }
        val segStart = builder.length
        if (isCorrect) {
            builder.append(target, start, i)
            builder.addStyle(correctStyle, segStart, builder.length)
        } else {
            for (k in start until i) {
                val ch = target[k]
                builder.append(if (ch == ' ') '\u00B7' else ch)
            }
            builder.addStyle(errorStyle, segStart, builder.length)
        }
    }

    // Current caret character
    if (typedCount < target.length) {
        val caretStart = builder.length
        val c = target[typedCount]
        builder.append(if (c == ' ') '\u2423' else c)
        builder.addStyle(caretStyle, caretStart, builder.length)

        // Pending tail as ONE single span
        if (typedCount + 1 < target.length) {
            val tailStart = builder.length
            builder.append(target, typedCount + 1, target.length)
            builder.addStyle(pendingStyle, tailStart, builder.length)
        }
    }

    return builder.toAnnotatedString()
}

@Composable
private fun LiveMetric(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SmallModeTag(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
