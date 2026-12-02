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
import java.io.File
import java.util.zip.ZipFile

@Composable
fun DexWorkbenchScreen() {
 val context=LocalContext.current; val scope=rememberCoroutineScope()
 var dexFiles by remember{mutableStateOf<List<Pair<String,DexSummary>>>(emptyList())}
 var selected by remember{mutableIntStateOf(0)};var query by remember{mutableStateOf("")}
 var mode by remember{mutableStateOf("Строки")};var busy by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf<String?>(null)};var apkName by remember{mutableStateOf("APK не выбран")}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null){busy=true;error=null;dexFiles=emptyList();query=""
   apkName=uri.lastPathSegment?.substringAfterLast('/')?:"APK"
   scope.launch{try{dexFiles=withContext(Dispatchers.IO){
    val tmp=File.createTempFile("df-dex-",".apk",context.cacheDir)
    try{
     context.contentResolver.openInputStream(uri)?.use{input->tmp.outputStream().use{out->
      val buf=ByteArray(65536);var total=0L
      while(true){val n=input.read(buf);if(n<0)break;total+=n;require(total<=512L*1024*1024){"APK превышает лимит 512 МБ"};out.write(buf,0,n)}
     }}?:error("Не удалось открыть APK")
     ZipFile(tmp).use{zip->
      val found=mutableListOf<Pair<String,DexSummary>>();val en=zip.entries();var count=0
      while(en.hasMoreElements()&&count<32){val e=en.nextElement();if(!e.isDirectory&&Regex("classes(\\d*)\\.dex").matches(e.name)){
       require(e.size in 1..(128L*1024*1024)){"DEX ${e.name} пуст или превышает 128 МБ"}
       val bytes=zip.getInputStream(e).use{it.readBytes()};found+=e.name to DexInspector.inspect(bytes);count++
      }}
      found
     }
    }finally{tmp.delete()}
   };if(dexFiles.isEmpty())error="В APK не найдены classes.dex и дополнительные DEX-файлы"
   }catch(t:Exception){error=t.message?:"Ошибка чтения DEX"}finally{busy=false}}
  }
 }
 val current=dexFiles.getOrNull(selected)?.second
 val rows=when(mode){"Классы"->current?.classes.orEmpty();"Методы"->current?.methods.orEmpty();else->current?.strings.orEmpty()}
 val filtered=remember(rows,query){rows.filter{query.isBlank()||it.contains(query.trim(),true)}.take(5000)}
 Column(Modifier.fillMaxSize().padding(16.dp)){
  Text("DEX и код",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
  Text("Структурный просмотр DEX: строки, классы, ссылки на методы и заголовки. Исходный APK не меняется.",color=MaterialTheme.colorScheme.onSurfaceVariant)
  Spacer(Modifier.height(8.dp))
  Button(onClick={picker.launch(arrayOf("application/vnd.android.package-archive","application/octet-stream"))},modifier=Modifier.fillMaxWidth()){Text("Выбрать APK для анализа DEX")}
  Text(apkName,style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
  if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
  error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
  if(current!=null){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){dexFiles.forEachIndexed{i,p->FilterChip(selected==i,{selected=i},{Text(p.first)})}}
   Text("DEX ${current.version} • ${current.fileSize} Б • checksum ${current.checksum} • SHA-1 ${current.signatureSha1.take(12)}…",style=MaterialTheme.typography.bodySmall)
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
    Stat("Строки",current.stringCount.toString(),Modifier.weight(1f));Stat("Типы",current.typeCount.toString(),Modifier.weight(1f));Stat("Методы",current.methodCount.toString(),Modifier.weight(1f))
   }
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
    Stat("Классы",current.classCount.toString(),Modifier.weight(1f));Stat("Поля",current.fieldCount.toString(),Modifier.weight(1f));Stat("Прототипы",current.protoCount.toString(),Modifier.weight(1f))
   }
   current.warnings.forEach{Text("⚠ $it",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("Строки","Классы","Методы").forEach{FilterChip(mode==it,{mode=it;query=""},{Text(it)})}}
   OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text("Поиск: ${mode.lowercase()}")},singleLine=true)
   Text("Показано ${filtered.size} из ${rows.size}",style=MaterialTheme.typography.labelSmall)
   LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){items(filtered){row->Card(Modifier.fillMaxWidth().clickable{query=row}){Text(row,Modifier.padding(10.dp),style=MaterialTheme.typography.bodySmall)}}}
  }else Text("Выбери APK — здесь появятся строки, классы и методы.",Modifier.padding(top=12.dp))
 }
}
@Composable private fun Stat(title:String,value:String,modifier:Modifier=Modifier){Card(modifier){Column(Modifier.padding(8.dp)){Text(title,style=MaterialTheme.typography.labelSmall);Text(value,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)}}}
