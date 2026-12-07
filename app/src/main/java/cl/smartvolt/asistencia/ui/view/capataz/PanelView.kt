package cl.smartvolt.asistencia.ui.view.capataz

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.ui.components.AvisoCache
import cl.smartvolt.asistencia.ui.components.EmptyState
import cl.smartvolt.asistencia.ui.components.MensajeError
import cl.smartvolt.asistencia.ui.components.SectionLabel
import cl.smartvolt.asistencia.ui.components.SmartVoltMark
import cl.smartvolt.asistencia.ui.components.SmartVoltTopBar
import cl.smartvolt.asistencia.ui.components.StatusPill
import cl.smartvolt.asistencia.ui.components.StatusTone
import cl.smartvolt.asistencia.ui.components.statusColor
import cl.smartvolt.asistencia.ui.components.statusContainer
import cl.smartvolt.asistencia.util.Fechas.fechaHora
import cl.smartvolt.asistencia.util.Fechas.hora
import cl.smartvolt.asistencia.viewmodel.capataz.PanelUiState
import cl.smartvolt.asistencia.viewmodel.capataz.PanelViewModel

@Composable
// Panel de la faena con el estado del día
fun PanelView(
    onVolver: () -> Unit,
    viewModel: PanelViewModel = viewModel()
) {
    // Estado del panel
    val estado by viewModel.uiState.collectAsState()
    // Agrupa las marcas del dia por trabajador
    val porTrabajador = estado.marcasHoy
        .groupBy { it.workerId }
        .toList()
        .sortedBy { it.first }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    title = "Panel de faena",
                    subtitle = estado.faena.name,
                    onBack = onVolver,
                    trailing = {
                        IconButton(onClick = viewModel::cargar) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Actualizar panel"
                            )
                        }
                    }
                )

                // CARGA Y ERROR DE RED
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

                Spacer(Modifier.height(16.dp))
                // ESTADO OPERATIVO
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SmartVoltMark(size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            SectionLabel(
                                text = "Estado operativo",
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (estado.totalTrabajadores == 0) {
                                    "Sin marcas todavía"
                                } else if (estado.totalTrabajadores == 1) {
                                    "1 trabajador con marcas hoy"
                                } else {
                                    "${estado.totalTrabajadores} trabajadores con marcas hoy"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        StatusPill(
                            text = if (estado.pendientes == 0) "Al día" else "Local",
                            tone = if (estado.pendientes == 0) StatusTone.OK else StatusTone.WARNING
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // PRESENTES
                    Metrica(
                        valor = estado.presentes.toString(),
                        etiqueta = "Presentes",
                        detalle = "Entrada sin salida",
                        icon = Icons.Outlined.Groups,
                        tone = StatusTone.OK,
                        modifier = Modifier.weight(1f)
                    )
                    // CON SALIDA
                    Metrica(
                        valor = estado.conSalida.toString(),
                        etiqueta = "Con salida",
                        detalle = "Salida registrada hoy",
                        icon = Icons.AutoMirrored.Outlined.Logout,
                        tone = StatusTone.NEUTRAL,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // MARCAS
                    Metrica(
                        valor = estado.marcasHoy.size.toString(),
                        etiqueta = "Marcas",
                        detalle = "Registros del día",
                        icon = Icons.Outlined.Badge,
                        tone = StatusTone.WARNING,
                        modifier = Modifier.weight(1f)
                    )
                    // GUARDADAS
                    Metrica(
                        valor = (estado.marcasHoy.size - estado.pendientes).coerceAtLeast(0).toString(),
                        etiqueta = "Sincronizadas",
                        detalle = "Confirmadas por el servidor",
                        icon = Icons.Outlined.PersonSearch,
                        tone = StatusTone.OK,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(18.dp))
                SectionLabel(text = "Detalle por trabajador")
                Spacer(Modifier.height(8.dp))

                // ESTADO VACIO
                AnimatedVisibility(
                    visible = porTrabajador.isEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    EmptyState(
                        icon = Icons.Outlined.PersonSearch,
                        title = "Sin marcas en esta faena",
                        description = "Cuando el equipo registre entrada o salida, aparecerá aquí."
                    )
                }

                // LISTA DE TRABAJADORES
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    porTrabajador.forEach { (workerId, marcas) ->
                        FilaTrabajador(
                            workerId = workerId,
                            nombre = estado.nombres[workerId] ?: workerId,
                            marcas = marcas
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                // BOTON VOLVER
                OutlinedButton(
                    onClick = onVolver,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Volver")
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
// Tarjeta pequena con un numero y su etiqueta
private fun Metrica(
    valor: String,
    etiqueta: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    detalle: String? = null,
    tone: StatusTone
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = statusContainer(tone)),
        border = BorderStroke(1.dp, statusColor(tone).copy(alpha = 0.14f))
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = statusColor(tone),
                modifier = Modifier.size(23.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = valor,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = etiqueta,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            detalle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor(tone)
                )
            }
        }
    }
}

@Composable
// Resumen de las marcas de un trabajador
private fun FilaTrabajador(workerId: String, nombre: String, marcas: List<Asistencia>) {
    // Para mostrar el par más reciente usamos la última entrada y la última salida.
    val entrada = marcas.lastOrNull { it.type == Asistencia.TYPE_CHECK_IN }
    val salida = marcas.lastOrNull { it.type == Asistencia.TYPE_CHECK_OUT }
    val ultima = marcas.maxByOrNull { it.timestampMillis }
    val pendientes = marcas.count { it.syncState == Asistencia.PENDING_SYNC }

    // El estado depende de la última marca: si es entrada, la jornada sigue
    // en curso aunque antes haya habido una salida.
    val (textoEstado, tonoEstado) = when (ultima?.type) {
        Asistencia.TYPE_CHECK_IN -> "Jornada en curso" to StatusTone.OK
        Asistencia.TYPE_CHECK_OUT -> "Jornada cerrada" to StatusTone.NEUTRAL
        else -> "Sin entrada" to StatusTone.NEUTRAL
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Badge,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(nombre, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = workerId,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = textoEstado,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor(tonoEstado)
                    )
                }
                StatusPill(
                    text = if (pendientes == 0) "Sincronizada" else "$pendientes pendientes",
                    tone = if (pendientes == 0) StatusTone.OK else StatusTone.WARNING
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Marca(
                    icon = Icons.AutoMirrored.Outlined.Login,
                    etiqueta = "Entrada",
                    millis = entrada?.timestampMillis,
                    modifier = Modifier.weight(1f)
                )
                Marca(
                    icon = Icons.AutoMirrored.Outlined.Logout,
                    etiqueta = "Salida",
                    millis = salida?.timestampMillis,
                    modifier = Modifier.weight(1f)
                )
            }

            val ultima = marcas.lastOrNull()
            if (ultima != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Última marca: ${fechaHora(ultima.timestampMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
// Muestra la hora de una marca
private fun Marca(
    icon: ImageVector,
    etiqueta: String,
    millis: Long?,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Column {
            Text(
                text = etiqueta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = millis?.let { hora(it) } ?: "--:--",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
