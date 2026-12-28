package uz.alijonov.joystick.tv.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uz.alijonov.joystick.shared.GamepadState

data class TvReceiverStatus(
    val isListening: Boolean = false,
    val isMdnsRegistered: Boolean = false,
    val connectedClientIp: String? = null,
    val lastPacketTimeMs: Long = 0L,
    val packetsReceived: Long = 0L
)

object TvInputBridgeState {
    private val _gamepadState = MutableStateFlow(GamepadState())
    val gamepadState: StateFlow<GamepadState> = _gamepadState.asStateFlow()

    private val _receiverStatus = MutableStateFlow(TvReceiverStatus())
    val receiverStatus: StateFlow<TvReceiverStatus> = _receiverStatus.asStateFlow()

    private val _accessibilityEnabled = MutableStateFlow(false)
    val accessibilityEnabled: StateFlow<Boolean> = _accessibilityEnabled.asStateFlow()

    fun updateGamepadState(state: GamepadState) {
        _gamepadState.value = state
    }

    fun updateReceiverStatus(transform: (TvReceiverStatus) -> TvReceiverStatus) {
        _receiverStatus.value = transform(_receiverStatus.value)
    }

    fun setAccessibilityEnabled(enabled: Boolean) {
        _accessibilityEnabled.value = enabled
    }
}
