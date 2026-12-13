package com.sshmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val context = androidx.compose.ui.platform.LocalContext.current
            val vm: MonitorViewModel = viewModel()
            val state by vm.state.collectAsState()
            var fullscreen by rememberSaveable { mutableStateOf(false) }
            val dark = isSystemInDarkTheme()
            val colors = if (android.os.Build.VERSION.SDK_INT >= 31) {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else if (dark) darkColorScheme() else lightColorScheme()
            SideEffect {
                window.statusBarColor = colors.surface.toArgb()
                window.navigationBarColor = colors.surface.toArgb()
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                    if (fullscreen && state.active != null) hide(WindowInsetsCompat.Type.systemBars())
                    else show(WindowInsetsCompat.Type.systemBars())
                }
            }
            BackHandler(enabled = fullscreen) { fullscreen = false }
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            DisposableEffect(lifecycle) {
                val observer = LifecycleEventObserver { _, event -> when (event) { Lifecycle.Event.ON_STOP -> vm.pause(); Lifecycle.Event.ON_START -> vm.resume(); else -> Unit } }
                lifecycle.addObserver(observer); onDispose { lifecycle.removeObserver(observer) }
            }
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (state.active != null) Dashboard(state, vm, fullscreen, { fullscreen = it }) else ServerList(state, vm)
                }
            }
        }
    }
}

@Composable private fun ServerList(state: MonitorState, vm: MonitorViewModel) {
    var editor by remember { mutableStateOf<ServerProfile?>(null) }
    var create by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, floatingActionButton = { FloatingActionButton(onClick = { create = true }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.background) { Icon(Icons.Default.Add, "Agregar servidor") } }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(28.dp)); Text("SSH SERVER MONITOR", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp)); Text("Tus servidores", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Telemetría Linux en tiempo real", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))
            if (state.profiles.isEmpty()) EmptyCard { create = true }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
                items(state.profiles, key = { it.id }) { profile ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f)), modifier = Modifier.fillMaxWidth().clickable { vm.connect(profile) }) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = .12f), CircleShape), Alignment.Center) { Text("${profile.name.take(1).uppercase()}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text(profile.name.ifBlank { profile.host }, fontWeight = FontWeight.SemiBold)
                                Text("${profile.user}@${profile.host}:${profile.port}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { editor = profile }) { Icon(Icons.Default.Edit, "Editar", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                            IconButton(onClick = { vm.delete(profile) }) { Icon(Icons.Default.Delete, "Eliminar", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
    }
    if (create || editor != null) ProfileDialog(editor ?: ServerProfile(), vm, { create = false; editor = null }, { notice = it })
    notice?.let { AlertDialog(onDismissRequest = { notice = null }, confirmButton = { TextButton(onClick = { notice = null }) { Text("Cerrar") } }, text = { Text(it) }, containerColor = MaterialTheme.colorScheme.surface) }
}

@Composable private fun EmptyCard(add: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clickable(onClick = add)) {
        Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp)); Spacer(Modifier.height(12.dp)); Text("Sin servidores", fontWeight = FontWeight.SemiBold)
            Text("Agrega tu primer host Linux para comenzar.", color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.height(12.dp)); OutlinedButton(onClick = add) { Text("Agregar servidor") }
        }
    }
}

