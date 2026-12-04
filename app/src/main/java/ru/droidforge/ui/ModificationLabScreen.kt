package ru.droidforge.ui

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidforge.modification.ApkWorkspace
import com.droidforge.modification.ApkWorkspaceManager
import com.droidforge.modification.WorkspaceVerification
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun ModificationLabScreen(selectedUri: Uri?, onChooseApk: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var workspace by remember { mutableStateOf<ApkWorkspace?>(null) }
    var verification by remember { mutableStateOf<WorkspaceVerification?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        workspace = withContext(Dispatchers.IO) {
            ApkWorkspaceManager(File(context.filesDir, "modification-workspaces")).listWorkspaces().firstOrNull()
        }
        if (workspace != null) message = "Восстановлена последняя рабочая сессия."
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.padding(4.dp))
            Column {
                Text("APK Modification Lab", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Рабочая копия, контроль целостности и подготовка к редактированию", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Исходный APK", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(selectedUri?.lastPathSegment?.substringAfterLast('/') ?: "Файл пока не выбран", maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = onChooseApk, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                    androidx.compose.material3.Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Text("Выбрать APK")
                }
                Button(
                    onClick = {
                        val uri = selectedUri ?: return@Button
                        busy = true
                        message = null
                        verification = null
                        scope.launch {
                            try {
                                workspace = withContext(Dispatchers.IO) {
                                    val input = File(context.cacheDir, "mod-lab-${UUID.randomUUID()}.apk")
                                    try {
                                        val source = context.contentResolver.openInputStream(uri) ?: error("Не удалось открыть выбранный APK")
                                        source.use { stream ->
                                            input.outputStream().use { output ->
                                                val buffer = ByteArray(64 * 1024)
                                                var total = 0L
                                                while (true) {
                                                    val count = stream.read(buffer)
                                                    if (count < 0) break
                                                    total += count
                                                    require(total <= ApkWorkspaceManager.DEFAULT_MAX_APK_BYTES) { "APK превышает лимит 512 МБ" }
                                                    output.write(buffer, 0, count)
                                                }
                                            }
                                        }
                                        ApkWorkspaceManager(File(context.filesDir, "modification-workspaces")).createWorkspace(input)
                                    } finally { input.delete() }
                                }
                                message = "Рабочая копия создана. Оригинал сохранён отдельно."
                            } catch (failure: Exception) {
                                message = failure.message ?: "Не удалось создать рабочую копию"
                            } finally { busy = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = selectedUri != null && !busy
                ) {
                    if (busy) CircularProgressIndicator(Modifier.height(18.dp), strokeWidth = 2.dp) else Text("Создать рабочую копию")
                }
            }
        }
        if (busy) Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator()
                Text("Проверка APK и создание рабочей сессии…", Modifier.padding(start = 12.dp))
            }
        }
        workspace?.let { active ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Рабочая сессия создана", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("ID: ${active.id}", style = MaterialTheme.typography.bodySmall)
                    Text("Записей ZIP: ${active.entryCount}")
                    Text("Распакованный объём: ${active.uncompressedBytes / 1024} КБ")
                    Text("SHA-256 оригинала", fontWeight = FontWeight.SemiBold)
                    Text(active.originalSha256, style = MaterialTheme.typography.bodySmall)
                    Text("Оригинал и рабочая копия хранятся отдельно.", color = MaterialTheme.colorScheme.primary)
                    OutlinedButton(onClick = {
                        scope.launch {
                            verification = withContext(Dispatchers.IO) {
                                ApkWorkspaceManager(File(context.filesDir, "modification-workspaces")).verify(active)
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Проверить целостность") }
                    verification?.let { result ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Icon(
                                if (result.originalIntact && result.workingCopyExists) Icons.Default.CheckCircle else Icons.Default.Security,
                                contentDescription = null,
                                tint = if (result.originalIntact && result.workingCopyExists) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                            Text(
                                if (!result.originalIntact) "Оригинал изменён или отсутствует"
                                else if (!result.workingCopyExists) "Рабочая копия отсутствует"
                                else if (result.workingCopyModified) "Изменена только рабочая копия; оригинал цел"
                                else "Обе копии пока совпадают",
                                Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        }
        message?.let { Card(Modifier.fillMaxWidth()) {
            Text(it, Modifier.padding(16.dp), color = if (it.startsWith("Рабочая")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        } }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Следующие инструменты", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Редактор Manifest и ресурсов → просмотр Smali → сравнение изменений → пересборка и подпись тестового APK.")
                Text("Billing Lab проверит серверную валидацию и тестовые ответы. Рекламный модуль будет работать с конфигурацией собственных приложений.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
