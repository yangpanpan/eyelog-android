package com.eyelog.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eyelog.app.data.db.CustomFieldEntity
import com.eyelog.app.data.model.CustomFieldType
import com.eyelog.app.data.model.EyeUsageLevel
import com.eyelog.app.domain.DayRecord
import com.eyelog.app.domain.TriggerAnalysisReport
import com.eyelog.app.domain.TriggerInsight
import com.eyelog.app.domain.TriggerAnalyzer
import com.eyelog.app.ui.theme.Severity2Fg
import com.eyelog.app.ui.theme.Severity3Fg
import com.eyelog.app.ui.theme.TealPrimary
import com.eyelog.app.ui.theme.severityBgColor
import com.eyelog.app.ui.theme.severityFgColor
import java.time.LocalDate

@Composable
fun HistoryScreen(
    allRecords: List<DayRecord>,
    activeCustomFields: List<CustomFieldEntity>,
    triggerReport: TriggerAnalysisReport,
    analysisThreshold: Int,
    onChangeThreshold: (Int) -> Unit,
    onOpenDate: (LocalDate) -> Unit
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("7天对照", "诱因复盘", "全部列表")

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                subTabs.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedSubTab == index,
                        onClick = { selectedSubTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = subTabs.size)
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        when (selectedSubTab) {
            0 -> SevenDayMatrixView(
                allRecords = allRecords,
                activeCustomFields = activeCustomFields,
                onOpenDate = onOpenDate
            )
            1 -> TriggerInsightsView(
                report = triggerReport,
                threshold = analysisThreshold,
                onChangeThreshold = onChangeThreshold
            )
            else -> HistoryListView(
                allRecords = allRecords,
                activeCustomFields = activeCustomFields,
                onOpenDate = onOpenDate
            )
        }
    }
}

