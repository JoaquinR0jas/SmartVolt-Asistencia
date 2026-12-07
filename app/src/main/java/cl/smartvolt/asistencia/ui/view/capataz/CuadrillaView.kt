package cl.smartvolt.asistencia.ui.view.capataz

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.ui.components.AvisoCache
import cl.smartvolt.asistencia.ui.components.MensajeError
import cl.smartvolt.asistencia.ui.components.SectionLabel
import cl.smartvolt.asistencia.ui.components.SmartVoltTopBar
import cl.smartvolt.asistencia.ui.components.StatusPill
import cl.smartvolt.asistencia.ui.components.StatusTone
import cl.smartvolt.asistencia.util.Fechas.fechaHora
import cl.smartvolt.asistencia.viewmodel.capataz.CuadrillaViewModel

@Composable
// Pantalla del capataz con los obreros que tiene asignados.
fun CuadrillaView(
    usuario: Usuario,
    onVolver: () -> Unit,
    viewModel: CuadrillaViewModel = viewModel()
) {
    val estado by viewModel.uiState.collectAsState()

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
                    .widthIn(max = 540.dp)
            ) {
                // ENCABEZADO
                SmartVoltTopBar(
                    title = "Mi cuadrilla",
                    subtitle = "${usuario.nombre} - Faena ${usuario.faenaId}",
                    onBack = onVolver,
                    trailing = {
                        IconButton(onClick = viewModel::cargar) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Actualizar cuadrilla"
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

                Spacer(Modifier.height(16.dp))
                SectionLabel(text = "Obreros asignados (${estado.obreros.size})")
                Spacer(Modifier.height(8.dp))

                if (!estado.cargando && estado.error == null && estado.obreros.isEmpty()) {
                    Text(
                        text = "Todavía no tienes obreros asignados. Aparecerán aquí " +
                            "cuando el administrador cree obreros para tu cuadrilla.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                estado.obreros.forEach { obrero ->
                    TarjetaObrero(
                        obrero = obrero,
                        ultimaMarca = estado.ultimasMarcas[obrero.id]
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
// Tarjeta de un obrero con su estado y su última marca si existe.
private fun TarjetaObrero(obrero: Usuario, ultimaMarca: Long?) {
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
                    Text(obrero.nombre, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = obrero.correo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = if (obrero.activo) "Activo" else "Inactivo",
                    tone = if (obrero.activo) StatusTone.OK else StatusTone.NEUTRAL
                )
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "ID: ${obrero.id}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = ultimaMarca?.let { "Última marca: ${fechaHora(it)}" }
                    ?: "Sin marcas registradas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
