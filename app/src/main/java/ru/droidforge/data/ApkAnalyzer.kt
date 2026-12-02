package ru.droidforge.data

import android.content.Context
import android.net.Uri
import com.droidforge.apk.inspector.ApkInspectionProgress
import com.droidforge.apk.inspector.ApkInspectionResult
import com.droidforge.apk.inspector.ApkInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** App-facing adapter. Uses the Inspector's typed, non-throwing API on an IO dispatcher. */
class ApkAnalyzer(private val context: Context) {
    suspend fun analyze(
        uri: Uri,
        onProgress: (ApkInspectionProgress) -> Unit = {}
    ): ApkInspectionResult = withContext(Dispatchers.IO) {
        val analysisContext = currentCoroutineContext()
        ApkInspector(context.applicationContext).inspectSafely(
            uri = uri,
            isCancelled = { !analysisContext.isActive },
            onProgress = onProgress
        )
    }
}
