package ru.droidforge.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.droidforge.dex.DexInspector
import ru.droidforge.dex.DexSummary
import ru.droidforge.dex.DexBytecodeDisassembler
import ru.droidforge.dex.DisassembledMethod
import ru.droidforge.dex.DexAuditAnalyzer
import ru.droidforge.dex.BillingFlowAudit
import ru.droidforge.dex.AdvertisingSdkAudit
import ru.droidforge.dex.DexOpcodeAnalyzer
import ru.droidforge.dex.DexMethodAnalyzer
import ru.droidforge.dex.DexControlFlowAnalyzer
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipFile

private const val MAX_APK_BYTES = 512L * 1024 * 1024
private const val MAX_DEX_BYTES = 128L * 1024 * 1024
private const val MAX_TOTAL_DEX_BYTES = 256L * 1024 * 1024
private const val MAX_DEX_FILES = 32

@Composable
fun DexWorkbenchScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dexFiles by remember { mutableStateOf<List<Triple<String, DexSummary, List<DisassembledMethod>>>>(emptyList()) }
    var selected by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("Строки") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var apkName by remember { mutableStateOf("APK не выбран") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            error = null
            dexFiles = emptyList()
            selected = 0
            query = ""
            apkName = uri.lastPathSegment?.substringAfterLast('/') ?: "APK"
            scope.launch {
                try {
                    val parsed = withContext(Dispatchers.IO) {
                        val temp = File.createTempFile("df-dex-", ".apk", context.cacheDir)
                        try {
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                temp.outputStream().use { output ->
                                    val buffer = ByteArray(64 * 1024)
                                    var total = 0L
                                    while (true) {
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        total += count
                                        require(total <= MAX_APK_BYTES) { "APK превышает лимит 512 МБ" }
                                        output.write(buffer, 0, count)
                                    }
                                }
                            } ?: throw IllegalStateException("Не удалось открыть выбранный APK")

                            ZipFile(temp).use { zip ->
                                val entries = zip.entries().asSequence()
                                    .filter { !it.isDirectory && DEX_NAME.matches(it.name) }
                                    .map { it.name }
                                    .sortedWith(compareBy<String> { dexOrdinal(it) }.thenBy { it })
                                    .take(MAX_DEX_FILES)
                                    .toList()
                                val results = mutableListOf<Triple<String, DexSummary, List<DisassembledMethod>>>()
                                var totalDexBytes = 0L
                                for (name in entries) {
                                    val entry = zip.getEntry(name) ?: continue
                                    require(entry.size in 1..MAX_DEX_BYTES) {
                                        "DEX $name пуст или превышает лимит 128 МБ"
                                    }
                                    totalDexBytes += entry.size
                                    require(totalDexBytes <= MAX_TOTAL_DEX_BYTES) {
                                        "Суммарный размер DEX превышает лимит 256 МБ"
                                    }
                                    val bytes = zip.getInputStream(entry).use {
                                        readBounded(it, MAX_DEX_BYTES)
                                    }
                                    results += Triple(name, DexInspector.inspect(bytes), DexBytecodeDisassembler.disassemble(bytes))
                                }
                                results
                            }
                        } finally {
                            temp.delete()
                        }
                    }
                    dexFiles = parsed
                    if (parsed.isEmpty()) error = "В APK не найдены classes.dex и дополнительные DEX-файлы"
                    if (parsed.size == MAX_DEX_FILES) {
                        error = "Показаны первые $MAX_DEX_FILES DEX-файлов (ограничение безопасности)"
                    }
                } catch (failure: Exception) {
                    error = failure.message ?: "Ошибка чтения DEX"
                } finally {
                    busy = false
                }
            }
        }
    }

    val currentEntry = dexFiles.getOrNull(selected)
    val current = currentEntry?.second
    val bytecode = currentEntry?.third.orEmpty()
    val audit = current?.let { DexAuditAnalyzer.analyze(it) }
    val billingAudit = current?.let { BillingFlowAudit.analyze(it) }
    val opcodeMetrics = remember(bytecode) { DexOpcodeAnalyzer.analyze(bytecode) }
    val methodMetrics = remember(bytecode) { DexMethodAnalyzer.summarize(bytecode) }
    val controlFlow = remember(bytecode) { bytecode.map { it to DexControlFlowAnalyzer.analyze(it) } }
    val rows = when (mode) {
        "Классы" -> current?.classes.orEmpty()
        "Методы" -> current?.methods.orEmpty()
        "Поля" -> current?.fields.orEmpty()
        "Байт-код" -> bytecode.flatMap { method -> listOf(method.signature) + method.instructions.map { "  " + it } }
        "Аудит" -> audit?.findings.orEmpty().map { "[${it.severity}] ${it.title} — ${it.evidence}" } + billingAudit?.toDisplayRows().orEmpty() + current?.let { AdvertisingSdkAudit.toDisplayRows(it) }.orEmpty()
        "Потоки" -> controlFlow.flatMap { (method, flow) ->
            listOf("${method.signature} — ${flow.blocks.size} блоков, ${flow.branchTargets.size} целей переходов, ${flow.invalidTargets.size} неверных целей") +
                flow.blocks.map { block ->
                    "  #${block.startAddress.toString(16)}–#${block.endAddressExclusive.toString(16)}: ${block.instructionCount} инструкций; " +
                        "следующие: ${block.successors.joinToString { it.toString(16) }.ifBlank { "нет" }}"
                } + flow.invalidTargets.map { "  ⚠ неверная цель перехода: #${it.toString(16)}" }
        }
        "Статистика" -> listOf(
            "Всего инструкций: ${opcodeMetrics.totalInstructions}",
            "Переходы: ${opcodeMetrics.branchInstructions}",
            "Вызовы методов: ${opcodeMetrics.invokeInstructions}",
            "Доступ к полям: ${opcodeMetrics.fieldInstructions}",
            "Константы: ${opcodeMetrics.constantInstructions}",
            "Возвраты: ${opcodeMetrics.returnInstructions}",
            "Неизвестные инструкции: ${opcodeMetrics.unknownInstructions}"
        ) + opcodeMetrics.opcodeCounts.map { "${it.key}: ${it.value}" } +
            methodMetrics.sortedByDescending { it.instructionCount }.take(100).map {
                "${it.signature} — ${it.instructionCount} инструкций, ${it.branchCount} переходов, ${it.invokeCount} вызовов"
            }
        else -> current?.strings.orEmpty()
    }
    val filtered = remember(rows, query) {
        rows.filter { query.isBlank() || it.contains(query.trim(), ignoreCase = true) }.take(5000)
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("DEX и код", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Просмотр DEX, дизассемблирование и эвристический аудит поведения/безопасности. " +
                "Байт-код не запускается, исходный APK не меняется.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy
        ) { Text("Выбрать APK для анализа DEX") }
        Text(apkName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

        if (current != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                dexFiles.forEachIndexed { index, pair ->
                    FilterChip(selected == index, { selected = index; query = "" }, { Text(pair.first) })
                }
            }
            Text(
                "DEX ${current.version} • ${current.fileSize} Б • checksum ${current.checksum} • SHA-1 ${current.signatureSha1.take(12)}…",
                style = MaterialTheme.typography.bodySmall
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Stat("Строки", current.stringCount.toString(), Modifier.weight(1f))
                Stat("Типы", current.typeCount.toString(), Modifier.weight(1f))
                Stat("Методы", current.methodCount.toString(), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Stat("Классы", current.classCount.toString(), Modifier.weight(1f))
                Stat("Поля", current.fieldCount.toString(), Modifier.weight(1f))
                Stat("Прототипы", current.protoCount.toString(), Modifier.weight(1f))
            }
            Text(
                "Заголовок: endian 0x${current.endianTag.toString(16)} • map 0x${current.mapOffset.toString(16)} • " +
                    "link ${current.linkSize} Б • data ${current.dataSize} Б",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "SHA-1: ${if (current.signatureValid) "совпадает" else "НЕ совпадает"} • " +
                    "Adler-32: ${if (current.checksumValid) "совпадает" else "НЕ совпадает"}",
                color = if (current.signatureValid && current.checksumValid)
                    MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelMedium
            )
            if (mode == "Байт-код" && bytecode.isEmpty()) Text("В DEX не найдено доступных code_item либо методы отсутствуют.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (mode == "Потоки") Text("Статический граф базовых блоков. Адреса и переходы вычислены по дизассемблированным инструкциям; код не исполняется.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            current.warnings.forEach {
                Text("⚠ $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Строки", "Классы", "Методы", "Поля", "Байт-код", "Потоки", "Аудит", "Статистика").forEach { tab ->
                    FilterChip(mode == tab, { mode = tab; query = "" }, { Text(tab) })
                }
            }
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text("Поиск: ${mode.lowercase()}") }, singleLine = true
            )
            Text("Показано ${filtered.size} из ${rows.size}", style = MaterialTheme.typography.labelSmall)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(filtered) { row ->
                    Card(Modifier.fillMaxWidth().clickable { query = row }) {
                        Text(row, Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            Text("Выбери APK — здесь появятся строки, классы, методы, поля и байт-код.", Modifier.padding(top = 12.dp))
        }
    }
}

private val DEX_NAME = Regex("classes(\\d*)\\.dex")

private fun dexOrdinal(name: String): Int =
    name.removePrefix("classes").removeSuffix(".dex").toIntOrNull() ?: 1

private fun readBounded(input: java.io.InputStream, maxBytes: Long): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        total += count
        require(total <= maxBytes) { "Распакованный DEX превысил лимит 128 МБ" }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

@Composable
private fun Stat(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
