package ru.droidforge.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.droidforge.monetization.*

@Composable
fun MonetizationLabScreen() {
    var revision by remember { mutableIntStateOf(0) }
    val report=remember(revision) { MonetizationScenarioLab.run() }
    var endpoint by remember { mutableStateOf("") }
    var bearerToken by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(false) }
    var backendBusy by remember { mutableStateOf(false) }
    var backendError by remember { mutableStateOf<String?>(null) }
    var backendReport by remember { mutableStateOf<BackendSuiteReport?>(null) }
    var gradleSource by remember { mutableStateOf("") }
    var adAudit by remember { mutableStateOf<AdBuildAuditReport?>(null) }
    val scope=rememberCoroutineScope()

    LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(vertical=18.dp)) {
        item {
            Text("Лаборатория монетизации",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Негативные тесты правил выдачи покупок и рекламных наград. Локальные сценарии используют только синтетические данные.",
                style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))
            Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Локальная эталонная модель",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                    Text("${report.passed} из ${report.total} проверок пройдено",style=MaterialTheme.typography.headlineSmall)
                    Text(if(report.failed==0) "Эталонная политика отклонила все отрицательные сценарии." else "Обнаружены расхождения.",
                        color=if(report.failed==0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                }
            }
            OutlinedButton(onClick={revision++},modifier=Modifier.fillMaxWidth()) { Text("Повторить локальные сценарии") }
            Spacer(Modifier.height(12.dp))
            Text("Проверка собственного тестового backend",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            Text("Отправляет 8 синтетических сценариев на отдельный HTTPS endpoint. Адрес должен содержать /test/, /sandbox/, /staging/ или /qa/. Production URL блокируются.",
                style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(endpoint,{endpoint=it;backendReport=null;backendError=null},modifier=Modifier.fillMaxWidth(),
                label={Text("HTTPS URL тестового endpoint")},singleLine=true,placeholder={Text("https://api.example.com/test/monetization")})
            OutlinedTextField(bearerToken,{bearerToken=it},modifier=Modifier.fillMaxWidth(),
                label={Text("Bearer token (необязательно)")},singleLine=true,visualTransformation=PasswordVisualTransformation())
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked=confirmed,onCheckedChange={confirmed=it})
                Text("Подтверждаю: endpoint мой, это изолированная тестовая среда, не production.")
            }
            Button(onClick={
                backendBusy=true;backendError=null;backendReport=null
                val target=endpoint;val secret=bearerToken
                scope.launch {
                    try { backendReport=withContext(Dispatchers.IO) { MonetizationBackendClient().runSuite(target,secret) } }
                    catch(failure:Exception) { backendError=failure.message?:"Не удалось выполнить тесты." }
                    finally { backendBusy=false }
                }
            },enabled=confirmed&&!backendBusy&&endpoint.isNotBlank(),modifier=Modifier.fillMaxWidth()) {
                Text(if(backendBusy) "Выполняется проверка…" else "Запустить тесты на backend")
            }
            backendError?.let { Text(it,color=MaterialTheme.colorScheme.error) }
            backendReport?.let { BackendReportCard(it) }
            Spacer(Modifier.height(14.dp))
            Text("Аудит рекламной конфигурации",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            Text("Вставь содержимое app/build.gradle.kts или соответствующий фрагмент. Проверка не меняет файлы и не отключает рекламу автоматически.",
                style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(gradleSource,{gradleSource=it;adAudit=null},modifier=Modifier.fillMaxWidth(),
                label={Text("Gradle-конфигурация собственного приложения")},minLines=4,maxLines=8)
            OutlinedButton(onClick={adAudit=AdBuildConfigAudit.analyze(gradleSource)},enabled=gradleSource.isNotBlank(),modifier=Modifier.fillMaxWidth()) {
                Text("Проверить рекламные зависимости")
            }
            adAudit?.let { AdBuildAuditCard(it) }
            Text("Шаблон двух вариантов сборки",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
            CodeCard(AdBuildConfigAudit.adFreeGradleSnippet())
            Text("Шаблон условной инициализации SDK",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
            CodeCard(AdBuildConfigAudit.sourceGateSnippet())
            Spacer(Modifier.height(12.dp))
            Text("Проверка покупок",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        }
        items(report.purchaseResults,key={it.id}) { ScenarioCard(it) }
        item { Text("Проверка рекламных наград",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold) }
        items(report.rewardResults,key={it.id}) { ScenarioCard(it) }
        item {
            Spacer(Modifier.height(10.dp))
            Text("Backend-адаптер отправляет только синтетические fixtures. Он не создаёт реальные покупки, не обращается к Google Play и не изменяет реальные entitlement. Для replay-сценария тестовый сервер должен использовать собственное изолированное состояние.",
                style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BackendReportCard(report:BackendSuiteReport) {
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Text("Backend: ${report.passed}/${report.total} пройдено",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            Text("Хост: ${report.endpointHost}")
            report.results.forEach { result ->
                Text((if(result.passed) "✓ " else "✕ ")+result.title+" — ожидалось ${result.expectedDecision}, получено ${result.actualDecision?:"нет ответа"}",
                    color=if(result.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodyMedium)
                Text(result.detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AdBuildAuditCard(report:AdBuildAuditReport) {
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text("Рекламные SDK: ${report.detectedSdkNames.size}",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            report.findings.forEach { finding ->
                Text("${finding.severity} • ${finding.title}",fontWeight=FontWeight.SemiBold)
                Text(finding.evidence,style=MaterialTheme.typography.bodySmall)
                Text(finding.recommendation,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CodeCard(code:String) {
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)) {
        Text(code,modifier=Modifier.fillMaxWidth().padding(12.dp),style=MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ScenarioCard(result:MonetizationScenarioResult) {
    Card(colors=CardDefaults.cardColors(containerColor=if(result.passed) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(if(result.passed) "ПРОЙДЕНО • ${result.decisionCode}" else "ОШИБКА • ${result.decisionCode}",
                style=MaterialTheme.typography.labelSmall,color=if(result.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,fontWeight=FontWeight.Bold)
            Text(result.title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
            Text(result.attackDescription,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text("Ожидалось: ${if(result.expectedGrant) "выдать доступ" else "отказать"}")
            Text("Фактически: ${if(result.actualGrant) "доступ выдан" else "отказ"}")
            Text(result.explanation,style=MaterialTheme.typography.bodySmall)
        }
    }
}
