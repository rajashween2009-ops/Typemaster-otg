package com.example.utils

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class KeyboardConnectionState(
    val isConnected: Boolean = false,
    val deviceName: String? = null,
)

/**
 * Monitors USB OTG and Bluetooth physical keyboards via Android InputManager.
 */
class HardwareKeyboardMonitor(context: Context) {
    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
    private val handler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(detectCurrent())
    val state: StateFlow<KeyboardConnectionState> = _state.asStateFlow()

    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refresh()
        override fun onInputDeviceRemoved(deviceId: Int) = refresh()
        override fun onInputDeviceChanged(deviceId: Int) = refresh()
    }

    fun start() {
        inputManager.registerInputDeviceListener(listener, handler)
        refresh()
    }

    fun stop() {
        runCatching { inputManager.unregisterInputDeviceListener(listener) }
    }

    fun refresh() {
        _state.value = detectCurrent()
    }

    private fun detectCurrent(): KeyboardConnectionState {
        val ids = InputDevice.getDeviceIds()
        for (id in ids) {
            val device = InputDevice.getDevice(id) ?: continue
            if (device.isVirtual) continue
            val isExternal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                device.isExternal
            } else {
                true
            }
            val hasFullKeyboard = device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            val hasKeyboardSource = (device.sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
            if (hasFullKeyboard && (isExternal || hasKeyboardSource)) {
                return KeyboardConnectionState(
                    isConnected = true,
                    deviceName = device.name.ifBlank { "External Keyboard" },
                )
            }
        }
        return KeyboardConnectionState(isConnected = false, deviceName = null)
    }
}
