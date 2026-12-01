package ru.droidforge.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import ru.droidforge.data.ApkAnalyzer
import ru.droidforge.data.HistoryStore
import ru.droidforge.data.OperationLog

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private val tabs = listOf(
    Tab("home", "Главная", Icons.Default.Home),
    Tab("history", "История", Icons.Default.History),
    Tab("journal", "Журнал", Icons.Default.Terminal)
)

@Composable
fun DroidForgeApp() {
    val nav = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val history = remember { HistoryStore(context) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedUri = uri
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            nav.navigate("home")
        }
    }
    fun analyze(uri: Uri) {
        if (busy) return
        busy = true
        error = null
        OperationLog.add(ru.droidforge.data.LogLevel.INFO, "Начат анализ APK")
        scope.launch {
            runCatching { ApkAnalyzer(context).analyze(uri) }
                .onSuccess { report ->
                    history.add(report)
                    OperationLog.add(ru.droidforge.data.LogLevel.INFO, "Анализ завершён", report.packageName)
                    nav.currentBackStackEntry?.savedStateHandle?.set("report", report)
                    nav.navigate("results")
                }
                .onFailure {
                    error = it.message ?: "Не удалось выполнить анализ"
                    OperationLog.add(ru.droidforge.data.LogLevel.ERROR, "Ошибка анализа", error)
                }
            busy = false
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
                            onClick = { nav.navigate(tab.route) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true } },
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
                HomeScreen(selectedUri, busy, error, onPick = { picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) },
                    onAnalyze = { selectedUri?.let(::analyze) }, onClearError = { error = null })
            }
            composable("history") { HistoryScreen(history.read()) }
            composable("journal") { JournalScreen() }
            composable("results") {
                val report = nav.previousBackStackEntry?.savedStateHandle?.get<ru.droidforge.data.ApkReport>("report")
                if (report != null) ResultsScreen(report, onBack = { nav.popBackStack() })
                else EmptyResultsScreen(onBack = { nav.popBackStack() })
            }
        }
    }
}
