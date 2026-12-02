package ru.droidforge.dex

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.Adler32

data class DexSummary(
    val version: String,
    val fileSize: Long,
    val checksum: Long,
    val signatureSha1: String,
    val stringCount: Long,
    val typeCount: Long,
    val protoCount: Long,
    val fieldCount: Long,
    val methodCount: Long,
    val classCount: Long,
    val dataSize: Long,
    val dataOffset: Long,
    val linkSize: Long,
    val linkOffset: Long,
    val mapOffset: Long,
    val endianTag: Long,
    val checksumValid: Boolean,
    val signatureValid: Boolean,
    val strings: List<String>,
    val classes: List<String>,
    val methods: List<String>,
    val fields: List<String>,
    val warnings: List<String>
)

class DexFormatException(message: String) : IllegalArgumentException(message)

/** Read-only, bounded DEX header and identifier-table parser. Never executes bytecode. */
object DexInspector {
    private const val HEADER = 0x70
    private const val MAX_ITEMS = 200_000L
    private const val MAX_STRINGS = 50_000
    private const val MAX_NAMES = 20_000
    private const val MAX_STRING_BYTES = 16 * 1024

    fun inspect(bytes: ByteArray): DexSummary {
        if (bytes.size < HEADER) throw DexFormatException("DEX слишком мал")
        if (bytes[0] != 'd'.code.toByte() || bytes[1] != 'e'.code.toByte() ||
            bytes[2] != 'x'.code.toByte() || bytes[3] != 10.toByte() || bytes[7] != 0.toByte()
        ) throw DexFormatException("Неверная сигнатура DEX")

        val version = bytes.copyOfRange(4, 7).toString(Charsets.US_ASCII)
        if (version.any { !it.isDigit() }) throw DexFormatException("Неизвестная версия DEX")
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val fileSize = u32(b, 32)
        val headerSize = u32(b, 36)
        val endian = u32(b, 40)
        if (headerSize != HEADER.toLong()) throw DexFormatException("Неподдерживаемый размер заголовка")
        if (fileSize < HEADER || fileSize > bytes.size) throw DexFormatException("Некорректный file_size")
        if (endian != 0x12345678L) throw DexFormatException("Обратный порядок байтов не поддерживается")

        val linkSize = u32(b, 44)
        val linkOffset = u32(b, 48)
        val mapOffset = u32(b, 52)
        val stringCount = u32(b, 56); val stringOffset = u32(b, 60)
        val typeCount = u32(b, 64); val typeOffset = u32(b, 68)
        val protoCount = u32(b, 72); val protoOffset = u32(b, 76)
        val fieldCount = u32(b, 80); val fieldOffset = u32(b, 84)
        val methodCount = u32(b, 88); val methodOffset = u32(b, 92)
        val classCount = u32(b, 96); val classOffset = u32(b, 100)
        val dataSize = u32(b, 104); val dataOffset = u32(b, 108)

        table(stringCount, stringOffset, 4, fileSize, "строк")
        table(typeCount, typeOffset, 4, fileSize, "типов")
        table(protoCount, protoOffset, 12, fileSize, "прототипов")
        table(fieldCount, fieldOffset, 8, fileSize, "полей")
        table(methodCount, methodOffset, 8, fileSize, "методов")
        table(classCount, classOffset, 32, fileSize, "классов")
        if (linkSize > 0 && (linkOffset < HEADER || linkOffset + linkSize > fileSize))
            throw DexFormatException("Некорректная link-секция")
        if (mapOffset != 0L && (mapOffset < HEADER || mapOffset + 4 > fileSize))
            throw DexFormatException("Некорректное смещение map_list")
        if (dataSize > 0 && (dataOffset < HEADER || dataOffset + dataSize > fileSize))
            throw DexFormatException("Некорректная data-секция")
        if ((dataSize == 0L) != (dataOffset == 0L))
            throw DexFormatException("Несогласованные размер и смещение data-секции")

        val warnings = mutableListOf<String>()
        if (fileSize != bytes.size.toLong()) warnings += "Размер буфера отличается от file_size"
        if (stringCount > MAX_STRINGS) warnings += "Список строк ограничен $MAX_STRINGS записями"
        if (typeCount > MAX_ITEMS) warnings += "Список типов не раскрывается: превышен лимит"
        if (methodCount > MAX_ITEMS) warnings += "Список методов не раскрывается: превышен лимит"
        if (classCount > MAX_ITEMS) warnings += "Список классов не раскрывается: превышен лимит"

        val strings = MutableList(minOf(stringCount, MAX_STRINGS.toLong()).toInt()) { "" }
        for (i in strings.indices) {
            val offset = u32(b, stringOffset + i * 4L)
            if (offset < HEADER || offset >= fileSize) {
                strings[i] = "<повреждённая строка #$i>"
                warnings += "Смещение строки #$i за пределами DEX"
                continue
            }
            strings[i] = readMutf8(bytes, offset.toInt(), fileSize.toInt())
                ?: "<повреждённая строка #$i>".also { warnings += "Повреждена строка #$i" }
        }
        fun stringAt(index: Long): String =
            strings.getOrNull(index.toInt()) ?: "<строка #$index>"
        fun typeDescriptor(index: Long): String {
            if (index >= typeCount) return "<тип #$index>"
            val descriptorIndex = u32(b, typeOffset + index * 4L)
            if (descriptorIndex >= stringCount) return "<дескриптор #$descriptorIndex>"
            return stringAt(descriptorIndex)
        }

        fun protoSignature(index: Long): String {
            if (index >= protoCount) return "(?)"
            val offset = protoOffset + index * 12L
            val returnType = displayType(typeDescriptor(u32(b, offset + 4)))
            val parametersOffset = u32(b, offset + 8)
            if (parametersOffset == 0L) return "()$returnType"
            if (parametersOffset < HEADER || parametersOffset + 4 > fileSize) {
                warnings += "Некорректный parameters_off прототипа #$index"
                return "(?)$returnType"
            }
            val count = u32(b, parametersOffset)
            if (count > 4096L || parametersOffset + 4 + count * 2 > fileSize) {
                warnings += "Некорректный список параметров прототипа #$index"
                return "(?)$returnType"
            }
            val args = (0 until count.toInt()).joinToString(", ") { n ->
                displayType(typeDescriptor(u16(b, parametersOffset + 4 + n * 2L).toLong()))
            }
            return "($args)$returnType"
        }

        val fields = ArrayList<String>()
        if (fieldCount <= MAX_ITEMS) {
            for (i in 0 until minOf(fieldCount, MAX_NAMES.toLong()).toInt()) {
                val offset = fieldOffset + i * 8L
                val owner = u16(b, offset).toLong()
                val type = u16(b, offset + 2).toLong()
                val nameIndex = u32(b, offset + 4)
                if (owner >= typeCount || type >= typeCount || nameIndex >= stringCount)
                    warnings += "Некорректная запись поля #$i"
                fields += "${displayType(typeDescriptor(owner))}#${stringAt(nameIndex)}: ${displayType(typeDescriptor(type))}"
            }
            if (fieldCount > MAX_NAMES) warnings += "Список полей показан частично ($MAX_NAMES)"
        }

        val classes = ArrayList<String>()
        if (classCount <= MAX_ITEMS) {
            for (i in 0 until minOf(classCount, MAX_NAMES.toLong()).toInt()) {
                val classIndex = u32(b, classOffset + i * 32L)
                if (classIndex < typeCount) classes += displayType(typeDescriptor(classIndex))
                else warnings += "Некорректный class_idx в записи #$i"
            }
            if (classCount > MAX_NAMES) warnings += "Список классов показан частично ($MAX_NAMES)"
        }

        val methods = ArrayList<String>()
        if (methodCount <= MAX_ITEMS) {
            for (i in 0 until minOf(methodCount, MAX_NAMES.toLong()).toInt()) {
                val offset = methodOffset + i * 8L
                val owner = u16(b, offset).toLong()
                val proto = u16(b, offset + 2).toLong()
                val nameIndex = u32(b, offset + 4)
                if (owner >= typeCount) warnings += "Некорректный class_idx метода #$i"
                if (proto >= protoCount) warnings += "Некорректный proto_idx метода #$i"
                if (nameIndex >= stringCount) warnings += "Некорректный name_idx метода #$i"
                methods += "${displayType(typeDescriptor(owner))}#${stringAt(nameIndex)}${protoSignature(proto)}"
            }
            if (methodCount > MAX_NAMES) warnings += "Список методов показан частично ($MAX_NAMES)"
        }

        val storedChecksum = u32(b, 8)
        val storedSignature = bytes.copyOfRange(12, 32).joinToString("") { "%02x".format(it) }
        val calculatedSignature = MessageDigest.getInstance("SHA-1")
            .digest(bytes.copyOfRange(32, fileSize.toInt()))
            .joinToString("") { "%02x".format(it) }
        val calculatedChecksum = Adler32().apply {
            update(bytes, 12, fileSize.toInt() - 12)
        }.value
        val signatureValid = storedSignature.equals(calculatedSignature, ignoreCase = true)
        val checksumValid = storedChecksum == calculatedChecksum
        if (!signatureValid) warnings += "SHA-1 DEX не совпадает с содержимым"
        if (!checksumValid) warnings += "Adler-32 DEX не совпадает с содержимым"

        return DexSummary(
            version, fileSize, storedChecksum, storedSignature,
            stringCount, typeCount, protoCount, fieldCount, methodCount, classCount,
            dataSize, dataOffset, linkSize, linkOffset, mapOffset, endian,
            checksumValid, signatureValid, strings, classes, methods, fields, warnings.distinct()
        )
    }

