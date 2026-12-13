package com.sshmonitor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.jcraft.jsch.JSch

data class MonitorState(
    val profiles: List<ServerProfile> = emptyList(), val active: ServerProfile? = null,
    val samples: List<Sample> = emptyList(), val status: String = "Desconectado", val error: String? = null,
    val showRaw: Boolean = false,
    val circularCharts: Boolean = false,
    val visibleCards: Set<String> = setOf("cpu", "ram", "temperature", "power", "cores", "memory", "sensors", "storage", "network", "system"),
    val collapsedSections: Set<String> = setOf("cores"),
    val metricOrder: List<String> = listOf("cpu", "ram", "temperature", "power", "network"),
    val sectionOrder: List<String> = listOf("system", "cores", "memory", "sensors", "storage", "network", "diagnostics"),
    val metricWidthsDp: Map<String, Int> = emptyMap()
)
class MonitorViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SecretStore(app)
    private val stream = MetricStream()
    private val _state = MutableStateFlow(MonitorState(profiles = store.load()).withDashboard(store.loadDashboard()))
    val state = _state.asStateFlow()
    private var job: Job? = null

    fun save(profile: ServerProfile) {
        val list = (_state.value.profiles.filterNot { it.id == profile.id } + profile).sortedBy { it.name.lowercase() }
        store.save(list); _state.value = _state.value.copy(profiles = list)
    }
    fun delete(profile: ServerProfile) { val list = _state.value.profiles - profile; store.save(list); _state.value = _state.value.copy(profiles = list) }
    fun connect(profile: ServerProfile) {
        disconnect()
        _state.value = _state.value.copy(active = profile, samples = emptyList(), error = null, status = "Conectando…")
        job = viewModelScope.launch {
            _state.value = _state.value.copy(status = "Conectado")
            stream.stream(profile, { s -> _state.value = _state.value.copy(samples = (_state.value.samples + s).takeLast(60), status = "Conectado", error = null) },
                { e -> _state.value = _state.value.copy(status = "Reconectando", error = e) })
        }
    }
    fun disconnect() { job?.cancel(); job = null; stream.close(); _state.value = _state.value.copy(active = null, status = "Desconectado") }
    fun pause() { if (_state.value.active != null) { val p = _state.value.active!!; disconnect(); _state.value = _state.value.copy(active = p, status = "Pausado") } }
    fun resume() { val p = _state.value.active; if (p != null && job?.isActive != true) connect(p) }
    fun toggleRaw() { _state.value = _state.value.copy(showRaw = !_state.value.showRaw) }
    fun setCircularCharts(enabled: Boolean) {
        _state.value = _state.value.copy(circularCharts = enabled)
        persistDashboard()
    }
    fun toggleCard(id: String) {
        val cards = _state.value.visibleCards.toMutableSet()
        if (!cards.add(id)) cards.remove(id)
        _state.value = _state.value.copy(visibleCards = cards)
        persistDashboard()
    }
    fun toggleSection(id: String) {
        val collapsed = _state.value.collapsedSections.toMutableSet()
        if (!collapsed.add(id)) collapsed.remove(id)
        _state.value = _state.value.copy(collapsedSections = collapsed)
        persistDashboard()
    }
    fun moveMetric(id: String, direction: Int) {
        val order = _state.value.metricOrder.toMutableList()
        val from = order.indexOf(id); val to = (from + direction).coerceIn(0, order.lastIndex)
        if (from < 0 || to == from) return
        val item = order.removeAt(from); order.add(to, item)
        _state.value = _state.value.copy(metricOrder = order)
        persistDashboard()
    }
    fun moveSection(id: String, direction: Int) {
        val order = _state.value.sectionOrder.toMutableList()
        val from = order.indexOf(id)
        val to = (from + direction).coerceIn(0, order.lastIndex)
        if (from < 0 || to == from) return
        val item = order.removeAt(from)
        order.add(to, item)
        _state.value = _state.value.copy(sectionOrder = order)
        persistDashboard()
    }
    fun setMetricWidth(id: String, widthDp: Int) {
        val widths = _state.value.metricWidthsDp + (id to widthDp.coerceIn(150, 600))
        _state.value = _state.value.copy(metricWidthsDp = widths)
        persistDashboard()
    }
    private fun persistDashboard() {
        val current = _state.value
        store.saveDashboard(DashboardPrefs(
            metricOrder = current.metricOrder,
            sectionOrder = current.sectionOrder,
            metricWidthsDp = current.metricWidthsDp,
            circularCharts = current.circularCharts,
            visibleCards = current.visibleCards.toList(),
            collapsedSections = current.collapsedSections.toList()
        ))
    }
    fun runCommand(command: String, done: (String) -> Unit) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) { runCatching { stream.execute(command) }.getOrElse { "Error: ${it.message ?: "falló el comando"}" } }
        done(result)
    }
    fun test(profile: ServerProfile, done: (String) -> Unit) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) { runCatching {
            val j = JSch()
            if (profile.auth == "key") { val f = java.io.File.createTempFile("ssh-check", ".key"); f.writeText(profile.secret); j.addIdentity(f.absolutePath); f.delete() }
            val s = j.getSession(profile.user, profile.host, profile.port)
            if (profile.auth == "password") s.setPassword(profile.secret)
            s.setConfig("StrictHostKeyChecking", "no"); s.connect(10000); s.disconnect(); "Conexión SSH correcta"
        }.getOrElse { "Falló: ${it.message ?: "error SSH"}" } }
        done(result)
    }
    override fun onCleared() { disconnect(); super.onCleared() }
}

private val defaultMetricOrder = listOf("cpu", "ram", "temperature", "power", "network")
private val defaultSectionOrder = listOf("system", "cores", "memory", "sensors", "storage", "network", "diagnostics")
private val defaultVisibleCards = setOf("cpu", "ram", "temperature", "power", "cores", "memory", "sensors", "storage", "network", "system")
private val defaultCollapsedSections = setOf("cores")
private val dashboardSections = setOf("cores", "memory", "sensors", "storage", "network", "diagnostics", "system")
private fun MonitorState.withDashboard(prefs: DashboardPrefs): MonitorState {
    val saved = prefs.metricOrder.filter { it in defaultMetricOrder }
    val savedSections = prefs.sectionOrder.filter { it in defaultSectionOrder }
    // 220 dp was the old fixed default. Treat it as automatic while retaining
    // explicit custom sizes saved by the user.
    val widths = prefs.metricWidthsDp.filterKeys { it in defaultMetricOrder && prefs.metricWidthsDp[it] != 220 }
    return copy(
        metricOrder = saved + defaultMetricOrder.filterNot { it in saved },
        sectionOrder = savedSections + defaultSectionOrder.filterNot { it in savedSections },
        metricWidthsDp = widths,
        circularCharts = prefs.circularCharts ?: false,
        visibleCards = prefs.visibleCards?.toSet() ?: defaultVisibleCards,
        collapsedSections = prefs.collapsedSections?.toSet()?.intersect(dashboardSections) ?: defaultCollapsedSections
    )
}
