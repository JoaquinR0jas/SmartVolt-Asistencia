package cl.smartvolt.asistencia.ui.view.comun

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.smartvolt.asistencia.datos.api.ApiCliente
import cl.smartvolt.asistencia.datos.api.mensajeDeRed
import cl.smartvolt.asistencia.ui.components.SmartVoltMark
import cl.smartvolt.asistencia.util.Servidor
import cl.smartvolt.asistencia.viewmodel.comun.LoginViewModel
import kotlinx.coroutines.launch

@Composable
// Pantalla de acceso: correo, clave, mensaje de error y botón.
fun LoginView(
    onSesionIniciada: () -> Unit,
    onCrearCuenta: () -> Unit = {},
    onRecuperar: () -> Unit = {},
    loginViewModel: LoginViewModel = viewModel()
) {
    // Estado del formulario
    val estado by loginViewModel.uiState.collectAsState()
    var mostrarServidor by remember { mutableStateOf(false) }
    var servidorActual by remember { mutableStateOf(Servidor.baseUrl()) }

    // La navegación avanza cuando el login local valida las credenciales.
    LaunchedEffect(estado.sesionIniciada) {
        if (estado.sesionIniciada) onSesionIniciada()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // LOGO Y ENCABEZADO
                SmartVoltMark(size = 62.dp)
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Inicia sesión",
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Identifícate para registrar tu asistencia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))

                // CAMPOS
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        // CORREO
                        OutlinedTextField(
                            value = estado.correo,
                            onValueChange = loginViewModel::actualizarCorreo,
                            label = { Text("Correo electrónico") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Email, contentDescription = null)
                            },
                            trailingIcon = {
                                if (estado.errorCorreo.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = "Error en el correo",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            },
                            isError = estado.errorCorreo.isNotEmpty(),
                            supportingText = {
                                if (estado.errorCorreo.isNotEmpty()) Text(estado.errorCorreo)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_correo")
                        )
                        Spacer(Modifier.height(12.dp))
                        // CONTRASEÑA
                        OutlinedTextField(
                            value = estado.contrasena,
                            onValueChange = loginViewModel::actualizarContrasena,
                            label = { Text("Contraseña") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Lock, contentDescription = null)
                            },
                            isError = estado.errorContrasena.isNotEmpty(),
                            supportingText = {
                                if (estado.errorContrasena.isNotEmpty()) Text(estado.errorContrasena)
                            },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_contrasena")
                        )
                    }
                }

                // CUENTAS LOCALES DE DEMOSTRACIÓN
                Spacer(Modifier.height(14.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Cuentas de demostración",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        CuentaDemo(
                            etiqueta = "Administrador",
                            correo = "joaq.rojasl@duocuc.cl",
                            onClick = {
                                loginViewModel.usarCuenta(
                                    "joaq.rojasl@duocuc.cl",
                                    "admin1234"
                                )
                            }
                        )
                        CuentaDemo(
                            etiqueta = "Capataz",
                            correo = "capataz@smartvolt.cl",
                            onClick = {
                                loginViewModel.usarCuenta("capataz@smartvolt.cl", "demo1234")
                            }
                        )
                        CuentaDemo(
                            etiqueta = "Obrero",
                            correo = "obrero@smartvolt.cl",
                            onClick = {
                                loginViewModel.usarCuenta("obrero@smartvolt.cl", "demo1234")
                            }
                        )
                        Text(
                            text = "Toca una cuenta para completar el formulario. " +
                                "Todo se valida en este teléfono, sin servidor.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }

                // MENSAJE DE ERROR O BIENVENIDA
                AnimatedVisibility(
                    visible = estado.mensaje.isNotEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (estado.mensajeEsError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (estado.mensajeEsError) {
                                    Icons.Outlined.ErrorOutline
                                } else {
                                    Icons.Outlined.CheckCircle
                                },
                                contentDescription = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(estado.mensaje, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                // BOTÓN DE INGRESO
                Button(
                    onClick = { loginViewModel.ingresar() },
                    enabled = !estado.cargando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("login_boton")
                ) {
                    if (estado.cargando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Ingresando...", style = MaterialTheme.typography.titleMedium)
                    } else {
                        Icon(Icons.Outlined.Lock, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Iniciar sesión", style = MaterialTheme.typography.titleMedium)
                    }
                }

                // ENLACES DE REGISTRO Y RECUPERACIÓN
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = onCrearCuenta,
                        modifier = Modifier.testTag("login_crear_cuenta")
                    ) {
                        Text("Crear cuenta")
                    }
                    TextButton(
                        onClick = onRecuperar,
                        modifier = Modifier.testTag("login_recuperar")
                    ) {
                        Text("Olvidé mi contraseña")
                    }
                }

                // SERVIDOR CONFIGURABLE
                TextButton(onClick = { mostrarServidor = true }) {
                    Icon(Icons.Outlined.Dns, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Servidor: " +
                            servidorActual.ifBlank { "sin configurar (modo local)" }
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (mostrarServidor) {
        DialogoServidor(
            onCerrar = { mostrarServidor = false },
            onGuardado = { servidorActual = it }
        )
    }
}

@Composable
// Fila de una cuenta local de demostración; al tocarla completa el formulario.
private fun CuentaDemo(
    etiqueta: String,
    correo: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = etiqueta,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                // No se muestra la clave en pantalla; el toque completa el
                // formulario con la cuenta local de demostración.
                text = "$correo · toca para usar esta cuenta",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
// Diálogo para editar, probar y guardar la URL del backend SmartVolt.
private fun DialogoServidor(
    onCerrar: () -> Unit,
    onGuardado: (String) -> Unit
) {
    var url by remember { mutableStateOf(Servidor.baseUrl()) }
    var probando by remember { mutableStateOf(false) }
    var resultado by remember { mutableStateOf("") }
    var esError by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()

    // Prueba la URL validada antes de consultar el servidor.
    fun probarConexion() {
        if (probando) return
        if (url.isBlank()) {
            resultado = "Sin servidor configurado. La app seguirá en modo local."
            esError = false
            return
        }
        val error = Servidor.validar(url)
        if (error != null) {
            resultado = error
            esError = true
            return
        }
        probando = true
        resultado = ""
        alcance.launch {
            try {
                val salud = ApiCliente.crear(url, reescribirServidor = false).salud()
                resultado = "Conexión OK (${salud.status})."
                esError = false
            } catch (error: Exception) {
                resultado = mensajeDeRed(error)
                esError = true
            } finally {
                probando = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Servidor de sincronización") },
        text = {
            Column {
                Text(
                    text = "La app funciona sin servidor. Esta URL solo se usa para " +
                        "enviar marcas y solicitudes en segundo plano. Déjala vacía " +
                        "para trabajar en modo local.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        resultado = ""
                    },
                    label = { Text("URL base") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (resultado.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = resultado,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (esError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.secondary
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val error = Servidor.validar(url)
                    if (error != null) {
                        resultado = error
                        esError = true
                        return@TextButton
                    }
                    val guardada = Servidor.guardar(url)
                    onGuardado(guardada)
                    onCerrar()
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            Row {
                OutlinedButton(
                    onClick = { probarConexion() },
                    enabled = !probando
                ) {
                    Text(if (probando) "Probando..." else "Probar")
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onCerrar) { Text("Cancelar") }
            }
        }
    )
}
