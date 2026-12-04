package ru.droidforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidforge.apk.inspector.model.ApkInspectionReport
import com.droidforge.apk.inspector.model.ComponentType
import com.droidforge.apk.inspector.security.ManifestSecurityAnalyzer
import com.droidforge.apk.inspector.security.AdvertisingSdkAnalyzer
import com.droidforge.apk.inspector.security.BillingSdkAnalyzer
import com.droidforge.security.core.FindingSeverity as CoreSeverity
import com.droidforge.security.core.SecurityReportBuilder
import com.droidforge.core.LogEvent
import com.droidforge.core.LogLevel
import ru.droidforge.data.HistoryItem
import ru.droidforge.data.OperationLog
import ru.droidforge.data.exportedCount
import ru.droidforge.data.riskCount
import ru.droidforge.data.timeLabel
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun PageTitle(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

@Composable
fun HomeScreen(uri: android.net.Uri?, busy: Boolean, progressLabel: String, error: String?, onPick: () -> Unit, onAnalyze: () -> Unit, onClearError: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp)) {
        PageTitle("DroidForge", "Инструменты анализа Android-приложений")
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Android, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Рабочее пространство", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("Безопасный анализ APK-файлов", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Panel(Modifier.fillMaxWidth()) {
            Text("Выберите APK", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text("Откройте файл из памяти устройства или облачного хранилища. Оригинал не изменяется.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(18.dp))
            OutlinedButton(onClick = onPick, modifier = Modifier.fillMaxWidth().height(54.dp), enabled = !busy) {
                Icon(Icons.Default.FolderOpen, null)
                Spacer(Modifier.width(10.dp))
                Text("Выбрать APK")
            }
            if (uri != null) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text(uri.lastPathSegment?.substringAfterLast('/') ?: "Файл выбран", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = onAnalyze, enabled = !busy, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Начать анализ")
                }
            }
        }
        if (busy) {
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(progressLabel, modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (error != null) {
            Spacer(Modifier.height(16.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(error, Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer, maxLines = 5, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = onClearError) { Text("Закрыть") }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("DroidForge • Android 9 и новее", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun ResultsScreen(report: ApkInspectionReport, onBack: () -> Unit, onExport: () -> Unit) {
    var section by remember(report.sha256) { mutableIntStateOf(0) }
    val sections = listOf("Обзор", "Безопасность", "Разрешения", "Активности", "Сервисы", "Приёмники", "Провайдеры", "DEX")
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Назад") }
            Column(Modifier.weight(1f)) {
                Text("Результаты анализа", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(report.sourceName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TextButton(onClick = onExport) { Text("Экспорт JSON") }
        }
        ScrollableTabRow(selectedTabIndex = section, edgePadding = 8.dp) {
            sections.forEachIndexed { index, label -> Tab(selected = section == index, onClick = { section = index }, text = { Text(label, maxLines = 1) }) }
        }
        when (section) {
            0 -> Overview(report)
            1 -> SecurityScreen(report)
            2 -> PermissionList(report)
            3 -> ComponentList(report, ComponentType.ACTIVITY, "Активности")
            4 -> ComponentList(report, ComponentType.SERVICE, "Сервисы")
            5 -> ComponentList(report, ComponentType.RECEIVER, "Приёмники")
            6 -> ComponentList(report, ComponentType.PROVIDER, "Провайдеры")
            else -> DexList(report)
        }
    }
}

@Composable
private fun SecurityScreen(report: ApkInspectionReport) {
    val securityReport = remember(report.sha256) {
        SecurityReportBuilder.build(
            targetName = report.packageName,
            analyzerIds = listOf(ManifestSecurityAnalyzer.id, AdvertisingSdkAnalyzer.id, BillingSdkAnalyzer.id),
            findings = ManifestSecurityAnalyzer.analyze(report) + AdvertisingSdkAnalyzer.analyze(report) + BillingSdkAnalyzer.analyze(report)
        )
    }
    val findings = securityReport.findings
    val high = findings.count { it.severity == CoreSeverity.CRITICAL || it.severity == CoreSeverity.HIGH }
    val medium = findings.count { it.severity == CoreSeverity.MEDIUM }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { Panel(Modifier.fillMaxWidth()) {
            Text("Единый отчёт безопасности", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("Высокий", high.toString(), Modifier.weight(1f))
                Metric("Средний", medium.toString(), Modifier.weight(1f))
                Metric("Всего", findings.size.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text("Анализатор: ${securityReport.analyzerIds.joinToString()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Включены проверки Manifest, рекламных и платёжных SDK. Наличие SDK не доказывает показ рекламы или уязвимость платёжного потока.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } }
        items(findings, key = { it.analyzerId + ":" + it.id }) { finding -> Panel(Modifier.fillMaxWidth()) {
            val severityLabel = when (finding.severity) {
                CoreSeverity.CRITICAL -> "КРИТИЧЕСКИЙ РИСК"
                CoreSeverity.HIGH -> "ВЫСОКИЙ РИСК"
                CoreSeverity.MEDIUM -> "ТРЕБУЕТ ВНИМАНИЯ"
                CoreSeverity.LOW -> "НИЗКИЙ РИСК"
                CoreSeverity.INFO -> "ИНФОРМАЦИЯ"
            }
            val confidenceLabel = when (finding.confidence) {
                com.droidforge.security.core.FindingConfidence.CONFIRMED -> "Подтверждено"
                com.droidforge.security.core.FindingConfidence.HIGH -> "Высокая"
                com.droidforge.security.core.FindingConfidence.MEDIUM -> "Средняя"
                com.droidforge.security.core.FindingConfidence.LOW -> "Низкая"
            }
            Text(severityLabel, color = when (finding.severity) {
                CoreSeverity.CRITICAL, CoreSeverity.HIGH -> MaterialTheme.colorScheme.error
                CoreSeverity.MEDIUM -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.secondary
            }, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(finding.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(5.dp))
            Text(finding.description, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Text("Категория: ${finding.category} • Достоверность: $confidenceLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            finding.evidence.forEach { evidence ->
                Text("Доказательство (${evidence.source}): ${evidence.value}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            Text("Рекомендация: ${finding.recommendation}", style = MaterialTheme.typography.bodySmall)
        } }
    }
}

@Composable
private fun Overview(report: ApkInspectionReport) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text(report.applicationLabel, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(report.packageName, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Metric("Разрешения", report.requestedPermissions.size.toString(), Modifier.weight(1f))
                    Metric("Компоненты", report.components.size.toString(), Modifier.weight(1f))
                    Metric("DEX", report.dexFiles.size.toString(), Modifier.weight(1f))
                }
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("Сведения о приложении", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                InfoRow("Имя файла", report.sourceName)
                InfoRow("Версия", report.versionName ?: "не указана")
                InfoRow("Код версии", report.versionCode.toString())
                InfoRow("Минимальный SDK", sdkLabel(report.minSdkVersion))
                InfoRow("Целевой SDK", sdkLabel(report.targetSdkVersion))
                InfoRow("Compile SDK", report.compileSdkVersion?.toString() ?: "недоступен на этой версии Android")
                InfoRow("Размер APK", formatBytes(report.fileSizeBytes))
                InfoRow("Элементов архива", report.archiveEntryCount.toString())
                InfoRow("Режим отладки", if (report.debuggable) "Включён" else "Выключен")
                InfoRow("Резервное копирование", report.allowBackup?.let { if (it) "Разрешено" else "Запрещено" } ?: "Недоступно")
                InfoRow("Cleartext-трафик", report.usesCleartextTraffic?.let { if (it) "Разрешён" else "Запрещён" } ?: "Недоступно")
                report.signing?.let { signing ->
                    Spacer(Modifier.height(8.dp))
                    Text("Подпись и сертификат", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    InfoRow("Подписантов", signing.signerCount.toString())
                    InfoRow("Субъект", signing.certificateSubject ?: "неизвестен")
                    InfoRow("Издатель", signing.certificateIssuer ?: "неизвестен")
                    InfoRow("SHA-256 сертификата", signing.certificateSha256 ?: "недоступен")
                    InfoRow("Действителен до", signing.certificateNotAfter ?: "неизвестно")
                }
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (report.riskCount > 0 || report.exportedCount > 0) Icons.Default.Warning else Icons.Default.Security, null,
                        tint = if (report.riskCount > 0 || report.exportedCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("Сводка внимания", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                InfoRow("Чувствительные разрешения", report.riskCount.toString())
                InfoRow("Экспортируемые компоненты", report.exportedCount.toString())
                Text("Это первичная инвентаризация, а не заключение о безопасности приложения.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("SHA-256", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(report.sha256, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)).padding(12.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(label, modifier = Modifier.weight(0.9f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(value, modifier = Modifier.weight(1.1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PermissionList(report: ApkInspectionReport) {
    var query by remember(report.sha256) { mutableStateOf("") }
    val shown = report.requestedPermissions.filter { it.contains(query.trim(), ignoreCase = true) }
    if (report.requestedPermissions.isEmpty()) EmptyListMessage("Запрошенные разрешения не найдены")
    else Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text("Поиск разрешений") },
            placeholder = { Text("Например, CAMERA или LOCATION") }
        )
        Text("Показано: ${shown.size} из ${report.requestedPermissions.size}", modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        if (shown.isEmpty()) EmptyListMessage("Разрешения по запросу не найдены")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(shown, key = { it }) { permission ->
                Panel(Modifier.fillMaxWidth()) {
                    Text(permission.substringAfterLast('.'), fontWeight = FontWeight.SemiBold)
                    Text(permission, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (permission.substringAfterLast('.').uppercase() in setOf("READ_SMS", "SEND_SMS", "RECORD_AUDIO", "CAMERA", "READ_CONTACTS", "ACCESS_FINE_LOCATION", "REQUEST_INSTALL_PACKAGES")) {
                        Text("Требует внимания", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ComponentList(report: ApkInspectionReport, type: ComponentType, title: String) {
    var query by remember(report.sha256, type) { mutableStateOf("") }
    var filter by remember(report.sha256, type) { mutableStateOf("Все") }
    val components = report.components.filter { component ->
        component.type == type &&
            (query.isBlank() || component.name.contains(query.trim(), true) ||
                component.permission.orEmpty().contains(query.trim(), true) ||
                component.processName.orEmpty().contains(query.trim(), true)) &&
            when (filter) {
                "Экспортируемые" -> component.exported
                "Отключённые" -> !component.enabled
                else -> true
            }
    }
    val total = report.components.count { it.type == type }
    if (total == 0) EmptyListMessage("$title не обнаружены")
    else Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text("Поиск компонентов") },
            placeholder = { Text("Имя, разрешение или процесс") }
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Все", "Экспортируемые", "Отключённые").forEach { value ->
                FilterChip(selected = filter == value, onClick = { filter = value }, label = { Text(value) })
            }
        }
        Text("Показано: ${components.size} из $total", modifier = Modifier.padding(bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        if (components.isEmpty()) EmptyListMessage("Компоненты по заданным условиям не найдены")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            itemsIndexed(components, key = { index, component -> "${component.type.name}:${component.name}:$index" }) { _, component ->
                Panel(Modifier.fillMaxWidth()) {
                    Text(component.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadge(if (component.exported) "Экспортируется" else "Не экспортируется", component.exported)
                        StatusBadge(if (component.enabled) "Включён" else "Отключён", component.enabled)
                    }
                    component.permission?.let { InfoRow("Разрешение", it) }
                    component.readPermission?.let { InfoRow("Разрешение на чтение", it) }
                    component.writePermission?.let { InfoRow("Разрешение на запись", it) }
                    component.processName?.let { InfoRow("Процесс", it) }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(text: String, positive: Boolean) {
    Surface(color = if (positive) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(50)) {
        Text(text, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            color = if (positive) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun DexList(report: ApkInspectionReport) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("DEX-файлы", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Найдено: ${report.dexFiles.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (report.dexFiles.isEmpty()) item { EmptyListMessage("DEX-файлы не обнаружены") }
        else items(report.dexFiles, key = { it.entryName }) { dex ->
            Panel(Modifier.fillMaxWidth()) {
                Text(dex.entryName, fontWeight = FontWeight.SemiBold)
                InfoRow("Размер", formatBytes(dex.uncompressedSizeBytes))
                InfoRow("В архиве", formatBytes(dex.compressedSizeBytes))
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("Нативные библиотеки", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (report.nativeLibraries.isEmpty()) Text("Не найдены", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else report.nativeLibraries.forEach { Text(it, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun EmptyListMessage(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun EmptyResultsScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Отчёт не найден")
        TextButton(onClick = onBack) { Text("Вернуться") }
    }
}

@Composable
fun HistoryScreen(items: List<HistoryItem>) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        PageTitle("История", "Последние 100 успешно проанализированных APK")
        if (items.isEmpty()) EmptyListMessage("История пока пуста")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items) { item ->
                Panel(Modifier.fillMaxWidth()) {
                    Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.packageName, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.time)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    Text("SHA-256: ${item.sha.take(20)}…", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun JournalScreen() {
    val events by OperationLog.events.collectAsState()
    var filter by remember { mutableStateOf("Все") }
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { PageTitle("Журнал операций", "События текущего сеанса") }
            TextButton(onClick = { OperationLog.clear() }) { Text("Очистить") }
        }
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Поиск по журналу") })
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Все", "DEBUG", "INFO", "WARN", "ERROR").forEach { value ->
                FilterChip(selected = filter == value, onClick = { filter = value }, label = { Text(value) })
            }
        }
        Spacer(Modifier.height(10.dp))
        val shown = events.filter { event ->
            (filter == "Все" || event.level.name == filter) &&
                (query.isBlank() || event.message.contains(query, true) || event.tag.contains(query, true) ||
                    event.details.values.any { it.contains(query, true) })
        }
        if (shown.isEmpty()) EmptyListMessage("Событий по этому фильтру нет")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.id }) { event -> LogEventCard(event) }
        }
    }
}

@Composable
private fun LogEventCard(event: LogEvent) {
    Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(event.timeLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.width(8.dp))
            Text(event.level.name, color = when (event.level) {
                LogLevel.ERROR -> MaterialTheme.colorScheme.error
                LogLevel.WARN -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.secondary
            }, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(event.tag, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
        Text(event.message, fontWeight = FontWeight.Medium)
        event.details.values.forEach { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        event.operationId?.let { Text("Операция: ${it.value.take(8)}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall) }
    }
}

private fun sdkLabel(value: Int): String = if (value > 0) value.toString() else "не указано"
private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f МБ", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format(Locale.getDefault(), "%.1f КБ", bytes / 1024.0)
    else -> "$bytes Б"
}
