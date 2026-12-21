package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AchievementEntity
import com.example.data.SessionEntity
import com.example.domain.Achievements
import com.example.domain.KeyErrorStat
import com.example.domain.TypingMetrics
import com.example.ui.components.KeyboardHeatmap
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TypingColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportsScreen(
    sessions: List<SessionEntity>,
    keyStats: List<KeyErrorStat>,
    unlockedAchievements: List<AchievementEntity>,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onImportJson: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var filterIndex by rememberSaveable { mutableIntStateOf(2) } // 0=7d, 1=30d, 2=All
    val filterLabels = listOf("7 Days", "30 Days", "All Time")
    val now = remember { System.currentTimeMillis() }

    val filteredSessions = remember(sessions, filterIndex) {
        val cutoff = when (filterIndex) {
            0 -> now - 7L * 86_400_000L
            1 -> now - 30L * 86_400_000L
            else -> 0L
        }
        sessions.filter { it.timestamp >= cutoff }
    }
    val topMissed = remember(keyStats) {
        keyStats.filter { it.errors > 0 }.sortedByDescending { it.errorRate }.take(6)
    }
    val unlockedSet = remember(unlockedAchievements) { unlockedAchievements.map { it.id }.toSet() }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Range filters + backup buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        filterLabels.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = filterIndex == idx,
                                onClick = { filterIndex = idx },
                                label = { Text(label) },
                                modifier = Modifier.testTag("reports_filter_$idx"),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onExportJson,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_json_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("JSON")
                        }
                        OutlinedButton(
                            onClick = onExportCsv,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_csv_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                        OutlinedButton(
                            onClick = onImportJson,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_json_button"),
                        ) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import")
                        }
                    }
                }
            }

            // WPM & Accuracy Line Chart
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("WPM & Accuracy Trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        if (filteredSessions.size < 2) {
                            EmptyChartNotice("Complete at least 2 sessions in this range to plot your speed and accuracy trend.")
                        } else {
                            TrendLineChart(
                                sessions = filteredSessions.reversed().takeLast(24),
                                wpmColor = MaterialTheme.colorScheme.primary,
                                accColor = MaterialTheme.colorScheme.secondary,
                                gridColor = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                MiniLegend(MaterialTheme.colorScheme.primary, "Net WPM")
                                MiniLegend(MaterialTheme.colorScheme.secondary, "Accuracy %")
                            }
                        }
                    }
                }
            }

            // Most-missed keys bar chart
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Most-Missed Keys", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        if (topMissed.isEmpty()) {
                            EmptyChartNotice("No key errors recorded yet. Start typing to build your weak-key breakdown.")
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                topMissed.forEach { stat ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = stat.key.uppercase(),
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(16.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(stat.errorRate.coerceAtLeast(0.05f))
                                                    .height(16.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        if (stat.errorRate >= 0.15f) TypingColors.HeatHigh else TypingColors.HeatMed
                                                    )
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "${(stat.errorRate * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.width(38.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Keyboard Heatmap
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Keyboard Error Heatmap", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        KeyboardHeatmap(keyStats = keyStats)
                    }
                }
            }

            // Achievements Grid
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Achievements", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${unlockedSet.size}/${Achievements.all.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Achievements.all.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { badge ->
                                    val unlocked = badge.id in unlockedSet
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .alpha(if (unlocked) 1f else 0.45f),
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (unlocked) {
                                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                Icons.Rounded.EmojiEvents,
                                                contentDescription = null,
                                                tint = if (unlocked) TypingColors.GoldStar else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    badge.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    badge.description,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Recent Sessions History
            item {
                Text("Recent Sessions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (filteredSessions.isEmpty()) {
                item {
                    EmptyChartNotice("Your completed typing sessions will appear here.")
                }
            } else {
                items(filteredSessions.take(15), key = { it.id }) { s ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    s.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${dateFmt.format(Date(s.timestamp))} • ${TypingMetrics.formatDuration(s.durationSeconds)} • ${s.errorCount} err",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${s.wpm} WPM",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    "${"%.1f".format(s.accuracy)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun TrendLineChart(
    sessions: List<SessionEntity>,
    wpmColor: Color,
    accColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier,
) {
    val maxWpm = (sessions.maxOfOrNull { it.wpm } ?: 40).coerceAtLeast(30).toFloat()
    Canvas(modifier = modifier.padding(top = 8.dp, bottom = 8.dp, start = 4.dp, end = 4.dp)) {
        val w = size.width
        val h = size.height
        // Horizontal guide lines
        for (i in 0..3) {
            val y = h * (i / 3f)
            drawLine(gridColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        val stepX = if (sessions.size <= 1) w else w / (sessions.size - 1).toFloat()

        val wpmPath = Path()
        val accPath = Path()
        sessions.forEachIndexed { idx, s ->
            val x = idx * stepX
            val wpmY = h - ((s.wpm / maxWpm).coerceIn(0f, 1f) * h)
            val accY = h - ((s.accuracy.toFloat() / 100f).coerceIn(0f, 1f) * h)
            if (idx == 0) {
                wpmPath.moveTo(x, wpmY)
                accPath.moveTo(x, accY)
            } else {
                wpmPath.lineTo(x, wpmY)
                accPath.lineTo(x, accY)
            }
            drawCircle(wpmColor, radius = 3.5.dp.toPx(), center = Offset(x, wpmY))
            drawCircle(accColor, radius = 3.dp.toPx(), center = Offset(x, accY))
        }
        drawPath(wpmPath, color = wpmColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        drawPath(accPath, color = accColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun MiniLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyChartNotice(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Rounded.Insights,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