@Composable private fun ProfileDialog(initial: ServerProfile, vm: MonitorViewModel, close: () -> Unit, report: (String) -> Unit) {
    var p by remember(initial.id) { mutableStateOf(initial) }
    var testing by remember { mutableStateOf(false) }
    var keyError by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val keyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching { context.contentResolver.openInputStream(uri)!!.bufferedReader().readText() }
            .onSuccess { p = p.copy(secret = it, auth = "key") }.onFailure { keyError = "No se pudo leer la llave" }
    }
    AlertDialog(onDismissRequest = close, containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (p.host.isBlank()) "Nuevo servidor" else "Perfil del servidor") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.heightIn(max = 560.dp)) {
                item { FormField("Nombre", p.name, { p = p.copy(name = it) }) }
                item { FormField("Host o IP", p.host, { p = p.copy(host = it) }) }
                item { FormField("Puerto SSH", p.port.toString(), { p = p.copy(port = it.toIntOrNull() ?: 22) }, KeyboardType.Number) }
                item { FormField("Usuario", p.user, { p = p.copy(user = it) }) }
                item { Text("Autenticación", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium) }
                item { Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = p.auth == "password", onClick = { p = p.copy(auth = "password") }, label = { Text("Contraseña") })
                    Spacer(Modifier.width(8.dp)); FilterChip(selected = p.auth == "key", onClick = { p = p.copy(auth = "key") }, label = { Text("Llave") })
                } }
                if (p.auth == "password") item { OutlinedTextField(value = p.secret, onValueChange = { p = p.copy(secret = it) }, label = { Text("Contraseña") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true) }
                else item { Column { OutlinedButton(onClick = { keyPicker.launch(arrayOf("*/*")) }) { Text("Seleccionar archivo de llave privada") }; Text(if (p.secret.isBlank()) "PEM / OpenSSH" else "Llave cargada · ${p.secret.length} caracteres", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall); keyError?.let { Text(it, color = MaterialTheme.colorScheme.error) } } }
                item { Text("Intervalo de refresco · ${p.refresh}s", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                item { Slider(value = p.refresh.toFloat(), onValueChange = { p = p.copy(refresh = it.toInt().coerceIn(1, 10)) }, valueRange = 1f..10f, steps = 8) }
                item {
                    OutlinedButton(
                        onClick = { testing = true; vm.test(p) { report(it); testing = false } },
                        enabled = !testing,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (testing) "Probando conexión…" else "Probar conexión") }
                }
            }
        },
        confirmButton = { Button(onClick = { if (p.host.isNotBlank() && p.user.isNotBlank() && p.secret.isNotBlank()) { vm.save(p); close() } else report("Completa host, usuario y credencial") }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancelar") } })
}

@Composable private fun FormField(label: String, value: String, onValue: (String) -> Unit, keyboard: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(value = value, onValueChange = onValue, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = keyboard))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Dashboard(state: MonitorState, vm: MonitorViewModel, fullscreen: Boolean, setFullscreen: (Boolean) -> Unit) {
    val sample = state.samples.lastOrNull()
    var showSettings by remember { mutableStateOf(false) }
    var showConsole by remember { mutableStateOf(false) }
    var command by remember { mutableStateOf("") }
    var consoleResult by remember { mutableStateOf("") }
    var commandRunning by remember { mutableStateOf(false) }
    val visible = state.visibleCards
    val dashboardListState = rememberLazyListState()
    LaunchedEffect(fullscreen) { if (fullscreen) dashboardListState.scrollToItem(0) }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        if (!fullscreen) Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.disconnect() }) { Icon(Icons.Default.ArrowBack, "Servidores") }
            Column(Modifier.weight(1f)) { Text(state.active?.name ?: "Servidor", fontWeight = FontWeight.Bold); Text("${state.status} · ${state.active?.host}", color = if (state.error == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            IconButton(onClick = { state.active?.let(vm::connect) }) { Icon(Icons.Default.Refresh, "Reconectar", tint = MaterialTheme.colorScheme.primary) }
            IconButton(onClick = { showConsole = true }) { Icon(Icons.Default.Terminal, "Consola SSH", tint = MaterialTheme.colorScheme.primary) }
            IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Apariencia y tarjetas", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            IconButton(onClick = { setFullscreen(true) }) { Icon(Icons.Default.Fullscreen, "Pantalla completa") }
            IconButton(onClick = { vm.disconnect() }) { Icon(Icons.Default.PowerSettingsNew, "Desconectar", tint = MaterialTheme.colorScheme.error) }
        }
    }) { pad ->
        Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = dashboardListState,
            modifier = Modifier.fillMaxSize().then(if (fullscreen) Modifier.padding(horizontal = 10.dp, vertical = 10.dp) else Modifier.padding(pad).padding(horizontal = 16.dp)),
            verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val gap = 10.dp
                    val availableWidth = maxWidth
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
                        state.metricOrder.filter { visible.contains(it) }.forEach { id ->
                            // Fullscreen only hides system chrome and lower details. Keep
                            // the same card sizing as the normal dashboard despite its
                            // slightly wider horizontal padding.
                            val widthReference = (availableWidth - if (fullscreen) 12.dp else 0.dp).coerceAtLeast(1.dp)
                            val responsiveWidth = if (state.circularCharts) responsiveCircularMetricWidth(widthReference) else responsiveMetricWidth(widthReference)
                            val configuredWidth = state.metricWidthsDp[id]?.dp ?: responsiveWidth
                            val preferredWidth = if (state.circularCharts) configuredWidth.coerceAtMost(responsiveWidth) else configuredWidth
                            val cardModifier = Modifier.width(preferredWidth.coerceAtMost(availableWidth).coerceAtLeast(1.dp))
                            when (id) {
                                "cpu" -> MetricCard("CPU", sample?.cpu ?: 0.0, "%", Icons.Default.Memory, state.samples.map { it.cpu }, cardModifier, circular = state.circularCharts, scaleMax = 100.0)
                                "ram" -> {
                                    val ramPct = if ((sample?.memTotal ?: 0) > 0) sample!!.memUsed.toDouble() * 100 / sample.memTotal else 0.0
                                    MetricCard("RAM", ramPct, "%", Icons.Default.Memory, state.samples.map { if (it.memTotal > 0) it.memUsed * 100.0 / it.memTotal else 0.0 }, cardModifier, circular = state.circularCharts, scaleMax = 100.0)
                                }
                                "temperature" -> MetricCard("CPU TEMP", sample?.cpuTemp ?: 0.0, "°C", Icons.Default.Thermostat, state.samples.mapNotNull { it.cpuTemp }, cardModifier, sample?.cpuTemp != null, state.circularCharts, ((sample?.cpuTemp ?: 0.0) / 120.0).toFloat(), 120.0)
                                "power" -> MetricCard("CONSUMO", sample?.watts ?: 0.0, "W", Icons.Default.Bolt, state.samples.mapNotNull { it.watts }, cardModifier, sample?.watts != null, state.circularCharts, ((sample?.watts ?: 0.0) / 250.0).toFloat(), 250.0)
                                "network" -> NetworkMetricCard(state.samples, sample?.rx ?: 0.0, sample?.tx ?: 0.0, cardModifier)
                            }
                        }
                    }
                }
            }
                state.sectionOrder.forEach { section ->
                    when (section) {
                        "system" -> if (visible.contains("system")) item(key = "section_system") {
                            val expanded = "system" !in state.collapsedSections
                            CollapsibleHeader("Sistema", "${sample?.load?.joinToString(" · ") { fmt(it) }?.ifEmpty { "—" } ?: "Esperando métricas"} load · ${sample?.let { duration(it.uptime) } ?: "—"} activo", expanded) { vm.toggleSection("system") }
                        }
                        "cores" -> if (visible.contains("cores")) item(key = "section_cores") {
                            val expanded = "cores" !in state.collapsedSections
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(17.dp)) {
                                    CollapsibleHeader("CPU por núcleo", "${sample?.cores?.size ?: 0} núcleos", expanded, icon = Icons.Default.Memory, onClick = { vm.toggleSection("cores") })
                                    if (expanded) sample?.cores?.forEachIndexed { idx, value -> Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) { Text("CPU $idx", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(55.dp)); LinearProgressIndicator(progress = { (value / 100).toFloat() }, modifier = Modifier.weight(1f).height(5.dp), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant); Text(" ${fmt(value)}%", modifier = Modifier.width(55.dp)) } }
                                }
                            }
                        }
                        "memory" -> if (visible.contains("memory")) {
                            item(key = "section_memory_header") { val expanded = "memory" !in state.collapsedSections; CollapsibleHeader("Memoria", "RAM y swap", expanded) { vm.toggleSection("memory") } }
                            if ("memory" !in state.collapsedSections) item(key = "section_memory_detail") { InfoCard {
                                DataLine("En uso", "${mb(sample?.memUsed)} / ${mb(sample?.memTotal)}")
                                LinearProgressIndicator(progress = { if ((sample?.memTotal ?: 0) > 0) (sample!!.memUsed.toFloat() / sample.memTotal).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().height(6.dp), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
                                DataLine("Disponible", mb(sample?.memAvailable)); DataLine("Caché", mb(sample?.cache)); DataLine("Swap", "${mb(sample?.swapUsed)} / ${mb(sample?.swapTotal)}")
                            } }
                        }
                        "sensors" -> if (visible.contains("sensors")) {
                            item(key = "section_sensors_header") { val expanded = "sensors" !in state.collapsedSections; CollapsibleHeader("Temperaturas", "${sample?.temperatures?.size ?: 0} sensores", expanded) { vm.toggleSection("sensors") } }
                            if ("sensors" !in state.collapsedSections) item(key = "section_sensors_detail") { InfoCard { if (sample?.temperatures.isNullOrEmpty()) Text("No hay sensores visibles para el usuario SSH", color = MaterialTheme.colorScheme.onSurfaceVariant) else sample!!.temperatures.forEach { DataLine(if (it.isCpu) "${it.name} · CPU" else it.name, "${fmt(it.celsius)} °C", it.celsius >= 80) } } }
                        }
                        "storage" -> if (visible.contains("storage")) {
                            item(key = "section_storage_header") { val expanded = "storage" !in state.collapsedSections; CollapsibleHeader("Almacenamiento", "Particiones montadas", expanded) { vm.toggleSection("storage") } }
                            if ("storage" !in state.collapsedSections) item(key = "section_storage_detail") { InfoCard { if (sample?.disks.isNullOrEmpty()) Text("Esperando datos de disco", color = MaterialTheme.colorScheme.onSurfaceVariant) else sample!!.disks.forEach { disk -> Text("${disk.mount}  ·  ${disk.size}", style = MaterialTheme.typography.bodySmall); LinearProgressIndicator(progress = { (disk.used.toFloat() / 100).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 10.dp).height(5.dp), color = if (disk.used > 85) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant) } } }
                        }
                        "network" -> if (visible.contains("network")) {
                            item(key = "section_network_header") { val expanded = "network" !in state.collapsedSections; CollapsibleHeader("Red en vivo", "Sin loopback", expanded) { vm.toggleSection("network") } }
                            if ("network" !in state.collapsedSections) item(key = "section_network_detail") { InfoCard { DataLine("↓ RX", "${fmt(sample?.rx ?: 0.0)} KB/s"); DataLine("↑ TX", "${fmt(sample?.tx ?: 0.0)} KB/s"); DataLine("Frecuencia CPU", "${if ((sample?.freq ?: 0) > 0) "${sample!!.freq / 1000} MHz" else "—"}") } }
                        }
                        "diagnostics" -> if (visible.contains("diagnostics")) {
                            item(key = "section_diagnostics_header") { val expanded = "diagnostics" !in state.collapsedSections; CollapsibleHeader("Diagnóstico", "Última trama JSON", expanded) { vm.toggleSection("diagnostics") } }
                            if ("diagnostics" !in state.collapsedSections) item(key = "section_diagnostics_detail") { InfoCard { Text(state.error ?: sample?.raw ?: "Esperando primera trama…", color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) } }
                        }
                    }
                }
                if (visible.contains("power") && sample?.watts == null) item(key = "power_hint") { Text("Este servidor no publica sensores de energía accesibles (RAPL, hwmon o batería); por eso el consumo aparece como —.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 4.dp)) }
                if (visible.none { it in setOf("cpu", "ram", "temperature", "power", "system", "cores", "memory", "sensors", "storage", "network", "diagnostics") }) item(key = "empty_dashboard") { Text("No hay tarjetas visibles. Abre ajustes para volver a mostrar alguna.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (fullscreen) SmallFloatingActionButton(onClick = { setFullscreen(false) }, modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp)) { Icon(Icons.Default.FullscreenExit, "Salir de pantalla completa") }
        }
    }
    if (showSettings) DisplaySettingsDialog(state, vm, { showSettings = false })
    if (showConsole) Dialog(onDismissRequest = { showConsole = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Terminal, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("Consola SSH", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(state.active?.host ?: "", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { showConsole = false }) { Text("Salir") }
                }
                SelectionContainer(Modifier.weight(1f).fillMaxWidth()) {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)).verticalScroll(rememberScrollState()).padding(14.dp)) {
                        Text(consoleResult.ifBlank { "Consola lista. Escribe un comando para ejecutarlo en el servidor." }, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = command, onValueChange = { command = it }, label = { Text("Comando") }, placeholder = { Text("uname -a") }, modifier = Modifier.weight(1f), minLines = 1, maxLines = 3, textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace))
                    Button(enabled = command.isNotBlank() && !commandRunning, onClick = { val submitted = command; commandRunning = true; consoleResult += "\n$ $submitted\n"; vm.runCommand(submitted) { consoleResult += "$it\n"; commandRunning = false; command = "" } }) {
                        if (commandRunning) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Enviar")
                    }
                }
            }
        }
    }
}

