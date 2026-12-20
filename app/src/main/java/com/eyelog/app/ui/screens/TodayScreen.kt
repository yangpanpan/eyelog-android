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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eyelog.app.data.db.CustomFieldEntity
import com.eyelog.app.data.db.EyeSymptomEntity
import com.eyelog.app.data.model.AllergyFeeling
import com.eyelog.app.data.model.CustomFieldType
import com.eyelog.app.data.model.EyeUsageLevel
import com.eyelog.app.domain.DayRecord
import com.eyelog.app.domain.TriggerAnalyzer
import com.eyelog.app.ui.components.SleepTimeDialog
import com.eyelog.app.ui.components.SymptomDialog
import com.eyelog.app.ui.theme.severityBgColor
import com.eyelog.app.ui.theme.severityFgColor
import java.time.DayOfWeek
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    selectedDate: LocalDate,
    dayRecord: DayRecord,
    activeCustomFields: List<CustomFieldEntity>,
    openSymptomDialogTrigger: Int,
    onConsumeSymptomDialogTrigger: () -> Unit,
    onShiftDate: (Long) -> Unit,
    onJumpToToday: () -> Unit,
    onIncrementRest: (Int) -> Unit,
    onSelectUsageLevel: (EyeUsageLevel?) -> Unit,
    onToggleAntihistamine: (Boolean) -> Unit,
    onSetSleepTime: (String?) -> Unit,
    onSaveSymptom: (
        id: Long,
        time: String,
        leftItch: Int,
        rightItch: Int,
        leftPain: Int,
        rightPain: Int,
        allergyFeeling: AllergyFeeling?,
        note: String
    ) -> Unit,
    onDeleteSymptom: (Long) -> Unit,
    onSetCustomBool: (Long, Boolean) -> Unit,
    onIncrementCustomCounter: (Long, Int) -> Unit,
    onSetCustomChoice: (Long, String?) -> Unit,
    onNavigateToCustomFields: () -> Unit
) {
    val today = LocalDate.now()
    val isToday = selectedDate == today

    var showSymptomDialog by remember { mutableStateOf(false) }
    var editingSymptom by remember { mutableStateOf<EyeSymptomEntity?>(null) }
    var showSleepDialog by remember { mutableStateOf(false) }

    if (openSymptomDialogTrigger > 0) {
        editingSymptom = null
        showSymptomDialog = true
        onConsumeSymptomDialogTrigger()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. 日期切换栏
        item {
            DateNavigatorBar(
                date = selectedDate,
                isToday = isToday,
                onPrev = { onShiftDate(-1) },
                onNext = { onShiftDate(1) },
                onToday = onJumpToToday
            )
        }

        // 2. 眼睛状态区（支持左右眼 & 一天多条）
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "眼睛状态",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (dayRecord.symptomCount == 0) {
                                    "今日暂无不适记录"
                                } else {
                                    "共 ${dayRecord.symptomCount} 条 · 峰值 痒 L${dayRecord.maxLeftItch}/R${dayRecord.maxRightItch} · 痛 L${dayRecord.maxLeftPain}/R${dayRecord.maxRightPain}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                editingSymptom = null
                                showSymptomDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("记一笔")
                        }
                    }

                    if (dayRecord.symptoms.isNotEmpty()) {
                        HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            dayRecord.symptoms.forEach { symptom ->
                                SymptomTimelineRow(
                                    symptom = symptom,
                                    onClick = {
                                        editingSymptom = symptom
                                        showSymptomDialog = true
                                    },
                                    onDelete = { onDeleteSymptom(symptom.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. 生活状态区
        item {
            val life = dayRecord.dailyLife
            val restCount = life?.restCount ?: 0
            val usageLevel = EyeUsageLevel.fromName(life?.eyeUsageLevel)
            val tookAntihistamine = life?.tookAntihistamine ?: false
            val sleepTime = life?.lastNightSleepTime

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "当天生活状态",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    // 用眼休息次数（带醒目 +1 按钮）
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("用眼休息次数", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                "每次闭眼/远眺后点一下 +1",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalIconButton(
                                onClick = { onIncrementRest(-1) },
                                enabled = restCount > 0,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "减少休息次数")
                            }
                            Text(
                                text = "$restCount",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                            Button(
                                onClick = { onIncrementRest(1) },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text("+1 休息", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    HorizontalDivider()

                    // 昨晚入睡时间
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSleepDialog = true }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Bedtime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("昨晚入睡时间", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    "记录昨晚几点睡，方便对照今天眼睛状态",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        val isLate = TriggerAnalyzer.isLateSleep(sleepTime) == true
                        FilledTonalButton(
                            onClick = { showSleepDialog = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = when {
                                    sleepTime == null -> "未记录"
                                    isLate -> "$sleepTime 熬夜"
                                    else -> sleepTime
                                }
                            )
                        }
                    }

                    HorizontalDivider()

                    // 用眼时长档位
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("今日用眼时长", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EyeUsageLevel.entries.forEach { level ->
                                FilterChip(
                                    selected = usageLevel == level,
                                    onClick = {
                                        onSelectUsageLevel(if (usageLevel == level) null else level)
                                    },
                                    label = { Text(level.label) }
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    // 抗过敏药
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("是否吃抗过敏药", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                if (tookAntihistamine) "今日已服用" else "今日未服用",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = tookAntihistamine,
                            onCheckedChange = onToggleAntihistamine
                        )
                    }
                }
            }
        }

        // 4. 自定义生活状态区
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "自定义状态",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = onNavigateToCustomFields) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("管理 / 新增")
                        }
                    }

                    if (activeCustomFields.isEmpty()) {
                        Text(
                            text = "还没有自定义状态。你可以添加“戴隐形眼镜”“滴眼药水次数”“空气干燥度”等个人诱因。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        activeCustomFields.forEachIndexed { index, field ->
                            if (index > 0) HorizontalDivider()
                            val valueEntity = dayRecord.customValues[field.id]
                            when (field.fieldType) {
                                CustomFieldType.BOOLEAN -> {
                                    val checked = valueEntity?.boolValue ?: false
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(field.name, style = MaterialTheme.typography.bodyLarge)
                                        Switch(
                                            checked = checked,
                                            onCheckedChange = { onSetCustomBool(field.id, it) }
                                        )
                                    }
                                }
                                CustomFieldType.COUNTER -> {
                                    val count = valueEntity?.intValue ?: 0
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(field.name, style = MaterialTheme.typography.bodyLarge)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            FilledTonalIconButton(
                                                onClick = { onIncrementCustomCounter(field.id, -1) },
                                                enabled = count > 0,
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.Default.Remove, contentDescription = "减一")
                                            }
                                            Text(
                                                text = "$count",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            )
                                            FilledTonalIconButton(
                                                onClick = { onIncrementCustomCounter(field.id, 1) },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = "加一")
                                            }
                                        }
                                    }
                                }
                                CustomFieldType.CHOICE -> {
                                    val selected = valueEntity?.choiceValue
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(field.name, style = MaterialTheme.typography.bodyLarge)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            field.options.forEach { option ->
                                                FilterChip(
                                                    selected = selected == option,
                                                    onClick = {
                                                        onSetCustomChoice(
                                                            field.id,
                                                            if (selected == option) null else option
                                                        )
                                                    },
                                                    label = { Text(option) }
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
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showSymptomDialog) {
        SymptomDialog(
            initial = editingSymptom,
            onDismiss = { showSymptomDialog = false },
            onSave = { id, time, li, ri, lp, rp, allergy, note ->
                onSaveSymptom(id, time, li, ri, lp, rp, allergy, note)
                showSymptomDialog = false
            }
        )
    }

    if (showSleepDialog) {
        SleepTimeDialog(
            initialTime = dayRecord.dailyLife?.lastNightSleepTime,
            onDismiss = { showSleepDialog = false },
            onSave = { time ->
                onSetSleepTime(time)
                showSleepDialog = false
            }
        )
    }
}

@Composable
private fun DateNavigatorBar(
    date: LocalDate,
    isToday: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "前一天")
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${date.monthValue}月${date.dayOfMonth}日 ${dayOfWeekZh(date.dayOfWeek)}" +
                    if (isToday) " · 今天" else "",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (!isToday) {
                Text(
                    text = "回到今天",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onToday)
                )
            }
        }
        IconButton(onClick = onNext, enabled = !isToday) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "后一天")
        }
    }
}

@Composable
private fun SymptomTimelineRow(
    symptom: EyeSymptomEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val allergy = AllergyFeeling.fromName(symptom.allergyFeeling)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = symptom.time,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                SeverityPill("痒 L${symptom.leftItch}/R${symptom.rightItch}", maxOf(symptom.leftItch, symptom.rightItch))
                SeverityPill("痛 L${symptom.leftPain}/R${symptom.rightPain}", maxOf(symptom.leftPain, symptom.rightPain))
                if (allergy != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = allergy.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            if (symptom.note.isNotBlank()) {
                Text(
                    text = symptom.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(
                Icons.Default.DeleteOutline,
                contentDescription = "删除记录",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun SeverityPill(text: String, level: Int) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(severityBgColor(level))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = severityFgColor(level)
        )
    }
}

fun dayOfWeekZh(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "周一"
    DayOfWeek.TUESDAY -> "周二"
    DayOfWeek.WEDNESDAY -> "周三"
    DayOfWeek.THURSDAY -> "周四"
    DayOfWeek.FRIDAY -> "周五"
    DayOfWeek.SATURDAY -> "周六"
    DayOfWeek.SUNDAY -> "周日"
}
