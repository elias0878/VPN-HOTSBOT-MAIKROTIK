package com.agon.app.root

import com.agon.app.model.ShellLogEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

class RootShellManager {

    private val _logsFlow = MutableStateFlow<List<ShellLogEntry>>(emptyList())
    val logsFlow: StateFlow<List<ShellLogEntry>> = _logsFlow.asStateFlow()

    private val _isRootAvailable = MutableStateFlow(false)
    val isRootAvailable: StateFlow<Boolean> = _isRootAvailable.asStateFlow()

    init { checkRoot() }

    fun checkRoot(): Boolean {
        return try {
            val process = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
            val out = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val exit = process.waitFor()
            val available = exit == 0 && out.contains("uid=0")
            _isRootAvailable.value = available
            addLog(ShellLogEntry(command = "su -c id", exitCode = exit, stdout = out, stderr = "", isRoot = available))
            available
        } catch (e: Exception) {
            _isRootAvailable.value = false
            addLog(ShellLogEntry(command = "su -c id", exitCode = -1, stdout = "", stderr = e.message ?: "No su", isRoot = false))
            false
        }
    }

    suspend fun execute(command: String, requireRoot: Boolean = true): ShellLogEntry = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        val useRoot = requireRoot && _isRootAvailable.value
        try {
            // Single merged stream avoids stdout/stderr pipe deadlocks; one process per call.
            val process = ProcessBuilder(
                if (useRoot) "su" else "sh", "-c", command
            ).redirectErrorStream(true).start()

            val builder = StringBuilder()
            BufferedReader(InputStreamReader(process.inputStream)).useLines { lines ->
                lines.forEach { builder.append(it).append('\n') }
            }
            val exitCode = process.waitFor()
            val entry = ShellLogEntry(
                timestamp = startTime,
                command = command,
                exitCode = exitCode,
                stdout = builder.toString().trim(),
                stderr = "",
                isRoot = useRoot
            )
            addLog(entry)
            entry
        } catch (e: Exception) {
            val entry = ShellLogEntry(
                timestamp = startTime,
                command = command,
                exitCode = -1,
                stdout = "",
                stderr = e.message ?: "Execution error",
                isRoot = useRoot
            )
            addLog(entry)
            entry
        }
    }

    /**
     * Battery/CPU optimisation: the original implementation forked one `su` process for EVERY
     * iptables/tc command (30+ forks per rule rebuild). Batch commands now run inside ONE shell.
     */
    suspend fun executeBatch(commands: List<String>, requireRoot: Boolean = true): List<ShellLogEntry> {
        if (commands.isEmpty()) return emptyList()
        // Commands with embedded newlines (e.g. echo "$hostsEntries") are run individually.
        if (commands.size <= 2 || commands.any { it.contains('\n') }) {
            return commands.map { execute(it, requireRoot) }
        }
        val script = commands.joinToString("\n")
        return listOf(execute(script, requireRoot))
    }

    private fun addLog(entry: ShellLogEntry) {
        val current = _logsFlow.value.toMutableList()
        current.add(0, entry)
        if (current.size > 120) current.removeAt(current.size - 1)
        _logsFlow.value = current
    }

    fun clearLogs() { _logsFlow.value = emptyList() }
}
