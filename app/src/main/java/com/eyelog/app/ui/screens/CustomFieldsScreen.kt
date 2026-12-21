package com.eyelog.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eyelog.app.data.db.CustomFieldEntity
import com.eyelog.app.data.model.CustomFieldType

@Composable
fun CustomFieldsScreen(
    fields: List<CustomFieldEntity>,
    onAddField: (String, CustomFieldType, List<String>) -> Unit,
    onUpdateField: (CustomFieldEntity, String, List<String>) -> Unit,
    onToggleActive: (CustomFieldEntity, Boolean) -> Unit,
    onToggleShowOnWidget: (CustomFieldEntity, Boolean) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingField by remember { mutableStateOf<CustomFieldEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "自定义生活状态",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "新增时只需任选一种类型；停用后仍保留历史数据",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("新增")
                }
            }
        }

        if (fields.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("还没有自定义状态", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "常见例子：\n• 开关：戴隐形眼镜、开空调、吃辛辣\n• 计数：滴眼药水次数、喝咖啡杯数\n• 单选：空气干燥度（正常 / 偏干 / 很干）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(fields, key = { it.id }) { field ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = field.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = field.fieldType.label + if (field.fieldType == CustomFieldType.CHOICE) {
                                    " · ${field.options.joinToString(" / ")}"
                                } else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (field.isActive) {
                                FilterChip(
                                    selected = field.showOnWidget,
                                    onClick = { onToggleShowOnWidget(field, !field.showOnWidget) },
                                    label = {
                                        Text(
                                            if (field.showOnWidget) "桌面组件: 显示中" else "桌面组件: 已隐藏",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                            }
                        }
                        IconButton(onClick = { editingField = field }) {
                            Icon(Icons.Default.Edit, contentDescription = "编辑")
                        }
                        Switch(
                            checked = field.isActive,
                            onCheckedChange = { onToggleActive(field, it) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddDialog) {
        CustomFieldEditorDialog(
            initial = null,
            onDismiss = { showAddDialog = false },
            onSave = { name, type, options ->
                onAddField(name, type, options)
                showAddDialog = false
            }
        )
    }

    editingField?.let { target ->
        CustomFieldEditorDialog(
            initial = target,
            onDismiss = { editingField = null },
            onSave = { name, _, options ->
                onUpdateField(target, name, options)
                editingField = null
            }
        )
    }
}

@Composable
private fun CustomFieldEditorDialog(
    initial: CustomFieldEntity?,
    onDismiss: () -> Unit,
    onSave: (String, CustomFieldType, List<String>) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var selectedType by remember { mutableStateOf(initial?.fieldType ?: CustomFieldType.BOOLEAN) }
    var optionsText by remember { mutableStateOf(initial?.options?.joinToString("，") ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "新增自定义状态" else "编辑自定义状态",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("状态名称") },
                    placeholder = { Text("例如：戴隐形眼镜 / 滴眼药水") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (initial == null) "选择记录类型（任选 1 种）" else "记录类型（创建后不可更改）",
                        style = MaterialTheme.typography.labelLarge
                    )
                    CustomFieldType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            enabled = initial == null,
                            onClick = { selectedType = type },
                            label = {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(type.label, fontWeight = FontWeight.Medium)
                                    Text(
                                        type.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (selectedType == CustomFieldType.CHOICE) {
                    OutlinedTextField(
                        value = optionsText,
                        onValueChange = {
                            optionsText = it
                            errorMsg = null
                        },
                        label = { Text("选项列表（用逗号或换行分隔）") },
                        placeholder = { Text("正常，偏干，很干") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val trimmedName = name.trim()
                if (trimmedName.isEmpty()) {
                    errorMsg = "请填写状态名称"
                    return@Button
                }
                val parsedOptions = if (selectedType == CustomFieldType.CHOICE) {
                    optionsText
                        .split(",", "，", "、", "\n", "/")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                } else {
                    emptyList()
                }
                if (selectedType == CustomFieldType.CHOICE && parsedOptions.size < 2) {
                    errorMsg = "单选类型请至少填写 2 个选项"
                    return@Button
                }
                onSave(trimmedName, selectedType, parsedOptions)
            }) {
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
