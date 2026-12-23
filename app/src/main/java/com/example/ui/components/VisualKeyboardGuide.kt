package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.FingerZone
import com.example.domain.KeyErrorStat
import com.example.domain.KeySpec
import com.example.domain.KeyTargetHint
import com.example.domain.KeyboardLayout
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.TypingColors

@Composable
fun fingerZoneColor(zone: FingerZone): Color {
    val dark = LocalIsDarkTheme.current
    return when (zone) {
        FingerZone.LEFT_PINKY -> if (dark) TypingColors.LeftPinkyDark else TypingColors.LeftPinkyLight
        FingerZone.LEFT_RING -> if (dark) TypingColors.LeftRingDark else TypingColors.LeftRingLight
        FingerZone.LEFT_MIDDLE -> if (dark) TypingColors.LeftMiddleDark else TypingColors.LeftMiddleLight
        FingerZone.LEFT_INDEX -> if (dark) TypingColors.LeftIndexDark else TypingColors.LeftIndexLight
        FingerZone.RIGHT_INDEX -> if (dark) TypingColors.RightIndexDark else TypingColors.RightIndexLight
        FingerZone.RIGHT_MIDDLE -> if (dark) TypingColors.RightMiddleDark else TypingColors.RightMiddleLight
        FingerZone.RIGHT_RING -> if (dark) TypingColors.RightRingDark else TypingColors.RightRingLight
        FingerZone.RIGHT_PINKY -> if (dark) TypingColors.RightPinkyDark else TypingColors.RightPinkyLight
        FingerZone.THUMB -> if (dark) TypingColors.ThumbDark else TypingColors.ThumbLight
    }
}

private val keyCapShape = RoundedCornerShape(7.dp)
private val hintPillShape = RoundedCornerShape(8.dp)
private val boardShape = RoundedCornerShape(18.dp)

/**
 * High-speed visual on-screen ANSI QWERTY keyboard with color-coded finger zones.
 * Uses instant state updates (zero per-key color tween animations) and keyed caps so
 * only the 1-2 keys whose highlight changes recompose during fast typing.
 */
@Composable
fun VisualKeyboardGuide(
    hint: KeyTargetHint?,
    lastPressedKeyId: String?,
    showFingerHints: Boolean,
    interactive: Boolean,
    onVirtualKeyPress: (Char) -> Unit,
    onVirtualBackspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetPrimary = hint?.primaryKeyId
    val targetShift = hint?.shiftKeyId

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = boardShape,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (showFingerHints && hint != null) {
                val hintColor = fingerZoneColor(hint.finger)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(hintColor)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Use ${hint.finger.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Surface(
                        color = hintColor.copy(alpha = 0.16f),
                        shape = hintPillShape,
                    ) {
                        Text(
                            text = "Next: ${hint.displayLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = hintColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            KeyboardLayout.allRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    row.forEach { spec ->
                        key(spec.id) {
                            val isTarget = targetPrimary == spec.id || targetShift == spec.id
                            val isLastPressed = lastPressedKeyId == spec.id
                            val needsShiftHere = hint?.needsShift == true && targetPrimary == spec.id
                            KeyCap(
                                spec = spec,
                                isTarget = isTarget,
                                isLastPressed = isLastPressed,
                                showFingerColors = showFingerHints,
                                interactive = interactive,
                                onClick = remember(spec, needsShiftHere, interactive) {
                                    {
                                        if (interactive) {
                                            when (spec.id) {
                                                "BACKSPACE" -> onVirtualBackspace()
                                                "SPACE" -> onVirtualKeyPress(' ')
                                                "ENTER" -> onVirtualKeyPress('\n')
                                                "TAB" -> onVirtualKeyPress('\t')
                                                "CAPS", "LSHIFT", "RSHIFT" -> Unit
                                                else -> {
                                                    val ch = if (needsShiftHere) {
                                                        spec.shiftLabel?.firstOrNull() ?: spec.id.first().uppercaseChar()
                                                    } else {
                                                        spec.id.first()
                                                    }
                                                    onVirtualKeyPress(ch)
                                                }
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.weight(spec.weight),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyCap(
    spec: KeySpec,
    isTarget: Boolean,
    isLastPressed: Boolean,
    showFingerColors: Boolean,
    interactive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoneColor = fingerZoneColor(spec.finger)
    val bgColor = when {
        isTarget -> zoneColor
        isLastPressed -> MaterialTheme.colorScheme.primaryContainer
        showFingerColors -> zoneColor.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surface
    }
    val contentColor = if (isTarget) Color.White else MaterialTheme.colorScheme.onSurface
    val borderColor = when {
        isTarget -> zoneColor
        showFingerColors -> zoneColor.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val isSpecial = spec.id.length > 1
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(keyCapShape)
            .background(bgColor)
            .border(if (isTarget) 2.dp else 1.dp, borderColor, keyCapShape)
            .let { if (interactive) it.clickable(onClick = onClick) else it },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (spec.shiftLabel != null && !isSpecial) {
                Text(
                    text = spec.shiftLabel,
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    color = contentColor.copy(alpha = 0.6f),
                    fontFamily = JetBrainsMonoFontFamily,
                )
            }
            Text(
                text = spec.primaryLabel,
                fontSize = if (isSpecial) 9.sp else 11.sp,
                lineHeight = 12.sp,
                fontWeight = if (isTarget || !isSpecial) FontWeight.Bold else FontWeight.Medium,
                fontFamily = JetBrainsMonoFontFamily,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
            if (spec.id == "f" || spec.id == "j") {
                Box(
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .width(8.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(contentColor.copy(alpha = 0.7f))
                )
            }
        }
    }
}

/**
 * Keyboard Heatmap showing historical error rate per key for the Reports screen.
 */
@Composable
fun KeyboardHeatmap(
    keyStats: List<KeyErrorStat>,
    modifier: Modifier = Modifier,
) {
    val statMap = remember(keyStats) { keyStats.associateBy { it.key.lowercase() } }
    val letterRows = remember {
        listOf(
            KeyboardLayout.row1.drop(1).dropLast(1),
            KeyboardLayout.row2.drop(1).dropLast(1),
            KeyboardLayout.row3.drop(1).dropLast(1),
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        letterRows.forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = (rowIndex * 10).dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.forEach { spec ->
                    val stat = statMap[spec.id.lowercase()]
                    val bgColor = when {
                        stat == null || stat.attempts < 2 -> MaterialTheme.colorScheme.surfaceVariant
                        stat.errorRate >= 0.15f -> TypingColors.HeatHigh.copy(alpha = 0.85f)
                        stat.errorRate >= 0.06f -> TypingColors.HeatMed.copy(alpha = 0.80f)
                        else -> TypingColors.HeatLow.copy(alpha = 0.72f)
                    }
                    val fgColor = if (stat == null || stat.attempts < 2) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else Color.White

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(keyCapShape)
                            .background(bgColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = spec.primaryLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = fgColor,
                            )
                            if (stat != null && stat.attempts >= 2) {
                                Text(
                                    text = "${(stat.errorRate * 100).toInt()}%",
                                    fontSize = 8.sp,
                                    color = fgColor.copy(alpha = 0.9f),
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot(TypingColors.HeatLow, "Low (<6%)")
            LegendDot(TypingColors.HeatMed, "Moderate (6-14%)")
            LegendDot(TypingColors.HeatHigh, "Weak (15%+)")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
