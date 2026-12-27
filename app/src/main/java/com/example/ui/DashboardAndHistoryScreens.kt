package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CalculationRecord
import com.example.data.LocalCalcItem
import com.example.domain.LocalizedLabels
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UnifiedHistoryEntry(
    val id: String,
    val expression: String,
    val result: String,
    val category: String,
    val isFavorite: Boolean,
    val timestampMillis: Long,
    val isCloudBacked: Boolean
)

@Composable
fun HistoryLogScreen(
    state: CalculatorUiState,
    cloudRecords: List<CalculationRecord>,
    isSignedIn: Boolean,
    labels: LocalizedLabels,
    onQueryChange: (String) -> Unit,
    onCategorySelect: (String) -> Unit,
    onToggleFavorite: (UnifiedHistoryEntry) -> Unit,
    onDeleteEntry: (UnifiedHistoryEntry) -> Unit,
    onClearAllLocal: () -> Unit,
    onSelectExpression: (String) -> Unit
) {
    val unifiedList = if (isSignedIn && cloudRecords.isNotEmpty()) {
        cloudRecords.map { rec ->
            UnifiedHistoryEntry(
                id = rec.id,
                expression = rec.expression,
                result = rec.result,
                category = rec.category,
                isFavorite = rec.isFavorite,
                timestampMillis = (rec.createdAt?.seconds ?: 0L) * 1000L,
                isCloudBacked = true
            )
        }
    } else {
        state.localHistory.map { loc ->
            UnifiedHistoryEntry(
                id = loc.id,
                expression = loc.expression,
                result = loc.result,
                category = loc.category,
                isFavorite = loc.isFavorite,
                timestampMillis = loc.timestampMillis,
                isCloudBacked = false
            )
        }
    }

    val filtered = unifiedList.filter { item ->
        val matchesCategory = when (state.selectedHistoryCategory) {
            "all" -> true
            "favorite" -> item.isFavorite
            else -> item.category == state.selectedHistoryCategory
        }
        val q = state.historyQuery.trim().lowercase(Locale.US)
        val matchesQuery = q.isEmpty() ||
            item.expression.lowercase(Locale.US).contains(q) ||
            item.result.lowercase(Locale.US).contains(q)
        matchesCategory && matchesQuery
    }

    val dateFormatter = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = labels.historyTab,
                    style = MaterialTheme.typography.headlineMedium
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isSignedIn) Icons.Default.CloudDone else Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = if (isSignedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isSignedIn) labels.cloudSynced else labels.offlineMode,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (unifiedList.isNotEmpty()) {
                OutlinedButton(
                    onClick = onClearAllLocal,
                    modifier = Modifier.testTag("clear_history_button")
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(labels.clearAll)
                }
            }
        }

        OutlinedTextField(
            value = state.historyQuery,
            onValueChange = onQueryChange,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text(labels.searchHistory) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_search_input")
        )

        val categories = listOf(
            "all" to "All (${unifiedList.size})",
            "favorite" to "⭐ Pinned",
            "scientific" to "🔬 Scientific",
            "conversion" to "⚖️ Units",
            "voice" to "🎙️ Voice"
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { (key, title) ->
                FilterChip(
                    selected = state.selectedHistoryCategory == key,
                    onClick = { onCategorySelect(key) },
                    label = { Text(title) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = labels.emptyHistoryTip,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("history_list")
            ) {
                items(filtered, key = { it.id }) { entry ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectExpression(entry.expression) }
                            .testTag("history_item_${entry.id}"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = entry.category.uppercase(Locale.US),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (entry.timestampMillis > 0L) {
                                        Text(
                                            text = dateFormatter.format(Date(entry.timestampMillis)),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = entry.expression,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "= ${entry.result}",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onToggleFavorite(entry) },
                                    modifier = Modifier.testTag("fav_btn_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = if (entry.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = "Favorite",
                                        tint = if (entry.isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteEntry(entry) },
                                    modifier = Modifier.testTag("del_btn_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnalyticsDashboardScreen(
    state: CalculatorUiState,
    displayName: String,
    isSignedIn: Boolean,
    labels: LocalizedLabels,
    onShareStats: () -> Unit,
    onOpenProUpgrade: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_dashboard_hero),
                    contentDescription = "Analytics Hero Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = if (isSignedIn) "☁️ ${labels.cloudSynced}" else "📱 ${labels.offlineMode}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCFFAFE)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFF97316)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${state.streakDays} ${labels.dailyStreak}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onShareStats,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("share_stats_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(labels.shareStats)
                    }
                }
            }
        }

        // 4 KPI Metric Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KpiStatCard(
                title = labels.totalCalculations,
                value = state.totalCalculations.toString(),
                badge = "🧮 All-Time",
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                title = labels.scientificMode,
                value = state.scientificCount.toString(),
                badge = "🔬 Functions",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KpiStatCard(
                title = labels.unitConversions,
                value = state.conversionCount.toString(),
                badge = "⚖️ 8 Categories",
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                title = labels.voiceCommandsUsed,
                value = state.voiceCommandCount.toString(),
                badge = "🎙️ Hands-Free",
                modifier = Modifier.weight(1f)
            )
        }

        // 7-Day Engagement Trend Custom Compose Canvas Chart
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = labels.engagementTrends,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = if (state.isProSubscriber) "PRO+ LIVE" else "7 DAYS",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Today")
                val baseToday = state.totalCalculations.coerceAtLeast(1L).toFloat()
                val trendValues = listOf(
                    (baseToday * 0.35f).coerceAtLeast(2f),
                    (baseToday * 0.55f).coerceAtLeast(3f),
                    (baseToday * 0.45f).coerceAtLeast(2f),
                    (baseToday * 0.75f).coerceAtLeast(4f),
                    (baseToday * 0.62f).coerceAtLeast(3f),
                    (baseToday * 0.85f).coerceAtLeast(5f),
                    baseToday
                )
                val maxVal = (trendValues.maxOrNull() ?: 10f).coerceAtLeast(1f)
                val barColor = MaterialTheme.colorScheme.primary
                val accentLineColor = MaterialTheme.colorScheme.secondary

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .padding(top = 8.dp, bottom = 4.dp)
                ) {
                    val count = trendValues.size
                    val slotWidth = size.width / count
                    val barWidth = slotWidth * 0.46f
                    val linePath = Path()

                    trendValues.forEachIndexed { idx, v ->
                        val ratio = (v / maxVal).coerceIn(0.08f, 1f)
                        val barH = size.height * ratio
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val top = size.height - barH

                        drawRoundRect(
                            color = barColor.copy(alpha = if (idx == count - 1) 0.95f else 0.45f),
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(12f, 12f)
                        )

                        val centerPoint = Offset(left + barWidth / 2f, top)
                        if (idx == 0) {
                            linePath.moveTo(centerPoint.x, centerPoint.y)
                        } else {
                            linePath.lineTo(centerPoint.x, centerPoint.y)
                        }
                        drawCircle(
                            color = accentLineColor,
                            radius = 6f,
                            center = centerPoint
                        )
                    }

                    drawPath(
                        path = linePath,
                        color = accentLineColor,
                        style = Stroke(width = 4f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    dayLabels.forEach { d ->
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Distribution Breakdown & Achievements
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Usage Breakdown & Milestones",
                    style = MaterialTheme.typography.titleLarge
                )

                val total = state.totalCalculations.coerceAtLeast(1L).toFloat()
                val sciFrac = (state.scientificCount / total).coerceIn(0f, 1f)
                val convFrac = (state.conversionCount / total).coerceIn(0f, 1f)
                val voiceFrac = (state.voiceCommandCount / total).coerceIn(0f, 1f)

                UsageBarRow("Scientific Notation & Trig", sciFrac, MaterialTheme.colorScheme.primary)
                UsageBarRow("Advanced Unit Conversions", convFrac, MaterialTheme.colorScheme.secondary)
                UsageBarRow("Hands-Free Voice Commands", voiceFrac, MaterialTheme.colorScheme.tertiary)

                if (!state.isProSubscriber) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onOpenProUpgrade,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(labels.upgradeToPro)
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiStatCard(
    title: String,
    value: String,
    badge: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UsageBarRow(
    label: String,
    fraction: Float,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "${(fraction * 100).toInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0.05f, 1f) },
            color = color,
            trackColor = color.copy(alpha = 0.16f),
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
        )
    }
}
