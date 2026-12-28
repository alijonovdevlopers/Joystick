package uz.alijonov.joystick.tv.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import uz.alijonov.joystick.shared.DpadDirection
import uz.alijonov.joystick.shared.GamepadButton
import uz.alijonov.joystick.shared.GamepadState

class JoystickAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var previousState = GamepadState()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        TvInputBridgeState.setAccessibilityEnabled(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        mainHandler.removeCallbacksAndMessages(null)
        TvInputBridgeState.setAccessibilityEnabled(false)
        super.onDestroy()
    }

    private fun handleState(next: GamepadState) {
        val prev = previousState
        previousState = next

        // Rising edges for PlayStation buttons
        if (justPressed(prev, next, GamepadButton.PS_HOME)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
        if (justPressed(prev, next, GamepadButton.CIRCLE)) {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
        if (justPressed(prev, next, GamepadButton.START)) {
            performGlobalAction(GLOBAL_ACTION_RECENTS)
        }
        if (justPressed(prev, next, GamepadButton.CROSS)) {
            performSelectOrClick()
        }

        // Rising edges for D-pad
        if (justPressedDpad(prev, next, DpadDirection.UP)) {
            performDpadAction(DpadDirection.UP)
        }
        if (justPressedDpad(prev, next, DpadDirection.DOWN)) {
            performDpadAction(DpadDirection.DOWN)
        }
        if (justPressedDpad(prev, next, DpadDirection.LEFT)) {
            performDpadAction(DpadDirection.LEFT)
        }
        if (justPressedDpad(prev, next, DpadDirection.RIGHT)) {
            performDpadAction(DpadDirection.RIGHT)
        }
    }

    private fun performSelectOrClick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (performGlobalAction(GLOBAL_ACTION_DPAD_CENTER)) return
        }
        val focused = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
            ?: rootInActiveWindow
        focused?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun performDpadAction(direction: DpadDirection) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val action = when (direction) {
                DpadDirection.UP -> GLOBAL_ACTION_DPAD_UP
                DpadDirection.DOWN -> GLOBAL_ACTION_DPAD_DOWN
                DpadDirection.LEFT -> GLOBAL_ACTION_DPAD_LEFT
                DpadDirection.RIGHT -> GLOBAL_ACTION_DPAD_RIGHT
            }
            if (performGlobalAction(action)) return
        }

        // Fallback gesture for Android 9-12 TVs
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val cy = dm.heightPixels / 2f
        val step = 180f
        val path = Path().apply {
            moveTo(cx, cy)
            when (direction) {
                DpadDirection.UP -> lineTo(cx, cy + step)
                DpadDirection.DOWN -> lineTo(cx, cy - step)
                DpadDirection.LEFT -> lineTo(cx + step, cy)
                DpadDirection.RIGHT -> lineTo(cx - step, cy)
            }
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun justPressed(prev: GamepadState, next: GamepadState, button: GamepadButton): Boolean {
        return !prev.isPressed(button) && next.isPressed(button)
    }

    private fun justPressedDpad(prev: GamepadState, next: GamepadState, dir: DpadDirection): Boolean {
        return !prev.isDpadPressed(dir) && next.isDpadPressed(dir)
    }

    companion object {
        @Volatile
        private var instance: JoystickAccessibilityService? = null

        fun dispatchGamepadState(state: GamepadState) {
            val service = instance ?: return
            service.mainHandler.post {
                service.handleState(state)
            }
        }
    }
}