@Composable private fun DisplaySettingsDialog(state: MonitorState, vm: MonitorViewModel, close: () -> Unit) {
    var widthDraft by remember(state.metricWidthsDp) { mutableStateOf(state.metricWidthsDp) }
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp - 32.dp
    val automaticWidth = (if (state.circularCharts) responsiveCircularMetricWidth(screenWidth.coerceAtLeast(1.dp)) else responsiveMetricWidth(screenWidth.coerceAtLeast(1.dp))).value.toInt()
    val options = listOf(
        "cpu" to "CPU", "ram" to "RAM", "temperature" to "Temperatura CPU", "power" to "Consumo",
        "cores" to "Núcleos", "memory" to "RAM y swap", "sensors" to "Sensores térmicos",
        "storage" to "Almacenamiento", "network" to "Red", "system" to "Carga y uptime", "diagnostics" to "JSON de diagnóstico"
    )
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Apariencia y tarjetas") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Indicadores", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !state.circularCharts, onClick = { vm.setCircularCharts(false) }, label = { Text("Línea") })
                    FilterChip(selected = state.circularCharts, onClick = { vm.setCircularCharts(true) }, label = { Text("Circular") })
                }
                Spacer(Modifier.height(4.dp))
                Text("Tarjetas visibles", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                options.forEach { (id, title) ->
                    FilterChip(selected = state.visibleCards.contains(id), onClick = { vm.toggleCard(id) }, label = { Text(title) })
                }
                Spacer(Modifier.height(4.dp))
                Text("Orden y tamaño de indicadores", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Por defecto, el ancho se adapta a la pantalla. Ajusta cada indicador manualmente si lo prefieres.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val metricNames = mapOf("cpu" to "CPU", "ram" to "RAM", "temperature" to "Temperatura CPU", "power" to "Consumo", "network" to "Red")
                state.metricOrder.forEachIndexed { index, id ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(metricNames[id] ?: id, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { vm.moveMetric(id, -1) }, enabled = index > 0) { Icon(Icons.Default.ArrowUpward, "Mover arriba") }
                        IconButton(onClick = { vm.moveMetric(id, 1) }, enabled = index < state.metricOrder.lastIndex) { Icon(Icons.Default.ArrowDownward, "Mover abajo") }
                    }
                    val maxWidth = if (state.circularCharts) automaticWidth else 600
                    val width = (widthDraft[id] ?: state.metricWidthsDp[id] ?: automaticWidth).coerceAtMost(maxWidth)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("$width dp", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(64.dp))
                        Slider(value = width.toFloat(), onValueChange = { widthDraft = widthDraft + (id to it.toInt()) }, onValueChangeFinished = { vm.setMetricWidth(id, widthDraft[id] ?: width) }, valueRange = 150f..maxWidth.toFloat().coerceAtLeast(150f), steps = 17, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Orden de las secciones inferiores", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val sectionNames = mapOf(
                    "system" to "Sistema", "cores" to "CPU por núcleo", "memory" to "Memoria",
                    "sensors" to "Temperaturas", "storage" to "Almacenamiento", "network" to "Red en vivo",
                    "diagnostics" to "Diagnóstico"
                )
                state.sectionOrder.forEachIndexed { index, id ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(sectionNames[id] ?: id, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { vm.moveSection(id, -1) }, enabled = index > 0) { Icon(Icons.Default.ArrowUpward, "Mover ${sectionNames[id]} arriba") }
                        IconButton(onClick = { vm.moveSection(id, 1) }, enabled = index < state.sectionOrder.lastIndex) { Icon(Icons.Default.ArrowDownward, "Mover ${sectionNames[id]} abajo") }
                    }
                }
                Text("Los colores siguen la paleta del dispositivo en Android 12 o posterior.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Listo") } }
    )
}

