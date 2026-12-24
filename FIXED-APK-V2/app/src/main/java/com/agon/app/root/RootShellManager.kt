package com.agon.app.root

import com.agon.app.model.ShellLogEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream

class RootShellManager {

    private val _logsFlow = MutableStateFlow<List<ShellLogEntry>>(emptyList())
    val logsFlow: StateFlow<List<ShellLogEntry>> = _logsFlow.asStateFlow()

    private val _isRootAvailable = MutableStateFlow(false)
    val isRootAvailable: StateFlow<Boolean> = _isRootAvailable.asStateFlow()

    init {
        checkRoot()
    }

    fun checkRoot(): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val exit = process.waitFor()
            val available = (exit == 0)
            _isRootAvailable.value = available
            logCommand("su -c id", exit, if (available) "uid=0(root) gid=0(root)" else "Permission denied", "", available)
            available
        } catch (e: Exception) {
            _isRootAvailable.value = false
            logCommand("su -c id", -1, "", e.message ?: "No su binary available", false)
            false
        }
    }

    suspend fun execute(command: String, requireRoot: Boolean = true): ShellLogEntry = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        try {
            val process = if (requireRoot && _isRootAvailable.value) {
                Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            } else {
                Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            }

            val stdoutBuilder = StringBuilder()
            val stderrBuilder = StringBuilder()

            val stdoutReader = BufferedReader(InputStreamReader(process.inputStream))
            val stderrReader = BufferedReader(InputStreamReader(process.errorStream))

            var line: String?
            while (stdoutReader.readLine().also { line = it } != null) {
                stdoutBuilder.append(line).append("\n")
            }
            while (stderrReader.readLine().also { line = it } != null) {
                stderrBuilder.append(line).append("\n")
            }

            val exitCode = process.waitFor()
            val entry = ShellLogEntry(
                timestamp = startTime,
                command = command,
                exitCode = exitCode,
                stdout = stdoutBuilder.toString().trim(),
                stderr = stderrBuilder.toString().trim(),
                isRoot = requireRoot && _isRootAvailable.value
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
                isRoot = requireRoot && _isRootAvailable.value
            )
            addLog(entry)
            entry
        }
    }

    suspend fun executeBatch(commands: List<String>, requireRoot: Boolean = true): List<ShellLogEntry> {
        val results = mutableListOf<ShellLogEntry>()
        for (cmd in commands) {
            results.add(execute(cmd, requireRoot))
        }
        return results
    }

    private fun logCommand(cmd: String, exit: Int, out: String, err: String, root: Boolean) {
        val entry = ShellLogEntry(
            command = cmd,
            exitCode = exit,
            stdout = out,
            stderr = err,
            isRoot = root
        )
        addLog(entry)
    }

    private fun addLog(entry: ShellLogEntry) {
        val current = _logsFlow.value.toMutableList()
        current.add(0, entry)
        if (current.size > 200) {
            current.removeAt(current.size - 1)
        }
        _logsFlow.value = current
    }

    fun clearLogs() {
        _logsFlow.value = emptyList()
    }
}
