package ru.droidforge.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidforge.apk.inspector.ApkInspectionResult
import com.droidforge.apk.inspector.model.ApkInspectionReport
import kotlinx.coroutines.launch
import ru.droidforge.data.ApkAnalyzer

private data class CompareRow(val group: String, val name: String, val oldValue: String, val newValue: String, val changed: Boolean)

@Composable
fun ApkComparisonScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var oldUri by remember { mutableStateOf<Uri?>(null) }
    var newUri by remember { mutableStateOf<Uri?>(null) }
    var oldReport by remember { mutableStateOf<ApkInspectionReport?>(null) }
    var newReport by remember { mutableStateOf<ApkInspectionReport?>(null) }
    var oldName by remember { mutableStateOf("Не выбран") }
    var newName by remember { mutableStateOf("Не выбран") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val oldPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { oldUri = uri; oldReport = null; oldName = uri.lastPathSegment?.substringAfterLast('/') ?: "APK A"; error = null }
    }
    val newPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { newUri = uri; newReport = null; newName = uri.lastPathSegment?.substringAfterLast('/') ?: "APK B"; error = null }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Сравнение APK", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Сопоставление двух версий приложения по метаданным, разрешениям, компонентам, DEX, библиотекам и подписи.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text("Версия A", fontWeight = FontWeight.SemiBold)
                Text(oldName, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { oldPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) { Text("Выбрать первый APK") }
                Spacer(Modifier.height(8.dp))
                Text("Версия B", fontWeight = FontWeight.SemiBold)
                Text(newName, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { newPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) { Text("Выбрать второй APK") }
                Button(
                    enabled = oldUri != null && newUri != null && !busy,
                    onClick = {
                        scope.launch {
                            busy = true; error = null; oldReport = null; newReport = null
                            try {
                                val analyzer = ApkAnalyzer(context.applicationContext)
                                when (val first = analyzer.analyze(oldUri!!)) {
                                    is ApkInspectionResult.Success -> oldReport = first.report
                                    is ApkInspectionResult.Failure -> error = "APK A: ${first.message}"
                                }
                                if (error == null) when (val second = analyzer.analyze(newUri!!)) {
                                    is ApkInspectionResult.Success -> newReport = second.report
                                    is ApkInspectionResult.Failure -> error = "APK B: ${second.message}"
                                }
                                if (error == null && oldReport?.packageName != newReport?.packageName) error = "В APK разные package name. Сравнение возможно, но это могут быть разные приложения."
                            } catch (failure: Exception) {
                                error = failure.message ?: "Не удалось сравнить APK"
                            } finally { busy = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (busy) "Анализируем оба APK…" else "Сравнить APK") }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }
        val a = oldReport
        val b = newReport
        if (a != null && b != null) {
            val rows = remember(a, b) { buildComparison(a, b) }
            val changed = rows.count { it.changed }
            Spacer(Modifier.height(12.dp))
            Text("Изменений найдено: $changed из ${rows.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(rows) { row ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (row.changed) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(row.group.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(row.name, fontWeight = FontWeight.SemiBold)
                            Text("A: ${row.oldValue}", style = MaterialTheme.typography.bodySmall)
                            Text("B: ${row.newValue}", style = MaterialTheme.typography.bodySmall)
                            Text(if (row.changed) "ИЗМЕНЕНО" else "Без изменений", style = MaterialTheme.typography.labelSmall, color = if (row.changed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private fun buildComparison(a: ApkInspectionReport, b: ApkInspectionReport): List<CompareRow> {
    val rows = mutableListOf<CompareRow>()
    fun add(group: String, name: String, left: Any?, right: Any?) {
        val l = left?.toString() ?: "—"
        val r = right?.toString() ?: "—"
        rows += CompareRow(group, name, l, r, l != r)
    }
    add("Приложение", "Название", a.applicationLabel, b.applicationLabel)
    add("Приложение", "Package name", a.packageName, b.packageName)
    add("Приложение", "Имя APK", a.sourceName, b.sourceName)
    add("Версия", "Version name", a.versionName, b.versionName)
    add("Версия", "Version code", a.versionCode, b.versionCode)
    add("Совместимость", "Минимальный SDK", a.minSdkVersion, b.minSdkVersion)
    add("Совместимость", "Целевой SDK", a.targetSdkVersion, b.targetSdkVersion)
    add("Совместимость", "Compile SDK", a.compileSdkVersion, b.compileSdkVersion)
    add("Размер", "Размер файла, байт", a.fileSizeBytes, b.fileSizeBytes)
    add("Архив", "Количество записей", a.archiveEntryCount, b.archiveEntryCount)
    add("DEX", "Количество DEX", a.dexFiles.size, b.dexFiles.size)
    add("Библиотеки", "Количество native-библиотек", a.nativeLibraries.size, b.nativeLibraries.size)
    add("Безопасность", "Debuggable", a.debuggable, b.debuggable)
    add("Безопасность", "Allow backup", a.allowBackup, b.allowBackup)
    add("Безопасность", "Cleartext traffic", a.usesCleartextTraffic, b.usesCleartextTraffic)
    add("Подпись", "Количество подписантов", a.signing?.signerCount, b.signing?.signerCount)
    add("Подпись", "SHA-256 сертификата", a.signing?.certificateSha256, b.signing?.certificateSha256)
    add("Подпись", "Субъект сертификата", a.signing?.certificateSubject, b.signing?.certificateSubject)
    add("Подпись", "Издатель сертификата", a.signing?.certificateIssuer, b.signing?.certificateIssuer)
    add("Подпись", "Срок действия сертификата", a.signing?.certificateNotAfter, b.signing?.certificateNotAfter)
    val oldPerms = a.requestedPermissions.toSet()
    val newPerms = b.requestedPermissions.toSet()
    add("Разрешения", "Количество запрошенных разрешений", oldPerms.size, newPerms.size)
    add("Разрешения", "Чувствительные разрешения", oldPerms.count { it.substringAfterLast('.').uppercase() in setOf("READ_SMS", "SEND_SMS", "RECORD_AUDIO", "CAMERA", "READ_CONTACTS", "ACCESS_FINE_LOCATION", "ACCESS_BACKGROUND_LOCATION", "REQUEST_INSTALL_PACKAGES") }, newPerms.count { it.substringAfterLast('.').uppercase() in setOf("READ_SMS", "SEND_SMS", "RECORD_AUDIO", "CAMERA", "READ_CONTACTS", "ACCESS_FINE_LOCATION", "ACCESS_BACKGROUND_LOCATION", "REQUEST_INSTALL_PACKAGES") })
    (oldPerms - newPerms).sorted().forEach { add("Удалённые разрешения", it, "Есть", "Нет") }
    (newPerms - oldPerms).sorted().forEach { add("Добавленные разрешения", it, "Нет", "Есть") }
    add("Компоненты", "Всего компонентов", a.components.size, b.components.size)
    add("Компоненты", "Экспортируемые компоненты", a.components.count { it.exported }, b.components.count { it.exported })
    add("Компоненты", "Отключённые компоненты", a.components.count { !it.enabled }, b.components.count { !it.enabled })
    add("Компоненты", "Activities", a.components.count { it.type.name == "ACTIVITY" }, b.components.count { it.type.name == "ACTIVITY" })
    add("Компоненты", "Services", a.components.count { it.type.name == "SERVICE" }, b.components.count { it.type.name == "SERVICE" })
    add("Компоненты", "Receivers", a.components.count { it.type.name == "RECEIVER" }, b.components.count { it.type.name == "RECEIVER" })
    add("Компоненты", "Providers", a.components.count { it.type.name == "PROVIDER" }, b.components.count { it.type.name == "PROVIDER" })
    add("Компоненты", "Компоненты с отдельным permission", a.components.count { !it.permission.isNullOrBlank() }, b.components.count { !it.permission.isNullOrBlank() })
    add("Компоненты", "Компоненты с отдельным process", a.components.count { !it.processName.isNullOrBlank() }, b.components.count { !it.processName.isNullOrBlank() })
    val oldComponents = a.components.associateBy { "${it.type}:${it.name}" }
    val newComponents = b.components.associateBy { "${it.type}:${it.name}" }
    (oldComponents.keys - newComponents.keys).sorted().forEach { add("Удалённые компоненты", it, "Есть", "Нет") }
    (newComponents.keys - oldComponents.keys).sorted().forEach { add("Добавленные компоненты", it, "Нет", "Есть") }
    (oldComponents.keys intersect newComponents.keys).sorted().forEach { key ->
        val x = oldComponents.getValue(key); val y = newComponents.getValue(key)
        add("Компонент", "$key • exported", x.exported, y.exported)
        add("Компонент", "$key • enabled", x.enabled, y.enabled)
        add("Компонент", "$key • permission", x.permission, y.permission)
        add("Компонент", "$key • process", x.processName, y.processName)
    }
    add("DEX", "Общий распакованный размер DEX", a.dexFiles.sumOf { it.uncompressedSizeBytes }, b.dexFiles.sumOf { it.uncompressedSizeBytes })
    add("DEX", "Общий сжатый размер DEX", a.dexFiles.sumOf { it.compressedSizeBytes }, b.dexFiles.sumOf { it.compressedSizeBytes })
    add("DEX", "Средний размер DEX", a.dexFiles.map { it.uncompressedSizeBytes }.average().takeIf { it.isFinite() }?.toLong(), b.dexFiles.map { it.uncompressedSizeBytes }.average().takeIf { it.isFinite() }?.toLong())
    val oldDex = a.dexFiles.associateBy { it.entryName }
    val newDex = b.dexFiles.associateBy { it.entryName }
    (oldDex.keys - newDex.keys).sorted().forEach { add("DEX удалён", it, "Есть", "Нет") }
    (newDex.keys - oldDex.keys).sorted().forEach { add("DEX добавлен", it, "Нет", "Есть") }
    (oldDex.keys intersect newDex.keys).sorted().forEach { key ->
        add("DEX", "$key • распакованный размер", oldDex.getValue(key).uncompressedSizeBytes, newDex.getValue(key).uncompressedSizeBytes)
        add("DEX", "$key • сжатый размер", oldDex.getValue(key).compressedSizeBytes, newDex.getValue(key).compressedSizeBytes)
    }
    add("Библиотеки", "Количество ABI", a.nativeLibraries.map { it.substringBefore('/') }.distinct().size, b.nativeLibraries.map { it.substringBefore('/') }.distinct().size)
    add("Подпись", "Есть сведения о сертификате", a.signing != null, b.signing != null)
    add("Подпись", "Несколько подписантов", a.signing?.multipleSigners, b.signing?.multipleSigners)
    add("Подпись", "Серийный номер сертификата", a.signing?.certificateSerialNumber, b.signing?.certificateSerialNumber)
    add("Подпись", "Сертификат действителен с", a.signing?.certificateNotBefore, b.signing?.certificateNotBefore)
    val oldLibs = a.nativeLibraries.toSet(); val newLibs = b.nativeLibraries.toSet()
    (oldLibs - newLibs).sorted().forEach { add("Библиотека удалена", it, "Есть", "Нет") }
    (newLibs - oldLibs).sorted().forEach { add("Библиотека добавлена", it, "Нет", "Есть") }
    return rows
}