private fun responsiveMetricWidth(availableWidth: Dp): Dp = when {
    availableWidth < 500.dp -> availableWidth
    availableWidth < 740.dp -> ((availableWidth - 10.dp) / 2).coerceIn(190.dp, 360.dp)
    else -> ((availableWidth - 20.dp) / 3).coerceIn(240.dp, 340.dp)
}

private fun responsiveCircularMetricWidth(availableWidth: Dp): Dp = when {
    availableWidth < 500.dp -> availableWidth
    availableWidth < 740.dp -> ((availableWidth - 10.dp) / 2).coerceIn(190.dp, 340.dp)
    else -> ((availableWidth - 44.dp) / 3).coerceIn(210.dp, 310.dp)
}

@Composable private fun MetricCard(title: String, value: Double, unit: String, icon: androidx.compose.ui.graphics.vector.ImageVector, history: List<Double>, modifier: Modifier, available: Boolean = true, circular: Boolean = false, progress: Float = (value / 100.0).toFloat(), scaleMax: Double? = null) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(19.dp)) {
        Column(Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            Spacer(Modifier.height(8.dp))
            if (circular) {
                BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                    val ringWidth = maxWidth
                    val ringStroke = (ringWidth.value * .065f).coerceIn(10f, 30f)
                    CircularGauge(progress, Modifier.fillMaxSize(), strokeDp = ringStroke)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(ringWidth * .16f)) {
                        Text(if (available) fmt(value) else "—", fontSize = (ringWidth.value * .20f).coerceIn(28f, 48f).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        Text(unit, fontSize = (ringWidth.value * .105f).coerceIn(14f, 20f).sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val readingSize = (maxWidth.value * .14f).coerceIn(30f, 40f).sp
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(if (available) fmt(value) else "—", fontSize = readingSize, lineHeight = readingSize * 1.05f, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            Text(" $unit", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp), maxLines = 1)
                        }
                        Spacer(Modifier.height(8.dp))
                        Sparkline(history, Modifier.fillMaxWidth().height(58.dp), scaleMax)
                    }
                }
            }
        }
    }
}
@Composable private fun CircularGauge(progress: Float, modifier: Modifier = Modifier, strokeDp: Float = 7f) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val strokeWidth = strokeDp.dp.toPx()
        drawArc(track, -90f, 360f, false, style = Stroke(width = strokeWidth, cap = StrokeCap.Butt))
        drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}
