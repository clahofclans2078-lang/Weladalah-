package com.example.logging

import android.content.Context
import com.example.data.model.LogEntry
import com.example.data.model.LogLevel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FileLogger(context: Context) {

  private val logDir = File(context.filesDir, "logs").apply { mkdirs() }
  private val logFile = File(logDir, "bot_session.log")
  private val counter = AtomicLong(1L)
  private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
  private val lock = Any()

  private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
  val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

  init {
    loadExistingLogs()
  }

  fun info(message: String) = append(LogLevel.INFO, message)

  fun warn(message: String) = append(LogLevel.WARN, message)

  fun error(message: String) = append(LogLevel.ERROR, message)

  fun append(level: LogLevel, message: String) {
    val timestamp = synchronized(timeFormat) { timeFormat.format(Date()) }
    val entry =
      LogEntry(
        id = counter.getAndIncrement(),
        timestamp = timestamp,
        level = level,
        message = message,
      )
    val formattedLine = "[$timestamp] [${level.name}] $message\n"

    synchronized(lock) {
      trimIfOversized()
      runCatching { logFile.appendText(formattedLine) }
      val updated = (_logs.value + entry).takeLast(MAX_IN_MEMORY_LOGS)
      _logs.value = updated
    }
  }

  fun clear() {
    synchronized(lock) {
      runCatching { logFile.writeText("") }
      _logs.value = emptyList()
    }
  }

  fun getLogFilePath(): String = logFile.absolutePath

  fun exportAllLogsText(): String =
    synchronized(lock) {
      runCatching { if (logFile.exists()) logFile.readText() else "" }.getOrDefault("")
    }

  private fun loadExistingLogs() {
    synchronized(lock) {
      if (!logFile.exists()) return
      val lines = runCatching { logFile.readLines() }.getOrDefault(emptyList()).takeLast(MAX_IN_MEMORY_LOGS)
      val parsed =
        lines.mapNotNull { line ->
          val match = LOG_LINE_REGEX.matchEntire(line)
          if (match != null) {
            val ts = match.groupValues[1]
            val lvl = runCatching { LogLevel.valueOf(match.groupValues[2]) }.getOrDefault(LogLevel.INFO)
            val msg = match.groupValues[3]
            LogEntry(counter.getAndIncrement(), ts, lvl, msg)
          } else if (line.isNotBlank()) {
            LogEntry(counter.getAndIncrement(), "--:--:--", LogLevel.INFO, line)
          } else {
            null
          }
        }
      _logs.value = parsed
    }
  }

  private fun trimIfOversized() {
    if (logFile.exists() && logFile.length() > MAX_LOG_FILE_BYTES) {
      val tail = runCatching { logFile.readLines().takeLast(200) }.getOrDefault(emptyList())
      runCatching { logFile.writeText(tail.joinToString("\n") + "\n") }
    }
  }

  companion object {
    private const val MAX_LOG_FILE_BYTES = 512 * 1024L
    private const val MAX_IN_MEMORY_LOGS = 300
    private val LOG_LINE_REGEX = Regex("""^\[(.*?)]\s+\[(INFO|WARN|ERROR)]\s+(.*)$""")
  }
}