@Composable
private fun SevenDayMatrixView(
    allRecords: List<DayRecord>,
    activeCustomFields: List<CustomFieldEntity>,
    onOpenDate: (LocalDate) -> Unit
) {
    var weekOffset by remember { mutableIntStateOf(0) } // 0 = 截至今天的近7天，-1 = 再往前7天
    val today = LocalDate.now()
    val endDate = today.plusDays(weekOffset * 7L)
    val dates = (6 downTo 0).map { endDate.minusDays(it.toLong()) }
    val recordMap = remember(allRecords) { allRecords.associateBy { it.date } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 周切换栏
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { weekOffset -= 1 }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "前7天")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val start = dates.first()
                    val end = dates.last()
                    Text(
                        text = "${start.monthValue}/${start.dayOfMonth} - ${end.monthValue}/${end.dayOfMonth}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (weekOffset != 0) {
                        Text(
                            text = "回到近7天",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { weekOffset = 0 }
                        )
                    }
                }
                IconButton(onClick = { weekOffset += 1 }, enabled = weekOffset < 0) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "后7天")
                }
            }
        }

        // 7天对照矩阵卡片
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // 表头：日期
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "指标",
                            modifier = Modifier.width(68.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        dates.forEach { d ->
                            val isToday = d == today
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isToday) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                        else Color.Transparent
                                    )
                                    .clickable { onOpenDate(d) }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${d.dayOfMonth}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = dayOfWeekZh(d.dayOfWeek).removePrefix("周"),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    // 眼睛症状行（峰值色块）
                    MatrixSeverityRow(
                        label = "左眼痒",
                        dates = dates,
                        recordMap = recordMap,
                        onOpenDate = onOpenDate,
                        extractor = { it?.maxLeftItch }
                    )
                    MatrixSeverityRow(
                        label = "右眼痒",
                        dates = dates,
                        recordMap = recordMap,
                        onOpenDate = onOpenDate,
                        extractor = { it?.maxRightItch }
                    )
                    MatrixSeverityRow(
                        label = "左眼痛",
                        dates = dates,
                        recordMap = recordMap,
                        onOpenDate = onOpenDate,
                        extractor = { it?.maxLeftPain }
                    )
                    MatrixSeverityRow(
                        label = "右眼痛",
                        dates = dates,
                        recordMap = recordMap,
                        onOpenDate = onOpenDate,
                        extractor = { it?.maxRightPain }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    // 生活状态对齐行
                    MatrixTextRow(
                        label = "昨晚入睡",
                        dates = dates,
                        recordMap = recordMap,
                        onOpenDate = onOpenDate,
                        textExtractor = { it?.dailyLife?.lastNightSleepTime ?: "—" },
                        highlightExtractor = { TriggerAnalyzer.isLateSleep(it?.dailyLife?.lastNightSleepTime) == true }
                    )
                    MatrixTextRow(
                        label = "用眼时长",
                        dates = dates,
                        recordMap = recordMap,
                        onOpenDate = onOpenDate,
                        textExtractor = {
                            EyeUsageLevel.fromName(it?.dailyLife?.eyeUsageLevel)?.shortLabel ?: "—"
                        },
                        highlightExtractor = {
                            EyeUsageLevel.fromName(it?.dailyLife?.eyeUsageLevel)?.isHeavy == true
                        }
                    )
                    MatrixTextRow(
                        label = "休息次数",
                        dates = dates,
                        recordMap = recordMap,
                        onOpenDate = onOpenDate,
                        textExtractor = {
                            val life = it?.dailyLife
                            if (life == null) "—" else "${life.restCount}"
                        },
                        highlightExtractor = { false }
                    )
                    MatrixTextRow(
                        label = "抗过敏药",
                        dates = dates,
                        recordMap = recordMap,
                        onOpenDate = onOpenDate,
                        textExtractor = {
                            val life = it?.dailyLife
                            when {
                                life == null -> "—"
                                life.tookAntihistamine -> "已吃"
                                else -> "—"
                            }
                        },
                        highlightExtractor = { it?.dailyLife?.tookAntihistamine == true }
                    )

                    // 启用中的自定义状态行
                    activeCustomFields.forEach { field ->
                        MatrixTextRow(
                            label = field.name,
                            dates = dates,
                            recordMap = recordMap,
                            onOpenDate = onOpenDate,
                            textExtractor = { record ->
                                val v = record?.customValues?.get(field.id)
                                when (field.fieldType) {
                                    CustomFieldType.BOOLEAN -> if (v?.boolValue == true) "✓" else "—"
                                    CustomFieldType.COUNTER -> v?.intValue?.toString() ?: "—"
                                    CustomFieldType.CHOICE -> v?.choiceValue?.take(3) ?: "—"
                                }
                            },
                            highlightExtractor = { record ->
                                val v = record?.customValues?.get(field.id)
                                field.fieldType == CustomFieldType.BOOLEAN && v?.boolValue == true
                            }
                        )
                    }
                }
            }
        }

        // 图例说明
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("等级色块：", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                (0..3).forEach { lv ->
                    SeverityPill("$lv", lv)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "点击日期可查看详情",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MatrixSeverityRow(
    label: String,
    dates: List<LocalDate>,
    recordMap: Map<String, DayRecord>,
    onOpenDate: (LocalDate) -> Unit,
    extractor: (DayRecord?) -> Int?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.width(68.dp),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        dates.forEach { d ->
            val rec = recordMap[d.toString()]
            val level = extractor(rec)
            val hasRecord = rec != null && rec.hasAnyData
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (hasRecord && level != null) severityBgColor(level) else Color(0xFFF3F6F5))
                    .clickable { onOpenDate(d) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (hasRecord && level != null) "$level" else "·",
                    fontSize = 11.sp,
                    fontWeight = if ((level ?: 0) >= 2) FontWeight.Bold else FontWeight.Medium,
                    color = if (hasRecord && level != null) severityFgColor(level) else Color(0xFFAAB5B1)
                )
            }
        }
    }
}

