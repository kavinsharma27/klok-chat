package com.klokchat.api.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.klokchat.api.di.AppContainer
import com.klokchat.api.domain.model.AnalyticsRange
import com.klokchat.api.domain.model.AnalyticsSnapshot
import com.klokchat.api.ui.components.KlokBottomNavBar
import com.klokchat.api.ui.components.MainNavTab
import com.klokchat.api.ui.components.WatermarkedCanvas
import com.klokchat.api.ui.theme.AnalyticsGreen
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    container: AppContainer,
    watermarkOpacity: Float,
    onNavigateTab: (MainNavTab) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedRange by remember { mutableStateOf(AnalyticsRange.DAYS_7) }
    var snapshot by remember { mutableStateOf<AnalyticsSnapshot?>(null) }

    suspend fun load(range: AnalyticsRange) {
        snapshot = container.database.getAnalyticsSnapshot(range)
    }

    LaunchedEffect(selectedRange) { load(selectedRange) }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Analytics", fontWeight = FontWeight.Bold, fontSize = 20.sp) },
                actions = {
                    IconButton(onClick = { scope.launch { load(selectedRange) } }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh analytics")
                    }
                }
            )
        },
        bottomBar = {
            KlokBottomNavBar(current = MainNavTab.ANALYTICS, onSelect = onNavigateTab)
        }
    ) { padding ->
        WatermarkedCanvas(watermarkOpacity = watermarkOpacity, modifier = Modifier.padding(padding)) {
            val data = snapshot
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Text(
                        text = "Chat and LAN server usage on this device. Up to 30 days or 10,000 requests. No prompts, replies or keys are recorded here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 19.sp
                    )
                }

                // Timeframe Filter Pills (24 hours | 7 days | 30 days)
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnalyticsRange.entries.forEach { range ->
                            val selected = range == selectedRange
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier.clickable { selectedRange = range }
                            ) {
                                Text(
                                    text = range.label,
                                    color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                if (data != null) {
                    // 2x2 KPI Cards
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                AnalyticsKpiCard("Requests", data.totalRequests.toString(), Modifier.weight(1f))
                                AnalyticsKpiCard("Success rate", "${data.successRatePercent}%", Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                AnalyticsKpiCard(
                                    "Avg. response",
                                    String.format(Locale.US, "%.1fs", data.avgResponseSeconds),
                                    Modifier.weight(1f)
                                )
                                AnalyticsKpiCard("Reported tokens", data.reportedTokens.toString(), Modifier.weight(1f))
                            }
                        }
                    }

                    // REQUEST ACTIVITY Bar Chart
                    item {
                        val maxVal = (data.activityBuckets.maxOrNull() ?: 1).coerceAtLeast(1)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "REQUEST ACTIVITY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                data.activityBuckets.forEach { count ->
                                    val fraction = if (count > 0) (count.toFloat() / maxVal.toFloat()).coerceAtLeast(0.14f) else 0.03f
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(fraction)
                                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                                .background(
                                                    if (count > 0) AnalyticsGreen else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                                )
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(data.startDateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Now", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    // USAGE DETAILS Breakdown
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "USAGE DETAILS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            UsageDetailRow("Chat", data.chatCount.toString())
                            UsageDetailRow("LAN server", data.lanServerCount.toString())
                            UsageDetailRow("Failed requests", data.failedCount.toString())
                            UsageDetailRow("Stopped", data.stoppedCount.toString())
                            UsageDetailRow("Retries", data.retriesCount.toString())
                            UsageDetailRow("Input tokens", data.inputTokens.toString())
                            UsageDetailRow("Output tokens", data.outputTokens.toString())
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Token counts reported for ${data.reportedTokenRequests} of ${data.totalRequests} requests. Missing counts are not estimated. Stopped requests do not affect success rate.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsKpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun UsageDetailRow(label: String, value: String) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    }
}
