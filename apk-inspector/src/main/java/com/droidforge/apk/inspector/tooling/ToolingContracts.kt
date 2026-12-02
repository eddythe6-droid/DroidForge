package com.droidforge.apk.inspector.tooling

import java.io.File

/**
 * Extension points for optional engines. No engine is reported as available until an
 * Android-compatible runtime adapter is implemented and verified.
 */
data class ToolingOptions(
    val maxOutputBytes: Long = 1_000L * 1024L * 1024L,
    val keepTemporaryFiles: Boolean = false
)

data class ToolingResult(
    val engineId: String,
    val outputFiles: List<File>,
    val diagnostics: List<String>,
    val durationMillis: Long
)

interface JavaDecompiler {
    val engineId: String
    fun decompile(
        dexFiles: List<File>,
        outputDirectory: File,
        options: ToolingOptions = ToolingOptions()
    ): ToolingResult
}

interface ApktoolAdapter {
    val engineId: String
    fun decode(
        apkFile: File,
        outputDirectory: File,
        options: ToolingOptions = ToolingOptions()
    ): ToolingResult

    fun build(
        decodedDirectory: File,
        outputApk: File,
        options: ToolingOptions = ToolingOptions()
    ): ToolingResult
}

interface SmaliAdapter {
    val engineId: String
    fun disassemble(
        dexFile: File,
        outputDirectory: File,
        options: ToolingOptions = ToolingOptions()
    ): ToolingResult

    fun assemble(
        smaliDirectory: File,
        outputDex: File,
        options: ToolingOptions = ToolingOptions()
    ): ToolingResult
}
