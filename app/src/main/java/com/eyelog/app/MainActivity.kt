package com.eyelog.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eyelog.app.ui.EyeLogViewModel
import com.eyelog.app.ui.screens.CustomFieldsScreen
import com.eyelog.app.ui.screens.HistoryScreen
import com.eyelog.app.ui.screens.TodayScreen
import com.eyelog.app.ui.theme.EyeLogTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val viewModel: EyeLogViewModel by viewModels {
        EyeLogViewModel.Factory((application as EyeLogApplication).repository)
    }

    private var openSymptomDialogTrigger by mutableIntStateOf(0)
    private var selectedTab by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleLaunchIntent(intent)

        setContent {
            EyeLogTheme {
                EyeLogRoot(
                    viewModel = viewModel,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    openSymptomDialogTrigger = openSymptomDialogTrigger,
                    onConsumeSymptomDialogTrigger = { openSymptomDialogTrigger = 0 }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_SYMPTOM_DIALOG, false) == true) {
            selectedTab = 0
            viewModel.jumpToToday()
            openSymptomDialogTrigger += 1
            intent.removeExtra(EXTRA_OPEN_SYMPTOM_DIALOG)
        }
    }

    companion object {
        const val EXTRA_OPEN_SYMPTOM_DIALOG = "extra_open_symptom_dialog"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EyeLogRoot(
    viewModel: EyeLogViewModel,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    openSymptomDialogTrigger: Int,
    onConsumeSymptomDialogTrigger: () -> Unit
) {
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val dayRecord by viewModel.selectedDayRecord.collectAsStateWithLifecycle()
    val allDayRecords by viewModel.allDayRecords.collectAsStateWithLifecycle()
    val allCustomFields by viewModel.allCustomFields.collectAsStateWithLifecycle()
    val activeCustomFields by viewModel.activeCustomFields.collectAsStateWithLifecycle()
    val triggerReport by viewModel.triggerReport.collectAsStateWithLifecycle()
    val analysisThreshold by viewModel.analysisThreshold.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var menuExpanded by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("无法打开目标文件")
                    }
                    snackbarHostState.showSnackbar("备份导出成功")
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("导出失败：${e.message}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            input.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("无法读取所选文件")
                    }
                    val result = viewModel.importBackupJson(json)
                    snackbarHostState.showSnackbar(
                        "导入完成：生活 ${result.dailyLifeCount} 天、症状 ${result.symptomCount} 条、自定义项 ${result.customFieldCount} 个"
                    )
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("导入失败：${e.message}")
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (selectedTab) {
                            0 -> "眼睛痒了吗"
                            1 -> "历史与复盘"
                            else -> "自定义状态"
                        },
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "数据备份与更多")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("导出历史数据 (JSON)") },
                                onClick = {
                                    menuExpanded = false
                                    exportLauncher.launch("eyelog-backup-${LocalDate.now()}.json")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("导入历史数据 (JSON)") },
                                onClick = {
                                    menuExpanded = false
                                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors()
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    icon = { Icon(Icons.Default.EditCalendar, contentDescription = "今日记录") },
                    label = { Text("今日") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = "历史与复盘") },
                    label = { Text("历史") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { onSelectTab(2) },
                    icon = { Icon(Icons.Default.Tune, contentDescription = "自定义状态") },
                    label = { Text("自定义") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> TodayScreen(
                    selectedDate = selectedDate,
                    dayRecord = dayRecord,
                    activeCustomFields = activeCustomFields,
                    openSymptomDialogTrigger = openSymptomDialogTrigger,
                    onConsumeSymptomDialogTrigger = onConsumeSymptomDialogTrigger,
                    onShiftDate = viewModel::shiftSelectedDate,
                    onJumpToToday = viewModel::jumpToToday,
                    onIncrementRest = viewModel::incrementRestCount,
                    onSelectUsageLevel = viewModel::setEyeUsageLevel,
                    onToggleAntihistamine = viewModel::setAntihistamine,
                    onSetSleepTime = viewModel::setLastNightSleepTime,
                    onSaveSymptom = viewModel::saveSymptom,
                    onDeleteSymptom = viewModel::deleteSymptom,
                    onSetCustomBool = viewModel::setCustomBoolValue,
                    onIncrementCustomCounter = viewModel::incrementCustomCounter,
                    onSetCustomChoice = viewModel::setCustomChoiceValue,
                    onNavigateToCustomFields = { onSelectTab(2) }
                )
                1 -> HistoryScreen(
                    allRecords = allDayRecords,
                    activeCustomFields = activeCustomFields,
                    triggerReport = triggerReport,
                    analysisThreshold = analysisThreshold,
                    onChangeThreshold = viewModel::setAnalysisThreshold,
                    onOpenDate = { date ->
                        viewModel.selectDate(date)
                        onSelectTab(0)
                    }
                )
                else -> CustomFieldsScreen(
                    fields = allCustomFields,
                    onAddField = viewModel::addCustomField,
                    onUpdateField = viewModel::updateCustomField,
                    onToggleActive = viewModel::setCustomFieldActive,
                    onToggleShowOnWidget = viewModel::setCustomFieldShowOnWidget
                )
            }
        }
    }
}
