package ru.droidforge.dex

import java.nio.ByteBuffer
import java.nio.ByteOrder

data class DisassembledMethod(
    val signature: String,
    val registers: Int,
    val incoming: Int,
    val outgoing: Int,
    val instructions: List<String>
)

/** Read-only bounded DEX code_item reader. Operands are shown as raw code units. */
object DexBytecodeDisassembler {
    private const val METHOD_LIMIT = 3000
    private const val INSTRUCTION_LIMIT = 20000
    private val opcodeNames = mapOf(
        0x00 to "nop", 0x01 to "move", 0x02 to "move/from16", 0x03 to "move/16",
        0x04 to "move-wide", 0x07 to "move-object", 0x0a to "move-result",
        0x0b to "move-result-wide", 0x0c to "move-result-object", 0x0d to "move-exception",
        0x0e to "return-void", 0x0f to "return", 0x10 to "return-wide",
        0x11 to "return-object", 0x12 to "const/4", 0x13 to "const/16",
        0x14 to "const", 0x1a to "const-string", 0x1b to "const-string/jumbo",
        0x1c to "const-class", 0x1d to "monitor-enter", 0x1e to "monitor-exit",
        0x1f to "check-cast", 0x20 to "instance-of", 0x21 to "array-length",
        0x22 to "new-instance", 0x23 to "new-array", 0x27 to "throw",
        0x28 to "goto", 0x29 to "goto/16", 0x2a to "goto/32",
        0x2b to "packed-switch", 0x2c to "sparse-switch",
        0x32 to "if-eq", 0x33 to "if-ne", 0x34 to "if-lt", 0x35 to "if-ge",
        0x36 to "if-gt", 0x37 to "if-le", 0x38 to "if-eqz", 0x39 to "if-nez",
        0x6e to "invoke-virtual", 0x6f to "invoke-super", 0x70 to "invoke-direct",
        0x71 to "invoke-static", 0x72 to "invoke-interface",
        0x74 to "invoke-virtual/range", 0x75 to "invoke-super/range",
        0x76 to "invoke-direct/range", 0x77 to "invoke-static/range",
        0x78 to "invoke-interface/range", 0x7b to "neg-int", 0x7c to "not-int",
        0x90 to "add-int", 0x91 to "sub-int", 0x92 to "mul-int", 0x93 to "div-int",
        0x94 to "rem-int", 0x95 to "and-int", 0x96 to "or-int", 0x97 to "xor-int",
        0x9b to "add-long", 0xa6 to "add-float", 0xab to "add-double",
        0xfa to "invoke-polymorphic", 0xfb to "invoke-polymorphic/range",
        0xfc to "invoke-custom", 0xfd to "invoke-custom/range",
        0xfe to "const-method-handle", 0xff to "const-method-type"
    )

