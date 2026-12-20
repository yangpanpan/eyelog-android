package com.eyelog.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eyelog.app.data.db.EyeSymptomEntity
import com.eyelog.app.data.model.AllergyFeeling
import com.eyelog.app.data.model.SeverityLabels
import com.eyelog.app.ui.theme.severityBgColor
import com.eyelog.app.ui.theme.severityFgColor
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SymptomDialog(
    initial: EyeSymptomEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        time: String,
        leftItch: Int,
        rightItch: Int,
        leftPain: Int,
        rightPain: Int,
        allergyFeeling: AllergyFeeling?,
        note: String
    ) -> Unit
) {
    val defaultTime = remember {
        initial?.time ?: LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
    }
    var hour by remember {
        mutableIntStateOf(defaultTime.substringBefore(":").toIntOrNull() ?: LocalTime.now().hour)
    }
    var minute by remember {
        mutableIntStateOf(defaultTime.substringAfter(":").toIntOrNull() ?: LocalTime.now().minute)
    }

    var syncBothEyes by remember {
        mutableStateOf(
            initial == null || (initial.leftItch == initial.rightItch && initial.leftPain == initial.rightPain)
        )
    }
    var leftItch by remember { mutableIntStateOf(initial?.leftItch ?: 0) }
    var rightItch by remember { mutableIntStateOf(initial?.rightItch ?: 0) }
    var leftPain by remember { mutableIntStateOf(initial?.leftPain ?: 0) }
    var rightPain by remember { mutableIntStateOf(initial?.rightPain ?: 0) }
    var allergyFeeling by remember {
        mutableStateOf(AllergyFeeling.fromName(initial?.allergyFeeling))
    }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "记录眼睛状态" else "编辑眼睛状态",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 记录时间
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("时间", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { hour = (hour + 23) % 24 },
                            modifier = Modifier.height(34.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
                        ) { Text("-") }
                        Text(
                            text = String.format(Locale.US, "%02d", hour),
                            modifier = Modifier.padding(horizontal = 8.dp),
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = { hour = (hour + 1) % 24 },
                            modifier = Modifier.height(34.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
                        ) { Text("+") }
                        Text(" : ", fontWeight = FontWeight.Bold)
                        OutlinedButton(
                            onClick = { minute = (minute + 55) % 60 },
                            modifier = Modifier.height(34.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
                        ) { Text("-") }
                        Text(
                            text = String.format(Locale.US, "%02d", minute),
                            modifier = Modifier.padding(horizontal = 8.dp),
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = { minute = (minute + 5) % 60 },
                            modifier = Modifier.height(34.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
                        ) { Text("+") }
                    }
                }

                // 双眼同步勾选
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            syncBothEyes = !syncBothEyes
                            if (syncBothEyes) {
                                rightItch = leftItch
                                rightPain = leftPain
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = syncBothEyes,
                        onCheckedChange = { checked ->
                            syncBothEyes = checked
                            if (checked) {
                                rightItch = leftItch
                                rightPain = leftPain
                            }
                        }
                    )
                    Text("左右眼程度相同（取消勾选可分别设置）", style = MaterialTheme.typography.bodySmall)
                }

                HorizontalDivider()

                if (syncBothEyes) {
                    SeveritySelectorRow(
                        label = "双眼 · 痒",
                        selected = leftItch,
                        onSelect = {
                            leftItch = it
                            rightItch = it
                        }
                    )
                    SeveritySelectorRow(
                        label = "双眼 · 疼痛",
                        selected = leftPain,
                        onSelect = {
                            leftPain = it
                            rightPain = it
                        }
                    )
                } else {
                    SeveritySelectorRow(
                        label = "左眼 · 痒",
                        selected = leftItch,
                        onSelect = { leftItch = it }
                    )
                    SeveritySelectorRow(
                        label = "右眼 · 痒",
                        selected = rightItch,
                        onSelect = { rightItch = it }
                    )
                    SeveritySelectorRow(
                        label = "左眼 · 疼痛",
                        selected = leftPain,
                        onSelect = { leftPain = it }
                    )
                    SeveritySelectorRow(
                        label = "右眼 · 疼痛",
                        selected = rightPain,
                        onSelect = { rightPain = it }
                    )
                }

                HorizontalDivider()

                // 可选：是否疑似过敏
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "是否因过敏引起（选填）",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AllergyFeeling.entries.forEach { feeling ->
                            FilterChip(
                                selected = allergyFeeling == feeling,
                                onClick = {
                                    allergyFeeling = if (allergyFeeling == feeling) null else feeling
                                },
                                label = { Text(feeling.label) }
                            )
                        }
                    }
                }

                // 备注
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注（选填）") },
                    placeholder = { Text("例如：下午看屏幕两小时后突然发痒") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val timeStr = String.format(Locale.US, "%02d:%02d", hour, minute)
                    onSave(
                        initial?.id ?: 0L,
                        timeStr,
                        leftItch,
                        rightItch,
                        leftPain,
                        rightPain,
                        allergyFeeling,
                        note
                    )
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun SeveritySelectorRow(
    label: String,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            (0..3).forEach { level ->
                val isSelected = selected == level
                val bg = if (isSelected) severityFgColor(level) else severityBgColor(level)
                val fg = if (isSelected) MaterialTheme.colorScheme.surface else severityFgColor(level)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .clickable { onSelect(level) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$level ${SeverityLabels.label(level)}",
                        color = fg,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimeDialog(
    initialTime: String?,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit
) {
    val parsedHour = initialTime?.substringBefore(":")?.toIntOrNull() ?: 23
    val parsedMinute = initialTime?.substringAfter(":")?.toIntOrNull() ?: 30
    var hour by remember { mutableIntStateOf(parsedHour) }
    var minute by remember { mutableIntStateOf(parsedMinute) }

    val presets = listOf("22:30", "23:00", "23:30", "00:00", "00:30", "01:00", "01:30", "02:00")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("昨晚入睡时间", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "快捷选择（凌晨 00:00 及之后将自动标记为熬夜）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presets.forEach { preset ->
                        val pH = preset.substringBefore(":").toInt()
                        val pM = preset.substringAfter(":").toInt()
                        FilterChip(
                            selected = hour == pH && minute == pM,
                            onClick = {
                                hour = pH
                                minute = pM
                            },
                            label = { Text(preset) }
                        )
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    OutlinedButton(onClick = { hour = (hour + 23) % 24 }) { Text("-") }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = String.format(Locale.US, "%02d", hour),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { hour = (hour + 1) % 24 }) { Text("+") }
                    Text(" : ", style = MaterialTheme.typography.titleLarge)
                    OutlinedButton(onClick = { minute = (minute + 50) % 60 }) { Text("-") }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = String.format(Locale.US, "%02d", minute),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { minute = (minute + 10) % 60 }) { Text("+") }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(String.format(Locale.US, "%02d:%02d", hour, minute))
            }) {
                Text("确定")
            }
        },
        dismissButton = {
            Row {
                if (initialTime != null) {
                    TextButton(onClick = { onSave(null) }) {
                        Text("清除")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("取消")
                }
            }
        }
    )
}
