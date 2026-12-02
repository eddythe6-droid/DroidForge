package ru.droidforge.data

import com.droidforge.core.LogEvent
import com.droidforge.core.LogLevel
import com.droidforge.core.OperationId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object OperationLog {
    private val _events = MutableStateFlow<List<LogEvent>>(emptyList())
    val events = _events.asStateFlow()

    fun newOperationId(): OperationId = OperationId(UUID.randomUUID().toString())

    fun add(level: LogLevel, message: String, detail: String? = null, operationId: OperationId? = null, tag: String = "APK") {
        val event = LogEvent(
            id = UUID.randomUUID().toString(),
            timestampEpochMillis = System.currentTimeMillis(),
            level = level,
            tag = tag,
            message = message,
            operationId = operationId,
            details = detail?.takeIf { it.isNotBlank() }?.let { mapOf("detail" to it) } ?: emptyMap()
        )
        _events.value = (listOf(event) + _events.value).take(500)
    }

    fun clear() { _events.value = emptyList() }
}

val LogEvent.timeLabel: String
    get() = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestampEpochMillis))