    fun disassemble(bytes: ByteArray, limit: Int = METHOD_LIMIT): List<DisassembledMethod> {
        if (bytes.size < 112 || bytes[0] != 100.toByte() || bytes[1] != 101.toByte() ||
            bytes[2] != 120.toByte() || bytes[3] != 10.toByte()) return emptyList()
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val size = u32(b, 32)
        if (size < 112 || size > bytes.size) return emptyList()
        val stringCount=u32(b,56); val stringOff=u32(b,60)
        val typeCount=u32(b,64); val typeOff=u32(b,68)
        val methodCount=u32(b,88); val methodOff=u32(b,92)
        val classCount=u32(b,96); val classOff=u32(b,100)
        if (!validTable(stringCount,stringOff,4,size) || !validTable(typeCount,typeOff,4,size) ||
            !validTable(methodCount,methodOff,8,size) || !validTable(classCount,classOff,32,size)) return emptyList()

        fun stringAt(index:Long):String {
            if(index>=stringCount) return "?"
            val off=u32(b,stringOff+index*4)
            if(off<112 || off>=size) return "?"
            var p=off.toInt(); var shift=0
            while(p<size && shift<=28) { val x=bytes[p++].toInt() and 255; if(x and 128==0) break; shift+=7 }
            val start=p
            while(p<size && bytes[p]!=0.toByte() && p-start<8192) p++
            return if(p<size) String(bytes,start,p-start,Charsets.UTF_8) else "?"
        }
        fun typeAt(index:Long):String {
            if(index>=typeCount) return "?"
            return stringAt(u32(b,typeOff+index*4)).removePrefix("L").removeSuffix(";").replace('/','.')
        }

        val result=mutableListOf<DisassembledMethod>()
        for(ci in 0 until minOf(classCount,100000L).toInt()) {
            val base=classOff+ci*32L
            val owner=typeAt(u32(b,base))
            val data=u32(b,base+24)
            if(data==0L || data+4>size) continue
            var p=data.toInt()
            val counts=IntArray(4)
            var ok=true
            for(i in 0..3) { val v=readUleb(bytes,p,size.toInt()); if(v==null){ok=false;break}; counts[i]=v.first;p=v.second }
            if(!ok || counts[2].toLong()+counts[3]>METHOD_LIMIT*4L) continue
            var methodIndex=0L
            repeat(counts[2]+counts[3]) {
                val diff=readUleb(bytes,p,size.toInt()) ?: return@repeat; p=diff.second
                val access=readUleb(bytes,p,size.toInt()) ?: return@repeat; p=access.second
                val code=readUleb(bytes,p,size.toInt()) ?: return@repeat; p=code.second
                methodIndex+=diff.first
                if(code.first==0 || methodIndex>=methodCount || result.size>=minOf(limit,METHOD_LIMIT)) return@repeat
                val mo=methodOff+methodIndex*8L
                val name=stringAt(u32(b,mo+4))
                val co=code.first.toLong()
                if(co<112 || co+16>size) return@repeat
                val regs=u16(b,co); val ins=u16(b,co+2); val outs=u16(b,co+4)
                val instructionCount=u32(b,co+12)
                if(instructionCount>INSTRUCTION_LIMIT || co+16+instructionCount*2>size) return@repeat
                val listing=mutableListOf<String>()
                var pc=0
                while(pc<instructionCount.toInt()) {
                    val unit=u16(b,co+16+pc*2L)
                    val opcode=unit and 255
                    val width=instructionWidth(opcode)
                    if(width<=0 || pc+width>instructionCount) {
                        listing.add("    #" + pc.toString(16) + " .word 0x" + unit.toString(16))
                        pc++; continue
                    }
                    val operands=(1 until width).joinToString(" ") { n ->
                        "0x" + u16(b,co+16+(pc+n)*2L).toString(16).padStart(4,'0')
                    }
                    val mnemonic=opcodeNames[opcode] ?: when(opcode) {
                        in 0x2d..0x31 -> "cmp"
                        in 0x44..0x51 -> "array-op"
                        in 0x52..0x5f -> "iget/iput"
                        in 0x60..0x6d -> "sget/sput"
                        in 0x7b..0x8f -> "unary/conversion"
                        in 0x90..0xaf -> "arithmetic"
                        in 0xb0..0xcf -> "arithmetic/2addr"
                        in 0xd0..0xe2 -> "literal-op"
                        else -> "opcode-" + opcode.toString(16)
                    }
                    listing.add("    #" + pc.toString(16).padStart(4,'0') + " " + mnemonic + " " + operands)
                    pc+=width
                }
                result.add(DisassembledMethod(owner+"#"+name+" [access=0x"+access.first.toString(16)+"]",regs,ins,outs,listing))
            }
        }
        return result
    }

    private fun instructionWidth(op:Int):Int = when(op) {
        0x00 -> 1
        in 0x01..0x09 -> if(op==0x02 || op==0x05 || op==0x08) 2 else 1
        in 0x0a..0x12 -> 1
        0x13,0x15,0x16,0x19 -> 2
        0x14,0x17,0x18 -> 3
        0x1a,0x1c,0x1d,0x1e,0x1f,0x20,0x21,0x22,0x23 -> 2
        0x1b,0x24,0x25,0x26,0x2a,0x2b,0x2c -> 3
        0x27,0x28 -> 1
        0x29 -> 2
        in 0x2d..0x3d -> 2
        in 0x3e..0x43 -> 1
        in 0x44..0x6d -> 2
        in 0x6e..0x72 -> 3
        0x73 -> 1
        in 0x74..0x78 -> 3
        in 0x79..0x7a -> 1
        in 0x7b..0xcf -> 1
        in 0xd0..0xd7 -> 2
        in 0xd8..0xe2 -> 2
        in 0xe3..0xf9 -> 2
        0xfa,0xfb -> 4
        0xfc,0xfd -> 3
        0xfe,0xff -> 2
        else -> 1
    }
    private fun validTable(c:Long,o:Long,w:Int,size:Long)=c<=200000 && ((c==0L && o==0L)||(c>0 && o>=112 && o%4L==0L && o+c*w<=size))
    private fun u16(b:ByteBuffer,o:Long)=b.getShort(o.toInt()).toInt() and 65535
    private fun u32(b:ByteBuffer,o:Long)=b.getInt(o.toInt()).toLong() and 0xffffffffL
    private fun readUleb(a:ByteArray,start:Int,limit:Int):Pair<Int,Int>? {
        var p=start; var value=0; var shift=0
        while(p<limit && shift<=28) { val x=a[p++].toInt() and 255; value=value or ((x and 127) shl shift); if(x and 128==0) return value to p; shift+=7 }
        return null
    }
}
