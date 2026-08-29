package ir.iranajavidan.nader.vpn

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class NaderViewModel : ViewModel() {
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected
    fun toggleLocalState() { _connected.value = !_connected.value }
}
