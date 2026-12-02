package ru.droidforge.data

import com.droidforge.apk.inspector.model.ApkInspectionReport

/** UI consumes the canonical report emitted by :apk-inspector without duplicating its data model. */
typealias ApkReport = ApkInspectionReport

val ApkInspectionReport.exportedCount: Int
    get() = components.count { it.exported }

val ApkInspectionReport.riskCount: Int
    get() = requestedPermissions.count {
        it.substringAfterLast('.').uppercase() in setOf(
            "READ_SMS", "SEND_SMS", "RECEIVE_SMS", "READ_CONTACTS",
            "READ_CALL_LOG", "RECORD_AUDIO", "CAMERA", "ACCESS_FINE_LOCATION",
            "ACCESS_BACKGROUND_LOCATION", "REQUEST_INSTALL_PACKAGES"
        )
    }