@Composable private fun NetworkMetricCard(samples: List<Sample>, rx: Double, tx: Double, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(19.dp)) {
        Column(Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Wifi, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("RED", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.weight(1f))
                Text("KB/s", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("↓ RX", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                    Text(fmt(rx), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Column(Modifier.weight(1f)) {
                    Text("↑ TX", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelSmall)
                    Text(fmt(tx), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            DualSparkline(samples.map { it.rx }, samples.map { it.tx }, Modifier.fillMaxWidth().height(48.dp))
        }
    }
}
@Composable private fun DualSparkline(rx: List<Double>, tx: List<Double>, modifier: Modifier = Modifier) {
    val rxColor = MaterialTheme.colorScheme.primary
    val txColor = MaterialTheme.colorScheme.tertiary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        for (row in 1..3) {
            val y = size.height * row / 4f
            drawLine(grid.copy(alpha = .55f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        if (rx.size < 2 || tx.size < 2) return@Canvas
        val max = (rx + tx).maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        fun drawSeries(values: List<Double>, color: Color) {
            val points = values.mapIndexed { index, value ->
                Offset(size.width * index / (values.size - 1), size.height - (value / max * (size.height * .82f)).toFloat() - size.height * .08f)
            }
            val line = Path().apply { moveTo(points.first().x, points.first().y); points.drop(1).forEach { lineTo(it.x, it.y) } }
            val area = Path().apply {
                moveTo(points.first().x, size.height)
                lineTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, size.height)
                close()
            }
            drawPath(area, color.copy(alpha = .08f))
            drawPath(line, color, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
        drawSeries(rx, rxColor)
        drawSeries(tx, txColor)
    }
}
@Composable private fun Sparkline(values: List<Double>, modifier: Modifier = Modifier, scaleMax: Double? = null) {
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        for (row in 1..3) {
            val y = size.height * row / 4f
            drawLine(grid.copy(alpha = .55f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        if (values.size < 2) return@Canvas
        val ceiling = (scaleMax ?: values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        val pts = values.mapIndexed { i, v ->
            val ratio = (v / ceiling).coerceIn(0.0, 1.0)
            Offset(size.width * i / (values.size - 1), size.height - (ratio * (size.height * .82f)).toFloat() - size.height * .08f)
        }
        val line = Path().apply { moveTo(pts.first().x, pts.first().y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        val area = Path().apply {
            moveTo(pts.first().x, size.height)
            lineTo(pts.first().x, pts.first().y)
            pts.drop(1).forEach { lineTo(it.x, it.y) }
            lineTo(pts.last().x, size.height)
            close()
        }
        drawPath(area, color.copy(alpha = .10f))
        drawPath(line, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}
@Composable private fun CollapsibleHeader(title: String, caption: String, expanded: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(9.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (expanded) Text(caption, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        Icon(if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight, if (expanded) "Ocultar detalles" else "Mostrar detalles", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun InfoCard(content: @Composable ColumnScope.() -> Unit) { Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content) } }
@Composable private fun DataLine(label: String, value: String, alert: Boolean = false) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.weight(1f)); Text(value, color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium) } }
private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)
private fun mb(v: Long?) = v?.let { String.format(Locale.US, "%.0f MB", it / 1024.0) } ?: "—"
private fun duration(sec: Double): String { val d = sec.toLong() / 86400; val h = sec.toLong() / 3600 % 24; val m = sec.toLong() / 60 % 60; return if (d > 0) "${d}d ${h}h" else "${h}h ${m}m" }
