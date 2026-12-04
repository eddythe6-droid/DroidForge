package com.droidforge.modification

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ApkWorkspaceManagerTest {
    @Test fun createsVerifiedOriginalAndWorkingCopyWithoutChangingSource() {
        val root = Files.createTempDirectory("droidforge-workspace-test").toFile()
        try {
            val source = createApk(root, "sample.apk")
            val sourceBytes = source.readBytes()
            val manager = ApkWorkspaceManager(File(root, "workspaces"))
            val workspace = manager.createWorkspace(source, "test-001")

            assertArrayEquals(sourceBytes, source.readBytes())
            assertArrayEquals(sourceBytes, workspace.originalApk.readBytes())
            assertArrayEquals(sourceBytes, workspace.workingCopy.readBytes())
            assertEquals(2, workspace.entryCount)
            val verification = manager.verify(workspace)
            assertTrue(verification.originalIntact)
            assertTrue(verification.workingCopyExists)
            assertFalse(verification.workingCopyModified)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun detectsChangesOnlyInWorkingCopy() {
        val root = Files.createTempDirectory("droidforge-workspace-test").toFile()
        try {
            val source = createApk(root, "sample.apk")
            val manager = ApkWorkspaceManager(File(root, "workspaces"))
            val workspace = manager.createWorkspace(source, "test-002")
            workspace.workingCopy.appendBytes(byteArrayOf(1, 2, 3))

            val verification = manager.verify(workspace)
            assertTrue(verification.originalIntact)
            assertTrue(verification.workingCopyModified)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun rejectsArchiveWithoutAndroidManifest() {
        val root = Files.createTempDirectory("droidforge-workspace-test").toFile()
        try {
            val source = File(root, "not-apk.zip")
            ZipOutputStream(source.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("classes.dex"))
                zip.write(byteArrayOf(1, 2, 3))
                zip.closeEntry()
            }
            val manager = ApkWorkspaceManager(File(root, "workspaces"))
            try {
                manager.createWorkspace(source, "invalid")
                fail("Expected APK validation failure")
            } catch (expected: ApkWorkspaceException) {
                assertTrue(expected.message!!.contains("AndroidManifest.xml"))
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun rejectsDuplicateWorkspaceIds() {
        val root = Files.createTempDirectory("droidforge-workspace-test").toFile()
        try {
            val source = createApk(root, "sample.apk")
            val manager = ApkWorkspaceManager(File(root, "workspaces"))
            manager.createWorkspace(source, "duplicate")
            try {
                manager.createWorkspace(source, "duplicate")
                fail("Expected duplicate ID failure")
            } catch (expected: ApkWorkspaceException) {
                assertTrue(expected.message!!.contains("уже существует"))
            }
        } finally {
            root.deleteRecursively()
        }
    }


    @Test fun workspaceCanBeReopenedAfterManagerRecreation() {
        val root = Files.createTempDirectory("droidforge-workspace-test").toFile()
        try {
            val source = createApk(root, "sample.apk")
            val workspaceRoot = File(root, "workspaces")
            val created = ApkWorkspaceManager(workspaceRoot).createWorkspace(source, "reopen-001")
            val reopened = ApkWorkspaceManager(workspaceRoot).openWorkspace(created.id)

            assertEquals(created.originalSha256, reopened.originalSha256)
            assertTrue(reopened.originalApk.canWrite().not())
            assertTrue(ApkWorkspaceManager(workspaceRoot).verify(reopened).originalIntact)
            assertEquals("reopen-001", ApkWorkspaceManager(workspaceRoot).listWorkspaces().first().id)
        } finally {
            root.deleteRecursively()
        }
    }

    private fun createApk(root: File, name: String): File {
        val file = File(root, name)
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zip.write(byteArrayOf(1, 2, 3))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("classes.dex"))
            zip.write(byteArrayOf(4, 5, 6, 7))
            zip.closeEntry()
        }
        return file
    }
}
