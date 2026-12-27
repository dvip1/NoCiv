package com.unciv.renderer3d.dev

import java.io.File
import java.lang.management.ManagementFactory
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** What results of the benchmark depend on. Nothing here tells whose computer it is, as the results are public. */
internal object ComputerInfo {
    private val os = System.getProperty("os.name")
    private val isWindows = os.startsWith("Windows")
    private val isLinux = os.startsWith("Linux")
    private const val GIB = 1024L * 1024 * 1024

    /** Labels and values in the order they are to be shown */
    fun describe(): Map<String, String> = linkedMapOf(
        "Processor" to "${processor() ?: "unknown"} (${Runtime.getRuntime().availableProcessors()} threads)",
        "Memory" to (totalMemory()?.let { "${(it + GIB - 1) / GIB} GB" } ?: "unknown"),
        "System" to (system() ?: "unknown"),
        "Java" to "${System.getProperty("java.version") ?: "unknown"}, ${System.getProperty("java.vendor") ?: "unknown"}",
        "Power" to (power() ?: "unknown"),
        "Commit" to commit(),
        "Date" to LocalDate.now().toString()
    )

    /** Megabytes of memory the whole game takes, including what is outside of the Java heap, or null if unknown */
    fun usedMemory(): Long? = when {
        isLinux -> read("/proc/self/status")?.split('\n')?.firstOrNull { it.startsWith("VmRSS:") }?.substringAfter(':')?.trim()?.substringBefore(' ')?.toLongOrNull()?.div(1024)
        isWindows -> ManagementFactory.getRuntimeMXBean().name.substringBefore('@').toLongOrNull()
            ?.let { pid -> run("powershell", "-NoProfile", "-Command", "(Get-Process -Id ${pid}).WorkingSet64") }?.toLongOrNull()?.div(1024 * 1024)
        else -> null
    }

    private fun processor(): String? = when {
        isWindows -> run("powershell", "-NoProfile", "-Command", "(Get-CimInstance Win32_Processor | Select-Object -First 1).Name")?.takeIf { it.isNotEmpty() }
            ?: System.getenv("PROCESSOR_IDENTIFIER")
        isLinux -> read("/proc/cpuinfo")?.split('\n')?.firstOrNull { it.startsWith("model name") }?.substringAfter(':')?.trim()
        else -> null
    }

    private fun totalMemory(): Long? = when {
        isWindows -> run("powershell", "-NoProfile", "-Command", "(Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory")?.toLongOrNull()
        isLinux -> read("/proc/meminfo")?.split('\n')?.firstOrNull { it.startsWith("MemTotal:") }?.substringAfter(':')?.trim()?.substringBefore(' ')?.toLongOrNull()?.times(1024)
        else -> null
    }

    private fun system(): String? =
        if (isLinux) read("/etc/os-release")?.split('\n')?.firstOrNull { it.startsWith("PRETTY_NAME=") }?.substringAfter('=')?.trim('"')
        else "$os ${System.getProperty("os.version")}"

    private fun power(): String? = when {
        isWindows -> when (run("powershell", "-NoProfile", "-Command", "(Get-CimInstance Win32_Battery | Select-Object -First 1).BatteryStatus")) {
            null -> null
            "1" -> "battery"
            else -> "mains"
        }
        isLinux -> {
            val supplies = File("/sys/class/power_supply").listFiles().orEmpty()
            val mains = supplies.any { read("$it/type")?.trim() == "Mains" && read("$it/online")?.trim() == "1" }
            val battery = supplies.any { read("$it/type")?.trim() == "Battery" }
            val state = if (mains || !battery) "mains" else "battery"
            read("/sys/firmware/acpi/platform_profile")?.trim()?.takeIf { it.isNotEmpty() }?.let { "$state, $it" } ?: state
        }
        else -> null
    }

    private fun commit(): String {
        val hash = run("git", "rev-parse", "--short", "HEAD") ?: return "unknown"
        val changed = run("git", "status", "--porcelain", "--untracked-files=no")?.isNotEmpty() == true
        return if (changed) "$hash with changes" else hash
    }

    private fun read(path: String): String? = try {
        File(path).readText()
    } catch (e: Exception) {
        null
    }

    /** Output of a command, trimmed, or null if it fails or takes longer than 10 seconds. Its errors are discarded. */
    private fun run(vararg command: String): String? = try {
        val out = File.createTempFile("computer", ".out")
        val err = File.createTempFile("computer", ".err")
        try {
            val process = ProcessBuilder(*command).redirectOutput(out).redirectError(err).start()
            process.outputStream.close()
            val finished = process.waitFor(10, TimeUnit.SECONDS)
            if (!finished) process.destroyForcibly()
            if (finished && process.exitValue() == 0) out.readText().trim() else null
        } finally {
            out.delete()
            err.delete()
        }
    } catch (e: Exception) {
        null
    }
}
