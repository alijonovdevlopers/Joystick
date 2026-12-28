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
import kotlin.math.abs

class JoystickAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var previousState = GamepadState()
    private var activeNavDirection: DpadDirection? = null
    private var lastRightStickSwipeMs = 0L

    private val repeatNavRunnable = object : Runnable {
        override fun run() {
            val dir = activeNavDirection ?: return
            performDpadAction(dir)
            mainHandler.postDelayed(this, REPEAT_INTERVAL_MS)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        TvInputBridgeState.setAccessibilityEnabled(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() {
        stopRepeatNavigation()
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        stopRepeatNavigation()
        mainHandler.removeCallbacksAndMessages(null)
        TvInputBridgeState.setAccessibilityEnabled(false)
        super.onDestroy()
    }

    private fun handleReset() {
        previousState = GamepadState()
        stopRepeatNavigation()
    }

    private fun handleState(next: GamepadState) {
        val prev = previousState
        previousState = next

        // Core PlayStation face & system buttons
        if (justPressed(prev, next, GamepadButton.PS_HOME)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
        if (justPressed(prev, next, GamepadButton.CIRCLE) || justPressed(prev, next, GamepadButton.R3)) {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
        if (justPressed(prev, next, GamepadButton.START)) {
            performGlobalAction(GLOBAL_ACTION_RECENTS)
        }
        if (justPressed(prev, next, GamepadButton.SELECT)) {
            performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        }
        if (justPressed(prev, next, GamepadButton.CROSS) || justPressed(prev, next, GamepadButton.L3)) {
            performSelectOrClick()
        }
        if (justPressed(prev, next, GamepadButton.TRIANGLE)) {
            performLongClickFocused()
        }
        if (justPressed(prev, next, GamepadButton.SQUARE)) {
            performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
        }

        // Shoulder & trigger buttons: L1/R1 quick step, L2/R2 scroll up/down
        if (justPressed(prev, next, GamepadButton.L1)) {
            performDpadAction(DpadDirection.LEFT)
            performDpadAction(DpadDirection.LEFT)
        }
        if (justPressed(prev, next, GamepadButton.R1)) {
            performDpadAction(DpadDirection.RIGHT)
            performDpadAction(DpadDirection.RIGHT)
        }
        if (justPressed(prev, next, GamepadButton.L2)) {
            performScroll(forward = false)
        }
        if (justPressed(prev, next, GamepadButton.R2)) {
            performScroll(forward = true)
        }

        // Combined D-pad + Left Analog Stick navigation with hold-to-repeat
        val targetNav = resolvePrimaryDirection(next)
        if (targetNav != activeNavDirection) {
            stopRepeatNavigation()
            activeNavDirection = targetNav
            if (targetNav != null) {
                performDpadAction(targetNav)
                mainHandler.postDelayed(repeatNavRunnable, REPEAT_INITIAL_DELAY_MS)
            }
        }

        // Right Analog Stick -> smooth directional swipe/scroll with cooldown
        val rightDir = stickToDirection(next.rightX.toInt(), next.rightY.toInt(), STICK_DEADZONE)
        if (rightDir != null) {
            val now = System.currentTimeMillis()
            if (now - lastRightStickSwipeMs >= RIGHT_STICK_SWIPE_COOLDOWN_MS) {
                lastRightStickSwipeMs = now
                performSwipeGesture(rightDir, distancePx = 280f, durationMs = 90L)
            }
        }
    }

    private fun resolvePrimaryDirection(state: GamepadState): DpadDirection? {
        return when {
            state.isDpadPressed(DpadDirection.UP) -> DpadDirection.UP
            state.isDpadPressed(DpadDirection.DOWN) -> DpadDirection.DOWN
            state.isDpadPressed(DpadDirection.LEFT) -> DpadDirection.LEFT
            state.isDpadPressed(DpadDirection.RIGHT) -> DpadDirection.RIGHT
            else -> stickToDirection(state.leftX.toInt(), state.leftY.toInt(), STICK_DEADZONE)
        }
    }

    private fun stickToDirection(x: Int, y: Int, deadzone: Int): DpadDirection? {
        val ax = abs(x)
        val ay = abs(y)
        if (ax < deadzone && ay < deadzone) return null
        return if (ax >= ay) {
            if (x > 0) DpadDirection.RIGHT else DpadDirection.LEFT
        } else {
            if (y > 0) DpadDirection.DOWN else DpadDirection.UP
        }
    }

    private fun stopRepeatNavigation() {
        activeNavDirection = null
        mainHandler.removeCallbacks(repeatNavRunnable)
    }

    private fun performSelectOrClick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (performGlobalAction(GLOBAL_ACTION_DPAD_CENTER)) return
        }
        val focused = findFocusedOrRoot()
        focused?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun performLongClickFocused() {
        val focused = findFocusedOrRoot()
        focused?.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
    }

    private fun performScroll(forward: Boolean) {
        val root = rootInActiveWindow
        val scrollable = findScrollableNode(root)
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        if (scrollable != null && scrollable.performAction(action)) return
        performSwipeGesture(
            direction = if (forward) DpadDirection.DOWN else DpadDirection.UP,
            distancePx = 320f,
            durationMs = 100L
        )
    }

    private fun findFocusedOrRoot(): AccessibilityNodeInfo? {
        return findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
            ?: rootInActiveWindow
    }

    private fun findScrollableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = findScrollableNode(node.getChild(i))
            if (found != null) return found
        }
        return null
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
        performSwipeGesture(direction, distancePx = 180f, durationMs = 60L)
    }

    private fun performSwipeGesture(direction: DpadDirection, distancePx: Float, durationMs: Long) {
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val cy = dm.heightPixels / 2f
        val path = Path().apply {
            moveTo(cx, cy)
            when (direction) {
                DpadDirection.UP -> lineTo(cx, cy + distancePx)
                DpadDirection.DOWN -> lineTo(cx, cy - distancePx)
                DpadDirection.LEFT -> lineTo(cx + distancePx, cy)
                DpadDirection.RIGHT -> lineTo(cx - distancePx, cy)
            }
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun justPressed(prev: GamepadState, next: GamepadState, button: GamepadButton): Boolean {
        return !prev.isPressed(button) && next.isPressed(button)
    }

    companion object {
        private const val STICK_DEADZONE = 45
        private const val REPEAT_INITIAL_DELAY_MS = 260L
        private const val REPEAT_INTERVAL_MS = 140L
        private const val RIGHT_STICK_SWIPE_COOLDOWN_MS = 240L

        @Volatile
        private var instance: JoystickAccessibilityService? = null

        fun dispatchGamepadState(state: GamepadState) {
            val service = instance ?: return
            service.mainHandler.post {
                service.handleState(state)
            }
        }

        fun resetState() {
            val service = instance ?: return
            service.mainHandler.post {
                service.handleReset()
            }
        }
    }
}