@Composable
private fun MatrixTextRow(
    label: String,
    dates: List<LocalDate>,
    recordMap: Map<String, DayRecord>,
    onOpenDate: (LocalDate) -> Unit,
    textExtractor: (DayRecord?) -> String,
    highlightExtractor: (DayRecord?) -> Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.width(68.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        dates.forEach { d ->
            val rec = recordMap[d.toString()]
            val text = textExtractor(rec)
            val highlight = highlightExtractor(rec)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenDate(d) }
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    fontSize = 10.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
                    color = if (highlight) Severity2Fg else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun TriggerInsightsView(
    report: TriggerAnalysisReport,
    threshold: Int,
    onChangeThreshold: (Int) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 阈值切换
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = threshold == 2,
                    onClick = { onChangeThreshold(2) },
                    label = { Text("不适日 = 明显及以上 (≥2级)") }
                )
                FilterChip(
                    selected = threshold == 1,
                    onClick = { onChangeThreshold(1) },
                    label = { Text("轻微及以上 (≥1级)") }
                )
            }
        }

        // 样本概览
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "样本统计：不适日 ${report.badDayCount} 天  vs  正常日 ${report.normalDayCount} 天",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            report.badDayCount == 0 || report.normalDayCount == 0 ->
                                "需要同时积累至少 1 天不适日和 1 天正常日，系统才会自动生成诱因对比。"
                            report.badDayCount + report.normalDayCount < 7 ->
                                "当前样本偏少，以下差异仅供参考，持续记录 1–2 周后规律会更清晰。"
                            else ->
                                "以下按“不适日与正常日差异最大”排序，帮助你快速定位可能诱因。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(report.insights, key = { it.title }) { insight ->
            TriggerInsightCard(insight)
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun TriggerInsightCard(insight: TriggerInsight) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(insight.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = insight.sampleNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ComparisonBarRow(
                label = "不适日",
                valueText = insight.badDaySummary,
                fraction = insight.badRatioOrNorm,
                barColor = Severity3Fg.copy(alpha = 0.8f)
            )
            ComparisonBarRow(
                label = "正常日",
                valueText = insight.normalDaySummary,
                fraction = insight.normalRatioOrNorm,
                barColor = TealPrimary.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun ComparisonBarRow(
    label: String,
    valueText: String,
    fraction: Float,
    barColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.width(44.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color(0xFFEAF0EE))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(barColor)
            )
        }
        Text(
            text = valueText,
            modifier = Modifier.width(64.dp),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryListView(
    allRecords: List<DayRecord>,
    activeCustomFields: List<CustomFieldEntity>,
    onOpenDate: (LocalDate) -> Unit
) {
    var filterMode by remember { mutableIntStateOf(0) } // 0=全部 1=异常日>=1 2=明显不适>=2 3=吃抗过敏药

    val filtered = remember(allRecords, filterMode) {
        when (filterMode) {
            1 -> allRecords.filter { it.maxSeverity >= 1 }
            2 -> allRecords.filter { it.maxSeverity >= 2 }
            3 -> allRecords.filter { it.dailyLife?.tookAntihistamine == true }
            else -> allRecords
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(selected = filterMode == 0, onClick = { filterMode = 0 }, label = { Text("全部") })
                FilterChip(selected = filterMode == 1, onClick = { filterMode = 1 }, label = { Text("有不适 (≥1级)") })
                FilterChip(selected = filterMode == 2, onClick = { filterMode = 2 }, label = { Text("明显不适 (≥2级)") })
                FilterChip(selected = filterMode == 3, onClick = { filterMode = 3 }, label = { Text("吃了抗过敏药") })
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "当前筛选条件下暂无历史记录。",
                        modifier = Modifier.padding(20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filtered, key = { it.date }) { record ->
                val date = record.localDate
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenDate(date) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${date.year}-${date.monthValue}-${date.dayOfMonth} ${dayOfWeekZh(date.dayOfWeek)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (record.symptomCount > 0) {
                                    SeverityPill("痒 L${record.maxLeftItch}/R${record.maxRightItch}", record.maxItch)
                                    SeverityPill("痛 L${record.maxLeftPain}/R${record.maxRightPain}", record.maxPain)
                                } else {
                                    SeverityPill("无症状记录", 0)
                                }
                            }
                        }

                        // 生活状态摘要标签
                        val lifeParts = buildList {
                            record.dailyLife?.lastNightSleepTime?.let { add("昨晚入睡 $it") }
                            EyeUsageLevel.fromName(record.dailyLife?.eyeUsageLevel)?.let { add("用眼 ${it.shortLabel}") }
                            record.dailyLife?.let { add("休息 ${it.restCount}次") }
                            if (record.dailyLife?.tookAntihistamine == true) add("已吃抗过敏药")
                            activeCustomFields.forEach { field ->
                                val v = record.customValues[field.id]
                                when (field.fieldType) {
                                    CustomFieldType.BOOLEAN -> if (v?.boolValue == true) add(field.name)
                                    CustomFieldType.COUNTER -> if ((v?.intValue ?: 0) > 0) add("${field.name} ${v?.intValue}次")
                                    CustomFieldType.CHOICE -> v?.choiceValue?.let { add("${field.name}:$it") }
                                }
                            }
                        }
                        if (lifeParts.isNotEmpty()) {
                            Text(
                                text = lifeParts.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
