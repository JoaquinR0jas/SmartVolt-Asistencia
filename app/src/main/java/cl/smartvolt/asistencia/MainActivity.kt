package cl.smartvolt.asistencia

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.sync.ProgramadorSync
import cl.smartvolt.asistencia.ui.navigation.AppNavHost
import cl.smartvolt.asistencia.ui.theme.SmartVoltAsistenciaTheme

// Punto de entrada de la app Android
class MainActivity : ComponentActivity() {
    // Prepara la ventana y carga la interfaz
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Prepara la URL configurable del servidor y la caché Room.
        Contenedor.iniciar(applicationContext)

        // Al abrir la app se programa una sincronizacion inicial. El worker
        // exige red y envia primero los usuarios saneados; si no hay red o
        // servidor, la app sigue funcionando con Room.
        ProgramadorSync.encolar(applicationContext)

        // acá arranca todo, el tema envuelve la navegación completa
        setContent {
            SmartVoltAsistenciaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavHost()
                }
            }
        }
    }
}
