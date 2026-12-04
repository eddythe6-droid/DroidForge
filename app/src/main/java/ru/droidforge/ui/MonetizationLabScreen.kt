package ru.droidforge.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.droidforge.monetization.*

@Composable
fun MonetizationLabScreen() {
    var revision by remember { mutableIntStateOf(0) }
    val report = remember(revision) { MonetizationScenarioLab.run() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp), verticalArrangement=Arrangement.spacedBy(10.dp), contentPadding=PaddingValues(vertical=18.dp)) {
        item {
            Text("Лаборатория монетизации", style=MaterialTheme.typography.headlineMedium, fontWeight=FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Негативные тесты правил выдачи покупок и рекламных наград. Только синтетические данные; реальные платёжные системы не затрагиваются.",
                style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))
            Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Результат тестового набора", style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.SemiBold)
                    Text("${report.passed} из ${report.total} проверок пройдено", style=MaterialTheme.typography.headlineSmall)
                    Text(if(report.failed==0) "Эталонная политика отклонила все отрицательные сценарии." else "Обнаружены расхождения.",
                        color=if(report.failed==0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                }
            }
            OutlinedButton(onClick={revision++}, modifier=Modifier.fillMaxWidth()) { Text("Повторить все сценарии") }
            Text("Проверка покупок", style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold)
        }
        items(report.purchaseResults,key={it.id}) { ScenarioCard(it) }
        item { Text("Проверка рекламных наград", style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold) }
        items(report.rewardResults,key={it.id}) { ScenarioCard(it) }
        item {
            Spacer(Modifier.height(10.dp))
            Text("Это локальная эталонная модель, а не проверка удалённого backend. Следующий этап — адаптер к тестовому endpoint собственного приложения с контролем ответов и без обращения к production.",
                style=MaterialTheme.typography.bodySmall, color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ScenarioCard(result: MonetizationScenarioResult) {
    Card(colors=CardDefaults.cardColors(containerColor=if(result.passed) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(if(result.passed) "ПРОЙДЕНО • ${result.decisionCode}" else "ОШИБКА • ${result.decisionCode}",
                style=MaterialTheme.typography.labelSmall,
                color=if(result.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                fontWeight=FontWeight.Bold)
            Text(result.title, style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.SemiBold)
            Text(result.attackDescription, style=MaterialTheme.typography.bodySmall, color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text("Ожидалось: ${if(result.expectedGrant) "выдать доступ" else "отказать"}")
            Text("Фактически: ${if(result.actualGrant) "доступ выдан" else "отказ"}")
            Text(result.explanation, style=MaterialTheme.typography.bodySmall)
        }
    }
}
