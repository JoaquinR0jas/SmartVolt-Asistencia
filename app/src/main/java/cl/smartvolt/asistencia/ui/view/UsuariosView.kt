package cl.smartvolt.asistencia.ui.view

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.ui.components.AvisoCache
import cl.smartvolt.asistencia.ui.components.MensajeError
import cl.smartvolt.asistencia.ui.components.SectionLabel
import cl.smartvolt.asistencia.ui.components.SmartVoltTopBar
import cl.smartvolt.asistencia.ui.components.StatusPill
import cl.smartvolt.asistencia.ui.components.StatusTone
import cl.smartvolt.asistencia.util.Sesion
import cl.smartvolt.asistencia.viewmodel.UsuariosViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
// Pantalla del administrador para crear y desactivar usuarios.
fun UsuariosView(
    onVolver: () -> Unit,
    soloLectura: Boolean = false,
    viewModel: UsuariosViewModel = viewModel()
) {
    val estado by viewModel.uiState.collectAsState()
    var restablecerUsuario by remember { mutableStateOf<Usuario?>(null) }

    // Nombre del capataz a partir de su id, para mostrarlo en la lista.
    // Si el id no está en la lista (por ejemplo, un capataz desactivado), se
    // muestra el id para no dejar el campo vacío.
    fun nombreCapataz(id: String?): String {
        if (id.isNullOrBlank()) return "Sin capataz"
        return estado.usuarios.firstOrNull { it.id == id }?.nombre ?: id
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            ) {
                // ENCABEZADO
                SmartVoltTopBar(
                    title = "Usuarios",
                    subtitle = if (soloLectura) {
                        "Consulta de usuarios (solo lectura)"
                    } else {
                        "Obreros, capataces y supervisores de la faena"
                    },
                    onBack = onVolver,
                    trailing = {
                        IconButton(onClick = viewModel::cargar) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Actualizar usuarios"
                            )
                        }
                    }
                )

                if (estado.cargando) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                estado.error?.let { mensaje ->
                    Spacer(Modifier.height(10.dp))
                    MensajeError(mensaje = mensaje, onReintentar = viewModel::cargar)
                }
                AvisoCache(visible = estado.deCache)
                estado.mensaje?.let { mensaje ->
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = if (estado.mensajeEsError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Text(
                            text = mensaje,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                // FILTRO POR ROL
                SectionLabel(text = "Filtrar por rol")
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FiltroRol(
                        etiqueta = "Todos",
                        seleccionado = estado.filtroRol == null,
                        onClick = { viewModel.filtrarPorRol(null) }
                    )
                    FiltroRol(
                        etiqueta = "Admin",
                        seleccionado = estado.filtroRol == Rol.ADMIN,
                        onClick = { viewModel.filtrarPorRol(Rol.ADMIN) }
                    )
                    FiltroRol(
                        etiqueta = "Capataz",
                        seleccionado = estado.filtroRol == Rol.CAPATAZ,
                        onClick = { viewModel.filtrarPorRol(Rol.CAPATAZ) }
                    )
                    FiltroRol(
                        etiqueta = "Supervisor",
                        seleccionado = estado.filtroRol == Rol.SUPERVISOR,
                        onClick = { viewModel.filtrarPorRol(Rol.SUPERVISOR) }
                    )
                    FiltroRol(
                        etiqueta = "Obrero",
                        seleccionado = estado.filtroRol == Rol.OBRERO,
                        onClick = { viewModel.filtrarPorRol(Rol.OBRERO) }
                    )
                }

                Spacer(Modifier.height(14.dp))
                SectionLabel(text = "Usuarios (${estado.visibles.size})")
                Spacer(Modifier.height(8.dp))
                if (estado.visibles.isEmpty()) {
                    Text(
                        text = "No hay usuarios para este filtro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    estado.visibles.forEach { usuario ->
                        // El botón de baja no aparece para la propia cuenta del
                        // administrador; el ViewModel igual bloquea la acción.
                        val esPropia = usuario.id == Sesion.usuario?.id
                        TarjetaUsuario(
                            usuario = usuario,
                            capataz = nombreCapataz(usuario.capatazId),
                            puedeDesactivar = !soloLectura && !esPropia,
                            puedeRestablecer = !soloLectura,
                            onDesactivar = { viewModel.desactivar(usuario.id) },
                            onRestablecer = { restablecerUsuario = usuario }
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
                // FORMULARIO DE CREACIÓN (solo el administrador)
                if (!soloLectura) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.PersonAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Nuevo usuario",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = estado.nombre,
                            onValueChange = viewModel::actualizarNombre,
                            label = { Text("Nombre completo") },
                            isError = estado.errorNombre.isNotEmpty(),
                            supportingText = {
                                if (estado.errorNombre.isNotEmpty()) Text(estado.errorNombre)
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = estado.correo,
                            onValueChange = viewModel::actualizarCorreo,
                            label = { Text("Correo") },
                            isError = estado.errorCorreo.isNotEmpty(),
                            supportingText = {
                                if (estado.errorCorreo.isNotEmpty()) Text(estado.errorCorreo)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = estado.clave,
                            onValueChange = viewModel::actualizarClave,
                            label = { Text("Clave inicial") },
                            isError = estado.errorClave.isNotEmpty(),
                            supportingText = {
                                if (estado.errorClave.isNotEmpty()) Text(estado.errorClave)
                            },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(14.dp))
                        SectionLabel(text = "Rol")
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FiltroRol(
                                etiqueta = "Obrero",
                                seleccionado = estado.rol == Rol.OBRERO,
                                onClick = { viewModel.seleccionarRol(Rol.OBRERO) }
                            )
                            FiltroRol(
                                etiqueta = "Capataz",
                                seleccionado = estado.rol == Rol.CAPATAZ,
                                onClick = { viewModel.seleccionarRol(Rol.CAPATAZ) }
                            )
                            FiltroRol(
                                etiqueta = "Supervisor",
                                seleccionado = estado.rol == Rol.SUPERVISOR,
                                onClick = { viewModel.seleccionarRol(Rol.SUPERVISOR) }
                            )
                        }

                        if (estado.rol == Rol.OBRERO) {
                            Spacer(Modifier.height(14.dp))
                            SectionLabel(text = "Capataz asignado")
                            Spacer(Modifier.height(6.dp))
                            if (estado.capataces.isEmpty()) {
                                Text(
                                    text = "Primero crea un capataz para asignarlo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    estado.capataces.forEach { capataz ->
                                        FiltroRol(
                                            etiqueta = capataz.nombre,
                                            seleccionado = estado.capatazId == capataz.id,
                                            onClick = { viewModel.seleccionarCapataz(capataz.id) }
                                        )
                                    }
                                }
                            }
                            if (estado.errorCapataz.isNotEmpty()) {
                                Text(
                                    text = estado.errorCapataz,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = viewModel::crear,
                            enabled = !estado.guardando,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (estado.guardando) "Creando..." else "Crear usuario")
                        }
                    }
                }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    restablecerUsuario?.let { usuario ->
        var clave by remember(usuario.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { restablecerUsuario = null },
            title = { Text("Restablecer clave") },
            text = {
                Column {
                    Text(
                        text = "Asigna una clave temporal a ${usuario.nombre}. " +
                            "La clave se guarda como hash en este teléfono.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = clave,
                        onValueChange = { clave = it },
                        label = { Text("Clave temporal") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.restablecerClave(usuario.id, clave)
                        restablecerUsuario = null
                    },
                    enabled = clave.length >= 6
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { restablecerUsuario = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
// Tarjeta con los datos de un usuario y la acción de baja lógica.
private fun TarjetaUsuario(
    usuario: Usuario,
    capataz: String,
    puedeDesactivar: Boolean,
    puedeRestablecer: Boolean,
    onDesactivar: () -> Unit,
    onRestablecer: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Badge,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(usuario.nombre, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = usuario.correo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = if (usuario.activo) "Activo" else "Inactivo",
                    tone = if (usuario.activo) StatusTone.OK else StatusTone.NEUTRAL
                )
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Rol: ${usuario.rol.etiqueta}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (usuario.rol == Rol.OBRERO) {
                Text(
                    text = "Capataz: $capataz",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (usuario.activo && puedeDesactivar) {
                Spacer(Modifier.height(8.dp))
                Row {
                    OutlinedButton(onClick = onDesactivar) {
                        Text("Desactivar")
                    }
                    if (puedeRestablecer) {
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = onRestablecer) {
                            Icon(Icons.Outlined.Key, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Restablecer clave")
                        }
                    }
                }
            } else if (puedeRestablecer) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onRestablecer) {
                    Icon(Icons.Outlined.Key, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Restablecer clave")
                }
            }
        }
    }
}

@Composable
// Chip reutilizable para filtrar la lista por rol; se marca el elegido.
private fun FiltroRol(
    etiqueta: String,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = seleccionado,
        onClick = onClick,
        label = { Text(etiqueta) }
    )
}
