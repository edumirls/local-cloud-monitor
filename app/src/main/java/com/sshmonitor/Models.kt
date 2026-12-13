package com.sshmonitor

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable data class ServerProfile(
    val id: String = java.util.UUID.randomUUID().toString(), val name: String = "", val host: String = "",
    val port: Int = 22, val user: String = "", val auth: String = "password", val secret: String = "", val refresh: Int = 1
)
@Serializable data class DashboardPrefs(
    val metricOrder: List<String> = listOf("cpu", "ram", "temperature", "power", "network"),
    val sectionOrder: List<String> = listOf("system", "cores", "memory", "sensors", "storage", "network", "diagnostics"),
    val metricWidthsDp: Map<String, Int> = emptyMap(),
    val circularCharts: Boolean? = null,
    val visibleCards: List<String>? = null,
    val collapsedSections: List<String>? = null
)
@Serializable data class Temperature(val name: String, val celsius: Double, val isCpu: Boolean = false)
@Serializable data class Disk(val mount: String, val used: Double, val size: String)
@Serializable data class Sample(
    val cpu: Double = 0.0, val cores: List<Double> = emptyList(), val freq: Long = 0,
    val load: List<Double> = emptyList(), val uptime: Double = 0.0,
    val memTotal: Long = 0, val memUsed: Long = 0, val memAvailable: Long = 0, val cache: Long = 0,
    val swapTotal: Long = 0, val swapUsed: Long = 0, val temperatures: List<Temperature> = emptyList(),
    val watts: Double? = null, val disks: List<Disk> = emptyList(), val rx: Double = 0.0, val tx: Double = 0.0, val raw: String = ""
) { val cpuTemp get() = temperatures.filter { it.isCpu }.maxOfOrNull { it.celsius } }
object MetricsParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    fun parse(line: String) = json.decodeFromString<Sample>(line).copy(raw = line)
}
