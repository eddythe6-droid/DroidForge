package com.droidforge.modification

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipFile

data class ApkWorkspace(
    val id: String,
    val directory: File,
    val originalApk: File,
    val workingCopy: File,
    val originalSha256: String,
    val entryCount: Int,
    val uncompressedBytes: Long
)

data class WorkspaceVerification(
    val originalIntact: Boolean,
    val workingCopyExists: Boolean,
    val workingCopySha256: String?,
    val workingCopyModified: Boolean
)

class ApkWorkspaceException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)

/**
 * Creates an isolated, reversible workspace for an APK owned by the operator.
 *
 * The source APK is opened read-only. Both workspace copies are verified against
 * the source digest. This class deliberately does not patch bytecode, remove
 * monetization checks, or rewrite purchase results.
 */
class ApkWorkspaceManager(
    private val workspaceRoot: File,
    private val maxApkBytes: Long = DEFAULT_MAX_APK_BYTES,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val maxUncompressedBytes: Long = DEFAULT_MAX_UNCOMPRESSED_BYTES
) {
    fun createWorkspace(sourceApk: File, requestedId: String = UUID.randomUUID().toString()): ApkWorkspace {
        val source = sourceApk.canonicalFile
        if (!source.isFile) throw ApkWorkspaceException("Исходный APK не найден или не является файлом")
        if (source.length() !in 1..maxApkBytes) throw ApkWorkspaceException("Размер APK должен быть от 1 байта до $maxApkBytes")
        if (!ID_PATTERN.matches(requestedId)) throw ApkWorkspaceException("Недопустимый идентификатор рабочей копии")

        val inventory = inspectArchive(source)
        val sourceDigest = sha256(source)
        val root = workspaceRoot.canonicalFile
        if (!root.exists() && !root.mkdirs()) throw ApkWorkspaceException("Не удалось создать каталог рабочих копий")
        if (!root.isDirectory) throw ApkWorkspaceException("Путь рабочих копий не является каталогом")

        val directory = File(root, requestedId).canonicalFile
        if (directory.parentFile != root) throw ApkWorkspaceException("Рабочий каталог вышел за пределы хранилища")
        if (directory.exists()) throw ApkWorkspaceException("Рабочая копия с таким ID уже существует")
        if (!directory.mkdirs()) throw ApkWorkspaceException("Не удалось создать рабочий каталог")

        try {
            val original = File(directory, "original.apk")
            val working = File(directory, "working-copy.apk")
            copyBounded(source, original)
            copyBounded(source, working)
            if (sha256(original) != sourceDigest || sha256(working) != sourceDigest) {
                throw ApkWorkspaceException("Контрольная сумма копии не совпала с исходным APK")
            }
            if (!original.setReadOnly()) {
                throw ApkWorkspaceException("Не удалось защитить оригинал APK от записи")
            }
            return ApkWorkspace(
                id = requestedId,
                directory = directory,
                originalApk = original,
                workingCopy = working,
                originalSha256 = sourceDigest,
                entryCount = inventory.first,
                uncompressedBytes = inventory.second
            )
        } catch (failure: Exception) {
            directory.deleteRecursively()
            if (failure is ApkWorkspaceException) throw failure
            throw ApkWorkspaceException("Не удалось создать безопасную рабочую копию", failure)
        }
    }

    /** Reopens an existing session after process/app recreation and revalidates its files. */
    fun openWorkspace(id: String): ApkWorkspace {
        if (!ID_PATTERN.matches(id)) throw ApkWorkspaceException("Недопустимый идентификатор рабочей копии")
        val root = workspaceRoot.canonicalFile
        val directory = File(root, id).canonicalFile
        if (directory.parentFile != root || !directory.isDirectory) {
            throw ApkWorkspaceException("Рабочая сессия не найдена")
        }
        val original = File(directory, "original.apk").canonicalFile
        val working = File(directory, "working-copy.apk").canonicalFile
        if (original.parentFile != directory || working.parentFile != directory || !original.isFile || !working.isFile) {
            throw ApkWorkspaceException("Файлы рабочей сессии неполные")
        }
        val inventory = inspectArchive(original)
        val digest = sha256(original)
        if (!original.setReadOnly()) throw ApkWorkspaceException("Не удалось защитить оригинал APK от записи")
        return ApkWorkspace(id, directory, original, working, digest, inventory.first, inventory.second)
    }

    /** Returns valid sessions, newest first; invalid/incomplete folders are ignored. */
    fun listWorkspaces(): List<ApkWorkspace> {
        val root = workspaceRoot.canonicalFile
        if (!root.isDirectory) return emptyList()
        return root.listFiles()
            .orEmpty()
            .filter { it.isDirectory }
            .mapNotNull { folder -> runCatching { openWorkspace(folder.name) }.getOrNull() }
            .sortedByDescending { it.directory.lastModified() }
    }

    fun verify(workspace: ApkWorkspace): WorkspaceVerification {
        val root = workspaceRoot.canonicalFile
        val directory = workspace.directory.canonicalFile
        if (directory.parentFile != root) throw ApkWorkspaceException("Рабочая копия находится вне разрешённого каталога")
        val original = workspace.originalApk.canonicalFile
        val working = workspace.workingCopy.canonicalFile
        if (original.parentFile != directory || working.parentFile != directory) {
            throw ApkWorkspaceException("Файлы рабочей копии находятся вне её каталога")
        }
        val originalIntact = original.isFile && sha256(original) == workspace.originalSha256
        val workingExists = working.isFile
        val workingDigest = if (workingExists) sha256(working) else null
        return WorkspaceVerification(
            originalIntact = originalIntact,
            workingCopyExists = workingExists,
            workingCopySha256 = workingDigest,
            workingCopyModified = workingDigest != null && workingDigest != workspace.originalSha256
        )
    }

    private fun inspectArchive(apk: File): Pair<Int, Long> {
        try {
            ZipFile(apk).use { zip ->
                var count = 0
                var total = 0L
                var hasManifest = false
                val names = HashSet<String>()
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    count++
                    if (count > maxEntries) throw ApkWorkspaceException("В APK слишком много ZIP-записей")
                    if (!names.add(entry.name)) throw ApkWorkspaceException("В APK обнаружены повторяющиеся ZIP-записи")
                    if (entry.name.startsWith("/") || entry.name.split('/').any { it == ".." }) {
                        throw ApkWorkspaceException("В APK обнаружен небезопасный путь записи")
                    }
                    if (entry.name == "AndroidManifest.xml") hasManifest = true
                    if (!entry.isDirectory) {
                        if (entry.size < 0 || entry.size > maxUncompressedBytes - total) {
                            throw ApkWorkspaceException("Распакованный размер APK превышает установленный лимит")
                        }
                        total += entry.size
                    }
                }
                if (!hasManifest) throw ApkWorkspaceException("В ZIP-архиве отсутствует AndroidManifest.xml")
                return count to total
            }
        } catch (failure: ApkWorkspaceException) {
            throw failure
        } catch (failure: Exception) {
            throw ApkWorkspaceException("Файл не является корректным APK/ZIP-архивом", failure)
        }
    }

    private fun copyBounded(source: File, destination: File) {
        FileInputStream(source).use { input ->
            FileOutputStream(destination).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var copied = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    copied += count
                    if (copied > maxApkBytes) throw ApkWorkspaceException("Копирование превысило лимит размера APK")
                    output.write(buffer, 0, count)
                }
                output.fd.sync()
            }
        }
        if (destination.length() != source.length()) throw ApkWorkspaceException("Размер рабочей копии не совпал с оригиналом")
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val DEFAULT_MAX_APK_BYTES = 512L * 1024L * 1024L
        const val DEFAULT_MAX_ENTRIES = 100_000
        const val DEFAULT_MAX_UNCOMPRESSED_BYTES = 2L * 1024L * 1024L * 1024L
        private val ID_PATTERN = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")
    }
}
