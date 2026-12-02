package ru.droidforge.dex
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class DexSummary(val version:String,val fileSize:Long,val checksum:Long,val signatureSha1:String,
 val stringCount:Long,val typeCount:Long,val protoCount:Long,val fieldCount:Long,val methodCount:Long,val classCount:Long,
 val dataSize:Long,val dataOffset:Long,val strings:List<String>,val classes:List<String>,val methods:List<String>,val warnings:List<String>)
class DexFormatException(message:String):IllegalArgumentException(message)

/** Read-only, bounded DEX identifier-table parser; bytecode is never executed. */
object DexInspector {
 private const val HEADER=0x70
 private const val MAX_ITEMS=200_000L
 private const val MAX_STRINGS=50_000
 fun inspect(bytes:ByteArray):DexSummary {
  if(bytes.size<HEADER) throw DexFormatException("DEX слишком мал")
  if(bytes[0]!='d'.code.toByte()||bytes[1]!='e'.code.toByte()||bytes[2]!='x'.code.toByte()||bytes[3]!=10.toByte()||bytes[7]!=0.toByte()) throw DexFormatException("Неверная сигнатура DEX")
  val version=bytes.copyOfRange(4,7).toString(Charsets.US_ASCII)
  if(version.any{!it.isDigit()}) throw DexFormatException("Неизвестная версия DEX")
  val b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
  val size=u32(b,32); val header=u32(b,36); val endian=u32(b,40)
  if(header!=HEADER.toLong()) throw DexFormatException("Неподдерживаемый размер заголовка")
  if(size<HEADER||size>bytes.size) throw DexFormatException("Некорректный file_size")
  if(endian!=0x12345678L) throw DexFormatException("Обратный порядок байтов не поддерживается")
  val sc=u32(b,56); val so=u32(b,60); val tc=u32(b,64); val to=u32(b,68)
  val pc=u32(b,72); val fc=u32(b,80); val mc=u32(b,88); val mo=u32(b,92)
  val cc=u32(b,96); val co=u32(b,100); val ds=u32(b,104); val doff=u32(b,108)
  table(sc,so,4,size,"строк"); table(tc,to,4,size,"типов"); table(mc,mo,8,size,"методов"); table(cc,co,32,size,"классов")
  if(ds>0&&(doff<HEADER||doff+ds>size)) throw DexFormatException("Некорректная data-секция")
  val warnings=mutableListOf<String>()
  if(size!=bytes.size.toLong()) warnings+="Размер буфера отличается от file_size"
  if(sc>MAX_STRINGS) warnings+="Список строк ограничен $MAX_STRINGS записями"
  val strings=ArrayList<String>()
  for(i in 0 until minOf(sc,MAX_STRINGS.toLong()).toInt()) {
   val off=u32(b,so+i*4L)
   if(off>=size){warnings+="Смещение строки за пределами файла";continue}
   readString(bytes,off.toInt(),size.toInt())?.let{strings+=it} ?: run{warnings+="Пропущена повреждённая строка"}
  }
  fun str(i:Long)=strings.getOrNull(i.toInt()) ?: "<строка #$i>"
  fun typeName(i:Long):String { if(i>=tc)return "<тип #$i>"; return str(u32(b,to+i*4L)) }
  val classes=ArrayList<String>()
  for(i in 0 until minOf(cc,20_000L).toInt()) {
   val idx=u32(b,co+i*32L)
   if(idx<tc) classes+=name(typeName(idx)) else warnings+="Некорректный class_idx"
  }
  val methods=ArrayList<String>()
  for(i in 0 until minOf(mc,20_000L).toInt()) {
   val off=mo+i*8L; val owner=u16(b,off).toLong(); val nameIndex=u32(b,off+4)
   methods+="${name(typeName(owner))}#${str(nameIndex)}"
  }
  return DexSummary(version,size,u32(b,8),bytes.copyOfRange(12,32).joinToString(""){"%02x".format(it)},
   sc,tc,pc,fc,mc,cc,ds,doff,strings,classes,methods,warnings.distinct())
 }
 private fun table(count:Long,off:Long,width:Int,size:Long,label:String){
  if(count>MAX_ITEMS)throw DexFormatException("Слишком много записей $label")
  if(count>0&&(off<HEADER||off+count*width>size))throw DexFormatException("Таблица $label выходит за границы DEX")
 }
 private fun u32(b:ByteBuffer,o:Long):Long {if(o<0||o+4>b.limit())throw DexFormatException("Выход за границы DEX");return b.getInt(o.toInt()).toLong() and 0xffffffffL}
 private fun u16(b:ByteBuffer,o:Long):Int {if(o<0||o+2>b.limit())throw DexFormatException("Выход за границы DEX");return b.getShort(o.toInt()).toInt() and 0xffff}
 private fun readString(a:ByteArray,start:Int,limit:Int):String? {
  var p=start;var shift=0
  while(p<limit&&shift<=28){val v=a[p++].toInt() and 255;if(v and 128==0)break;shift+=7}
  if(p>=limit||shift>28)return null
  val begin=p;val endLimit=minOf(limit,begin+16*1024)
  while(p<endLimit&&a[p]!=0.toByte())p++
  if(p>=endLimit)return null
  return a.copyOfRange(begin,p).toString(Charsets.UTF_8)
 }
 private fun name(s:String)=if(s.startsWith("L")&&s.endsWith(";"))s.substring(1,s.length-1).replace('/','.') else s.replace('/','.')
}
