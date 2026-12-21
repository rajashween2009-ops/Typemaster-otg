package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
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
    val lifecycleOwner = LocalLifecycleOwner.current

    var pageIndex by remember { mutableIntStateOf(resumeDraft?.pageIndex ?: 0) }
    val currentText = config.pages.getOrElse(pageIndex) { config.pages.firstOrNull().orEmpty() }
    var typedText by remember { mutableStateOf(resumeDraft?.typedText.orEmpty()) }
    var totalKeystrokes by remember { mutableIntStateOf(resumeDraft?.typedText?.length ?: 0) }
    var correctKeystrokes by remember {
        mutableIntStateOf(
            resumeDraft?.let { d ->
                d.typedText.indices.count { i -> i < d.text.length && d.typedText[i] == d.text[i] }
            } ?: 0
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

    // Per-page cumulative totals for multi-page stories
    var cumulativeChars by remember { mutableIntStateOf(0) }
    var cumulativeKeystrokes by remember { mutableIntStateOf(0) }
    var cumulativeCorrectKeys by remember { mutableIntStateOf(0) }
    var cumulativeErrors by remember { mutableIntStateOf(0) }
    val keyAttempts = remember { mutableStateMapOf<Char, Int>() }
    val keyErrors = remember { mutableMapOf<Char, MutableMap<Char, Int>>() }

    val allowBackspaceNow = settings.allowBackspace && !config.forceDisableBackspace
    val typingFont = remember(settings.typingFontFamily) { typingFontFamilyById(settings.typingFontFamily) }

    fun finishSessionNow() {
        if (finished) return
        finished = true
        val finalElapsed = elapsedSeconds.coerceAtLeast(1)
        val totalTyped = cumulativeChars + typedText.length
        val totalKeys = cumulativeKeystrokes + totalKeystrokes
        val totalCorrect = cumulativeCorrectKeys + correctKeystrokes
        val totalErrs = cumulativeErrors + errorCount
        val uncorrected = typedText.indices.count { i -> i < currentText.length && typedText[i] != currentText[i] }
        val netWpm = TypingMetrics.calculateNetWpm(totalTyped, uncorrected, finalElapsed.toDouble())
        val rawWpm = TypingMetrics.calculateRawWpm(totalKeys, finalElapsed.toDouble())
        val acc = TypingMetrics.calculateAccuracy(totalCorrect, totalKeys)
        onComplete(netWpm, rawWpm, acc, totalErrs, totalTyped, finalElapsed, keyAttempts.toMap(), keyErrors)
    }

    fun handleChar(ch: Char) {
        if (finished || currentText.isEmpty()) return
        if (!started) started = true
        if (typedText.length >= currentText.length) return

        val expected = currentText[typedText.length]
        totalKeystrokes++
        keyAttempts[expected] = (keyAttempts[expected] ?: 0) + 1

        if (ch == expected) {
            correctKeystrokes++
            typedText += ch
            if (settings.soundEnabled) soundFeedback.playClick()
            lastPressedKeyId = KeyboardLayout.hintForChar(ch)?.primaryKeyId
        } else {
            errorCount++
            val inner = keyErrors.getOrPut(expected) { mutableMapOf() }
            inner[ch] = (inner[ch] ?: 0) + 1
            if (settings.soundEnabled) soundFeedback.playError()
            lastPressedKeyId = KeyboardLayout.hintForChar(ch)?.primaryKeyId
            if (!settings.stopOnError) {
                typedText += ch
            }
        }

        // Advance page or complete session
        if (typedText.length >= currentText.length) {
            if (pageIndex < config.pages.lastIndex) {
                cumulativeChars += typedText.length
                cumulativeKeystrokes += totalKeystrokes
                cumulativeCorrectKeys += correctKeystrokes
                cumulativeErrors += errorCount
                pageIndex++
                typedText = ""
                totalKeystrokes = 0
                correctKeystrokes = 0
                errorCount = 0
            } else {
                finishSessionNow()
            }
        }
    }

    fun handleBackspace() {
        if (finished || !allowBackspaceNow || typedText.isEmpty()) return
        typedText = typedText.dropLast(1)
        lastPressedKeyId = "BACKSPACE"
        if (settings.soundEnabled) soundFeedback.playClick()
    }

    fun saveDraftIfNeeded() {
        if (!finished && started && typedText.isNotEmpty()) {
            onSaveDraft(
                DraftSession(
                    mode = config.mode.name,
                    sourceId = config.sourceId,
                    title = config.title,
                    pageIndex = pageIndex,
                    text = currentText,
                    typedText = typedText,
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

    // Save draft automatically when app goes to background (pause/resume handling)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                saveDraftIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Focus root container for hardware key events
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    // Monitor hardware keyboard detection + 5 second OTG prompt
    LaunchedEffect(keyboardState.isConnected) {
        if (keyboardState.isConnected) {
            hardwareKeyDetected = true
            showOtgPrompt = false
        }
    }
    LaunchedEffect(Unit) {
        delay(5000)
        if (!hardwareKeyDetected && !touchFallbackEnabled && typedText.isEmpty()) {
            showOtgPrompt = true
        }
    }

    // Timer loop
    LaunchedEffect(started, finished) {
        while (started && !finished) {
            delay(1000)
            elapsedSeconds++
            if (config.timeLimitSeconds > 0 && elapsedSeconds >= config.timeLimitSeconds) {
                finishSessionNow()
            }
        }
    }

    // Live Metrics
    val uncorrectedCount = typedText.indices.count { i -> i < currentText.length && typedText[i] != currentText[i] }
    val liveChars = cumulativeChars + typedText.length
    val liveKeystrokes = cumulativeKeystrokes + totalKeystrokes
    val liveCorrectKeys = cumulativeCorrectKeys + correctKeystrokes
    val liveErrors = cumulativeErrors + errorCount
    val liveWpm = TypingMetrics.calculateNetWpm(
        correctChars = liveChars,
        uncorrectedErrors = uncorrectedCount,
        elapsedSeconds = elapsedSeconds.toDouble(),
    )
    val liveRawWpm = TypingMetrics.calculateRawWpm(liveKeystrokes, elapsedSeconds.toDouble())
    val liveAccuracy = TypingMetrics.calculateAccuracy(liveCorrectKeys, liveKeystrokes)
    val displayTime = if (config.timeLimitSeconds > 0) {
        TypingMetrics.formatDuration((config.timeLimitSeconds - elapsedSeconds).coerceAtLeast(0))
    } else {
        TypingMetrics.formatDuration(elapsedSeconds)
    }

    val nextChar = currentText.getOrNull(typedText.length)
    val nextHint = remember(nextChar) { KeyboardLayout.hintForChar(nextChar) }
    val totalSessionChars = config.pages.sumOf { it.length }.coerceAtLeast(1)
    val overallProgress = (liveChars.toFloat() / totalSessionChars.toFloat()).coerceIn(0f, 1f)

    val correctColor = if (isDark) TypingColors.SuccessDark else TypingColors.SuccessLight
    val errorColor = if (isDark) TypingColors.ErrorDark else TypingColors.ErrorLight
    val errorBg = if (isDark) TypingColors.ErrorBgDark else TypingColors.ErrorBgLight
    val caretColor = if (isDark) TypingColors.CaretDark else TypingColors.CaretLight
    val caretBg = if (isDark) TypingColors.CaretBgDark else TypingColors.CaretBgLight
    val pendingColor = if (isDark) TypingColors.PendingDark else TypingColors.PendingLight

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // Ignore auto-repeated key holds
                if (keyEvent.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true

                hardwareKeyDetected = true
                showOtgPrompt = false

                when (keyEvent.key) {
                    Key.Backspace -> {
                        handleBackspace()
                        true
                    }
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
                    Key.ShiftLeft, Key.ShiftRight, Key.CapsLock, Key.CtrlLeft, Key.CtrlRight,
                    Key.AltLeft, Key.AltRight, Key.MetaLeft, Key.MetaRight, Key.Escape -> false
                    else -> {
                        val unicode = keyEvent.utf16CodePoint
                        if (unicode in 32..126) {
                            handleChar(unicode.toChar())
                            true
                        } else {
                            false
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
                if (config.pages.size > 1) {
                    Text(
                        text = "Page ${pageIndex + 1} of ${config.pages.size}  •  ${config.subtitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                } else if (config.subtitle.isNotBlank()) {
                    Text(
                        text = config.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            IconButton(onClick = onToggleSound, modifier = Modifier.testTag("toggle_sound_button")) {
                Icon(
                    if (settings.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = "Toggle typing sound",
                )
            }
            IconButton(onClick = onToggleKeyboardGuide, modifier = Modifier.testTag("toggle_keyboard_button")) {
                Icon(
                    if (settings.showKeyboardGuide) Icons.Rounded.Keyboard else Icons.Rounded.KeyboardHide,
                    contentDescription = "Toggle keyboard guide",
                )
            }
        }

        // Progress Bar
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
                LiveMetric("ACC", "${"%.0f".format(liveAccuracy)}%", MaterialTheme.colorScheme.secondary)
                LiveMetric("ERR", "$liveErrors", if (liveErrors > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                LiveMetric("TIME", displayTime, MaterialTheme.colorScheme.tertiary)
                LiveMetric("CHR", "$liveChars", MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Hardware OTG Prompt Banner (shown if no physical keyboard detected after 5 seconds)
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
                        text = "No hardware key press detected yet. Plug in a USB OTG or Bluetooth keyboard, or tap below to test with the on-screen keys.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onRetryKeyboard()
                                runCatching { focusRequester.requestFocus() }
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
                    val annotated = remember(currentText, typedText, isDark) {
                        buildAnnotatedString {
                            currentText.forEachIndexed { idx, ch ->
                                val displayCh = if (ch == ' ' && idx < typedText.length && typedText[idx] != ch) '·' else ch
                                when {
                                    idx < typedText.length -> {
                                        if (typedText[idx] == ch) {
                                            withStyle(SpanStyle(color = correctColor)) {
                                                append(displayCh)
                                            }
                                        } else {
                                            withStyle(
                                                SpanStyle(
                                                    color = errorColor,
                                                    background = errorBg,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            ) {
                                                append(displayCh)
                                            }
                                        }
                                    }
                                    idx == typedText.length -> {
                                        withStyle(
                                            SpanStyle(
                                                color = caretColor,
                                                background = caretBg,
                                                fontWeight = FontWeight.Bold,
                                                textDecoration = TextDecoration.Underline,
                                            )
                                        ) {
                                            append(if (ch == ' ') '\u2423' else ch)
                                        }
                                    }
                                    else -> {
                                        withStyle(SpanStyle(color = pendingColor)) {
                                            append(ch)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = annotated,
                        fontFamily = typingFont,
                        fontSize = settings.typingFontSizeSp.sp,
                        lineHeight = (settings.typingFontSizeSp * 1.55f).sp,
                        letterSpacing = 0.4.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("typing_passage_text"),
                    )

                    Spacer(Modifier.height(14.dp))
                    // Subtle mode indicators row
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
                interactive = true, // Allows tapping on emulator/touch phones even when OTG isn't plugged in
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
