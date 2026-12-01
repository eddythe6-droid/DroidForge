package ru.droidforge.data

import android.content.Context
import android.net.Uri
import com.droidforge.apk.inspector.ApkInspectionProgress
import com.droidforge.apk.inspector.ApkInspector
import com.droidforge.apk.inspector.model.ApkInspectionReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** App-facing adapter; the APK Inspector is the single source of analysis results. */
class ApkAnalyzer(private val context: Context) {
    suspend fun analyze(
        uri: Uri,
        onProgress: (ApkInspectionProgress) -> Unit = {}
    ): ApkInspectionReport = withContext(Dispatchers.IO) {
        ApkInspector(context).inspect(uri = uri, onProgress = onProgress)
    }
}
