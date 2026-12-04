package ru.droidforge.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.droidforge.apk.inspector.ApkInspectionProgress
import com.droidforge.apk.inspector.ApkInspectionResult
import com.droidforge.core.LogLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.droidforge.data.ApkAnalyzer
import ru.droidforge.data.HistoryStore
import ru.droidforge.data.OperationLog

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private val tabs = listOf(
    Tab("home", "Главная", Icons.Default.Home),
    Tab("apps", "Приложения", Icons.Default.Android),
    Tab("compare", "Сравнение", Icons.Default.CompareArrows),
    Tab("resources", "Ресурсы", Icons.Default.FolderOpen),
    Tab("dex", "DEX", Icons.Default.Code),
    Tab("history", "История", Icons.Default.History),
    Tab("journal", "Журнал", Icons.Default.Terminal),
    Tab("modification", "Модиф.", Icons.Default.Build),
    Tab("monetization", "Монетизация", Icons.Default.Payments)
)

@Composable
fun DroidForgeApp() {
    val nav = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val history = remember(context) { HistoryStore(context.applicationContext) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progressLabel by remember { mutableStateOf("Подготовка анализа…") }
    var error by remember { mutableStateOf<String?>(null) }


    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val report = CurrentReport.value
        if (uri != null && report != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                            it.write(ru.droidforge.data.ApkReportExporter.toJson(report))
                        } ?: error("Не удалось открыть файл для записи")
                    }
                }
                val message = if (result.isSuccess) "Отчёт сохранён"
                    else "Ошибка экспорта: " + (result.exceptionOrNull()?.message ?: "неизвестная ошибка")
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedUri = uri
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            error = null
            nav.navigate("home") { launchSingleTop = true }
        }
    }

    fun analyze(uri: Uri) {
        if (busy) return
        busy = true
        progressLabel = "Подготовка анализа…"
        error = null
        val operationId = OperationLog.newOperationId()
        OperationLog.add(LogLevel.INFO, "Начат анализ APK", operationId = operationId)

        scope.launch {
            var lastStage: ApkInspectionProgress.Stage? = null
            try {
                val inspection = ApkAnalyzer(context.applicationContext).analyze(uri) { progress ->
                    if (progress.stage != lastStage) {
                        lastStage = progress.stage
                        val label = when (progress.stage) {
                            ApkInspectionProgress.Stage.COPYING -> "Копирование APK во временное хранилище…"
                            ApkInspectionProgress.Stage.READING_ARCHIVE -> "Проверка ZIP-структуры…"
                            ApkInspectionProgress.Stage.PARSING_MANIFEST -> "Чтение AndroidManifest.xml…"
                            ApkInspectionProgress.Stage.COMPLETE -> "Анализ завершён"
                        }
                        scope.launch(Dispatchers.Main.immediate) { progressLabel = label }
                        OperationLog.add(LogLevel.INFO, label.removeSuffix("…"), operationId = operationId)
                    }
                }
                when (inspection) {
                    is ApkInspectionResult.Success -> {
                        val report = inspection.report
                        history.add(report)
                        OperationLog.add(
                            LogLevel.INFO,
                            "Получены метаданные приложения",
                            "${report.packageName} • SHA-256: ${report.sha256.take(16)}…",
                            operationId
                        )
                        CurrentReport.value = report
                        nav.navigate("results")
                    }
                    is ApkInspectionResult.Failure -> {
                        error = inspection.message
                        OperationLog.add(
                            LogLevel.ERROR,
                            "Анализ APK не выполнен: ${inspection.error}",
                            inspection.message,
                            operationId
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message?.takeIf { it.isNotBlank() } ?: "Не удалось выполнить анализ APK"
                OperationLog.add(LogLevel.ERROR, "Ошибка анализа APK", error, operationId)
            } finally {
                busy = false
            }
        }
    }

    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    Scaffold(
        bottomBar = {
            if (current in tabs.map { it.route }) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = current == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { androidx.compose.material3.Icon(tab.icon, contentDescription = null) },
                            label = { androidx.compose.material3.Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") {
                HomeScreen(
                    selectedUri, busy, progressLabel, error,
                    onPick = { picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) },
                    onAnalyze = { selectedUri?.let(::analyze) },
                    onClearError = { error = null }
                )
            }
            composable("apps") { InstalledAppsScreen() }
            composable("compare") { ApkComparisonScreen() }
            composable("resources") { ApkResourceExplorerScreen() }
            composable("dex") { DexWorkbenchScreen() }
            composable("history") { HistoryScreen(history.read()) }
            composable("journal") { JournalScreen() }
            composable("modification") {
                ModificationLabScreen(
                    selectedUri = selectedUri,
                    onChooseApk = { picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) }
                )
            }
            composable("monetization") { MonetizationLabScreen() }
            composable("results") {
                val report = CurrentReport.value
                if (report != null) ResultsScreen(report, onBack = { nav.popBackStack() }, onExport = { exportLauncher.launch("droidforge-report-" + report.packageName + ".json") })
                else EmptyResultsScreen(onBack = { nav.popBackStack() })
            }
        }
    }
}
