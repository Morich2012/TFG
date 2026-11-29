package es.upm.tfg.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import es.upm.tfg.app.datos.Asignacion

@Composable
fun App(vm: AppViewModel = viewModel()) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    LaunchedEffect(estado.error, estado.aviso) {
        val mensaje = estado.error ?: estado.aviso
        if (mensaje != null) {
            avisos.showSnackbar(mensaje)
            vm.olvidarMensajes()
        }
    }
    TemaApp {
        Scaffold(
            topBar = { Barra(estado, vm) },
            snackbarHost = { SnackbarHost(avisos) },
        ) { relleno ->
            Box(Modifier.padding(relleno).fillMaxSize()) {
                when (estado.pantalla) {
                    Pantalla.CARGANDO -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                    Pantalla.ENTRAR -> Entrar(estado, vm)
                    Pantalla.HIJO -> PantallaHijo(estado, vm)
                    Pantalla.ADULTO -> PantallaAdulto(estado, vm)
                }
                if (estado.ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Barra(estado: Estado, vm: AppViewModel) {
    TopAppBar(
        title = { Text(estado.miembro?.let { "Hola, ${it.nombre}" } ?: "Hucha familiar") },
        actions = {
            if (estado.pantalla == Pantalla.HIJO || estado.pantalla == Pantalla.ADULTO) {
                IconButton(onClick = vm::actualizar) { Icon(Icons.Default.Refresh, "Actualizar") }
                IconButton(onClick = vm::salir) { Icon(Icons.AutoMirrored.Filled.Logout, "Salir") }
            }
        },
    )
}

// ---------------------------------------------------------------- entrar

@Composable
private fun Entrar(estado: Estado, vm: AppViewModel) {
    var pestana by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("¿Quién eres?", style = MaterialTheme.typography.headlineMedium)
        TabRow(selectedTabIndex = pestana) {
            Tab(selected = pestana == 0, onClick = { pestana = 0 }, text = { Text("Soy hijo o hija") })
            Tab(selected = pestana == 1, onClick = { pestana = 1 }, text = { Text("Soy adulto") })
        }
        if (pestana == 0) Vincular(estado, vm) else EntrarAdulto(estado, vm)
    }
}

@Composable
private fun Vincular(estado: Estado, vm: AppViewModel) {
    var codigo by remember { mutableStateOf("") }
    Text("Pide a tu madre, padre o tutor el código para este móvil y escríbelo aquí.")
    OutlinedTextField(
        value = codigo, onValueChange = { codigo = it.take(20) }, label = { Text("Código") },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
    )
    Button(onClick = { vm.vincular(codigo) }, enabled = codigo.isNotBlank() && !estado.ocupado,
        modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Vincular este móvil") }
}

@Composable
private fun EntrarAdulto(estado: Estado, vm: AppViewModel) {
    var email by remember { mutableStateOf("") }
    var contrasena by remember { mutableStateOf("") }
    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Correo") }, singleLine = true,
        modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
    OutlinedTextField(value = contrasena, onValueChange = { contrasena = it }, label = { Text("Contraseña") },
        singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
    Button(onClick = { vm.entrarAdulto(email, contrasena) },
        enabled = email.isNotBlank() && contrasena.isNotBlank() && !estado.ocupado,
        modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Entrar") }
}

// ---------------------------------------------------------------- hijo

@Composable
private fun PantallaHijo(estado: Estado, vm: AppViewModel) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("En tu monedero", style = MaterialTheme.typography.titleMedium)
                    Text("${estado.saldo ?: "—"} ${estado.nombreMoneda}",
                        style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Text("Tus tareas de hoy", style = MaterialTheme.typography.titleLarge) }
        if (estado.tareasHoy.isEmpty()) {
            item { Text("Hoy no tienes tareas. ¡Disfruta!", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(estado.tareasHoy, key = { "tarea-${it.id}" }) { tarea -> TareaHijo(tarea, estado, vm) }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun TareaHijo(tarea: Asignacion, estado: Estado, vm: AppViewModel) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tarea.titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("+${tarea.recompensa}", style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
            }
            when (tarea.estado) {
                "PENDIENTE" -> {
                    tarea.comentario?.let {
                        Text("Te la han devuelto: «$it»", color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = { vm.entregar(tarea) }, enabled = !estado.ocupado,
                        modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("¡Ya la he hecho!") }
                }
                "HECHA" -> Text("Entregada. Esperando a que la revisen.")
                "APROBADA" -> Text("¡Aprobada! Ya tienes tus ${estado.nombreMoneda}.",
                    color = MaterialTheme.colorScheme.primary)
                else -> Text("Ya no se puede hacer.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ---------------------------------------------------------------- adulto

@Composable
private fun PantallaAdulto(estado: Estado, vm: AppViewModel) {
    var rechazando by remember { mutableStateOf<Asignacion?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Monederos", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp)) }
        // Las claves llevan prefijo: un monedero y una tarea pueden tener el mismo id.
        items(estado.monederos, key = { "cuenta-${it.id}" }) { cuenta ->
            Row(Modifier.fillMaxWidth()) {
                Text(estado.hijos[cuenta.titularId] ?: cuenta.nombre, Modifier.weight(1f))
                Text("${cuenta.saldo} ${estado.nombreMoneda}", fontWeight = FontWeight.Bold)
            }
        }
        item { Text("Tareas por revisar", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp)) }
        if (estado.porRevisar.isEmpty()) {
            item { Text("No hay tareas entregadas pendientes.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(estado.porRevisar, key = { "tarea-${it.id}" }) { tarea ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tarea.titulo, style = MaterialTheme.typography.titleMedium)
                    Text("${estado.hijos[tarea.hijoId] ?: "Hijo"} · ${tarea.fecha} · ${tarea.recompensa} ${estado.nombreMoneda}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.aprobar(tarea) }, enabled = !estado.ocupado, modifier = Modifier.weight(1f)) {
                            Text("Aprobar")
                        }
                        OutlinedButton(onClick = { rechazando = tarea }, enabled = !estado.ocupado,
                            modifier = Modifier.weight(1f)) { Text("Devolver") }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    rechazando?.let { tarea -> DialogoRechazo(tarea, onCancelar = { rechazando = null }) { motivo ->
        vm.rechazar(tarea, motivo); rechazando = null
    } }
}

@Composable
private fun DialogoRechazo(tarea: Asignacion, onCancelar: () -> Unit, onDevolver: (String) -> Unit) {
    var motivo by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Devolver «${tarea.titulo}»") },
        text = {
            Column {
                Text("Explica qué falta para que la repita.")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = motivo, onValueChange = { motivo = it.take(280) }, label = { Text("Motivo") })
            }
        },
        confirmButton = { TextButton(onClick = { onDevolver(motivo.trim()) }, enabled = motivo.isNotBlank()) { Text("Devolver") } },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}
