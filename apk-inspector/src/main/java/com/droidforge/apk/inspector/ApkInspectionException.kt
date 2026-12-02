package com.droidforge.apk.inspector

import java.io.IOException

enum class ApkInspectionError {
    SOURCE_UNAVAILABLE,
    INPUT_TOO_LARGE,
    TOO_MANY_ENTRIES,
    ARCHIVE_TOO_LARGE,
    ENTRY_TOO_LARGE,
    ENTRY_NAME_LIMIT_EXCEEDED,
    SUSPICIOUS_COMPRESSION_RATIO,
    UNSAFE_ENTRY_NAME,
    DUPLICATE_ENTRY,
    INVALID_ZIP,
    MANIFEST_MISSING,
    MANIFEST_TOO_LARGE,
    MANIFEST_PARSE_FAILED,
    ANALYSIS_CANCELLED,
    IO_FAILURE
}

class ApkInspectionException(
    val error: ApkInspectionError,
    message: String,
    cause: Throwable? = null
) : IOException(message, cause)
