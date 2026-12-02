package ru.droidforge.ui

import com.droidforge.apk.inspector.model.ApkInspectionReport

/** Latest immutable inspector report shared between navigation destinations. */
object CurrentReport {
    @Volatile
    var value: ApkInspectionReport? = null
}