    private fun table(count: Long, offset: Long, width: Int, size: Long, label: String) {
        if (count > MAX_ITEMS) throw DexFormatException("Слишком много записей $label")
        if (count == 0L) {
            if (offset != 0L) throw DexFormatException("Пустая таблица $label имеет ненулевое смещение")
            return
        }
        if (offset < HEADER || offset % 4L != 0L || offset + count * width > size)
            throw DexFormatException("Таблица $label выходит за границы DEX или неверно выровнена")
    }

    private fun u32(buffer: ByteBuffer, offset: Long): Long {
        if (offset < 0 || offset + 4 > buffer.limit()) throw DexFormatException("Выход за границы DEX")
        return buffer.getInt(offset.toInt()).toLong() and 0xffffffffL
    }

    private fun u16(buffer: ByteBuffer, offset: Long): Int {
        if (offset < 0 || offset + 2 > buffer.limit()) throw DexFormatException("Выход за границы DEX")
        return buffer.getShort(offset.toInt()).toInt() and 0xffff
    }

    /** DEX strings use modified UTF-8 preceded by a ULEB128 UTF-16 length. */
    private fun readMutf8(bytes: ByteArray, start: Int, limit: Int): String? {
        var cursor = start
        var shift = 0
        var utf16Length = 0
        var terminated = false
        while (cursor < limit && shift <= 28) {
            val value = bytes[cursor++].toInt() and 0xff
            utf16Length = utf16Length or ((value and 0x7f) shl shift)
            if (value and 0x80 == 0) { terminated = true; break }
            shift += 7
        }
        if (!terminated || utf16Length < 0) return null
        val startData = cursor
        val endLimit = minOf(limit, startData + MAX_STRING_BYTES)
        while (cursor < endLimit && bytes[cursor] != 0.toByte()) cursor++
        if (cursor >= endLimit) return null
        return try {
            val raw = bytes.copyOfRange(startData, cursor)
            val decoded = buildString {
                var i = 0
                while (i < raw.size) {
                    val first = raw[i++].toInt() and 0xff
                    when {
                        first and 0x80 == 0 -> append(first.toChar())
                        first and 0xe0 == 0xc0 && i < raw.size -> {
                            val second = raw[i++].toInt() and 0x3f
                            append((((first and 0x1f) shl 6) or second).toChar())
                        }
                        first and 0xf0 == 0xe0 && i + 1 < raw.size -> {
                            val second = raw[i++].toInt() and 0x3f
                            val third = raw[i++].toInt() and 0x3f
                            append((((first and 0x0f) shl 12) or (second shl 6) or third).toChar())
                        }
                        else -> return null
                    }
                }
            }
            if (decoded.length != utf16Length) null else decoded
        } catch (_: Exception) { null }
    }

    private fun displayType(descriptor: String): String =
        if (descriptor.startsWith("L") && descriptor.endsWith(";"))
            descriptor.substring(1, descriptor.length - 1).replace('/', '.')
        else descriptor.replace('/', '.')
}
