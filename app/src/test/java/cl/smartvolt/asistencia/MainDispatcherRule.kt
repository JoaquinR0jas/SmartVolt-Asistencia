package cl.smartvolt.asistencia

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

// Reemplaza el dispatcher Main de Android para poder probar viewModelScope en JVM.
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val despachador: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {

    override fun starting(description: Description) {
        Dispatchers.setMain(despachador)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
