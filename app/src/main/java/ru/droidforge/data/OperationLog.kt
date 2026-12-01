package ru.droidforge.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class LogLevel { INFO, WARN, ERROR }
data class LogEvent(val id: Long, val time: Long, val level: LogLevel, val message: String, val detail: String? = null) {
    val timeLabel: String get() = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(time))
}

object OperationLog {
    private val ids = AtomicLong()
    private val _events = MutableStateFlow<List<LogEvent>>(emptyList())
    val events = _events.asStateFlow()

    fun add(level: LogLevel, message: String, detail: String? = null) {
        val event = LogEvent(ids.incrementAndGet(), System.currentTimeMillis(), level, message, detail)
        _events.value = (listOf(event) + _events.value).take(500)
    }
    fun clear() { _events.value = emptyList() }
}
