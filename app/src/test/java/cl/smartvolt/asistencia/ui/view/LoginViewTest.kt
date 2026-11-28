package cl.smartvolt.asistencia.ui.view

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import cl.smartvolt.asistencia.datos.AuthRepository
import cl.smartvolt.asistencia.ui.theme.SmartVoltAsistenciaTheme
import cl.smartvolt.asistencia.viewmodel.LoginViewModel
import io.mockk.mockk
import io.mockk.verify
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Prueba de componente de la pantalla de login ejecutada con Robolectric.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LoginViewTest {

    @get:Rule
    val reglaCompose = createComposeRule()

    @Test
    fun `el correo invalido muestra el mensaje de validacion`() {
        val auth = mockk<AuthRepository>()
        val viewModel = LoginViewModel(auth)

        reglaCompose.setContent {
            SmartVoltAsistenciaTheme {
                LoginView(
                    onSesionIniciada = {},
                    loginViewModel = viewModel
                )
            }
        }

        reglaCompose.onNodeWithTag("login_correo").performTextInput("correo-sin-arroba")
        reglaCompose.onNodeWithTag("login_contrasena").performTextInput("demo1234")
        reglaCompose.onNodeWithTag("login_boton").performScrollTo().performClick()

        reglaCompose.onNodeWithText("El correo no tiene un formato válido.")
            .assertIsDisplayed()
        verify(exactly = 0) { auth.autenticar(any(), any()) }
    }
}
