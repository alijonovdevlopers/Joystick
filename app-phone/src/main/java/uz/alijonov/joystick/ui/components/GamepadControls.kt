package uz.alijonov.joystick.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.alijonov.joystick.data.ControlId
import uz.alijonov.joystick.data.ControlPlacement
import uz.alijonov.joystick.shared.DpadDirection
import uz.alijonov.joystick.shared.GamepadButton
import uz.alijonov.joystick.ui.theme.JoystickColors
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun EditableControlWrapper(
    controlId: ControlId,
    placement: ControlPlacement,
    containerWidthPx: Float,
    containerHeightPx: Float,
    baseWidth: Dp,
    baseHeight: Dp,
    isEditMode: Boolean,
    isSelected: Boolean,
    onSelect: (ControlId) -> Unit,
    onMove: (ControlId, Float, Float) -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnMove by rememberUpdatedState(onMove)

    val density = LocalDensity.current
    val scaledWidth = baseWidth * placement.scale
    val scaledHeight = baseHeight * placement.scale
    val widthPx = with(density) { scaledWidth.toPx() }
    val heightPx = with(density) { scaledHeight.toPx() }

    val centerX = placement.xFraction * containerWidthPx
    val centerY = placement.yFraction * containerHeightPx
    val topLeftX = (centerX - widthPx / 2f).roundToInt()
    val topLeftY = (centerY - heightPx / 2f).roundToInt()

    Box(
        modifier = Modifier
            .offset { IntOffset(topLeftX, topLeftY) }
            .size(scaledWidth, scaledHeight)
            .alpha(placement.alpha)
            .then(
                if (isEditMode) {
                    Modifier
                        .pointerInput(controlId, containerWidthPx, containerHeightPx) {
                            detectTapGestures { currentOnSelect(controlId) }
                        }
                        .pointerInput(controlId, containerWidthPx, containerHeightPx) {
                            detectDragGestures(
                                onDragStart = { currentOnSelect(controlId) }
                            ) { change, dragAmount ->
                                change.consume()
                                if (containerWidthPx > 0f && containerHeightPx > 0f) {
                                    currentOnMove(
                                        controlId,
                                        dragAmount.x / containerWidthPx,
                                        dragAmount.y / containerHeightPx
                                    )
                                }
                            }
                        }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
        if (isEditMode) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    color = if (isSelected) JoystickColors.OpticalCyan else JoystickColors.PureWhite.copy(alpha = 0.45f),
                    style = Stroke(
                        width = if (isSelected) 2.5.dp.toPx() else 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )
            }
        }
    }
}

@Composable
fun ShoulderPillButton(
    label: String,
    isPressed: Boolean,
    isEditMode: Boolean,
    onPressChanged: (Boolean) -> Unit
) {
    val currentOnPressChanged by rememberUpdatedState(onPressChanged)
    val shape = RoundedCornerShape(14.dp)
    val fillBrush = if (isPressed) {
        Brush.verticalGradient(
            listOf(
                JoystickColors.OpticalCyan.copy(alpha = 0.34f),
                JoystickColors.EmeraldGlow.copy(alpha = 0.20f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                JoystickColors.GlassTopFill,
                JoystickColors.GlassBottomFill
            )
        )
    }
    val borderBrush = if (isPressed) {
        Brush.verticalGradient(listOf(JoystickColors.OpticalCyan, JoystickColors.EmeraldGlow))
    } else {
        Brush.verticalGradient(listOf(JoystickColors.GlassSpecularTop, JoystickColors.GlassBorderSide))
    }
    val textColor = if (isPressed) JoystickColors.OpticalCyan else JoystickColors.PureWhite

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(fillBrush)
            .border(1.3.dp, borderBrush, shape)
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(label) {
                        awaitPointerEventScope {
                            val activeIds = mutableSetOf<PointerId>()
                            var wasPressed = false
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    for (change in event.changes) {
                                        if (change.pressed) {
                                            val inBounds = change.position.x in -12f..(w + 12f) &&
                                                change.position.y in -12f..(h + 12f)
                                            if (!change.previousPressed && inBounds) {
                                                activeIds.add(change.id)
                                                change.consume()
                                            } else if (change.id in activeIds) {
                                                change.consume()
                                            }
                                        } else {
                                            activeIds.remove(change.id)
                                        }
                                    }
                                    val nowPressed = activeIds.isNotEmpty()
                                    if (nowPressed != wasPressed) {
                                        wasPressed = nowPressed
                                        currentOnPressChanged(nowPressed)
                                    }
                                }
                            } finally {
                                if (wasPressed) {
                                    currentOnPressChanged(false)
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun SystemPillButton(
    label: String,
    isPsHome: Boolean = false,
    isPressed: Boolean,
    isEditMode: Boolean,
    onPressChanged: (Boolean) -> Unit
) {
    val currentOnPressChanged by rememberUpdatedState(onPressChanged)
    val shape = if (isPsHome) CircleShape else RoundedCornerShape(50)
    val fillBrush = if (isPressed) {
        Brush.verticalGradient(
            listOf(
                JoystickColors.OpticalCyan.copy(alpha = 0.38f),
                JoystickColors.EmeraldGlow.copy(alpha = 0.24f)
            )
        )
    } else if (isPsHome) {
        Brush.radialGradient(
            listOf(
                JoystickColors.OpticalCyan.copy(alpha = 0.18f),
                JoystickColors.GlassBottomFill
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                JoystickColors.GlassTopFill,
                JoystickColors.GlassBottomFill
            )
        )
    }
    val borderBrush = if (isPressed || isPsHome) {
        Brush.verticalGradient(listOf(JoystickColors.OpticalCyan, JoystickColors.EmeraldGlow.copy(alpha = 0.7f)))
    } else {
        Brush.verticalGradient(listOf(JoystickColors.GlassSpecularTop, JoystickColors.GlassBorderSide))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(fillBrush)
            .border(1.2.dp, borderBrush, shape)
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(label) {
                        awaitPointerEventScope {
                            val activeIds = mutableSetOf<PointerId>()
                            var wasPressed = false
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    for (change in event.changes) {
                                        if (change.pressed) {
                                            val inBounds = change.position.x in -10f..(w + 10f) &&
                                                change.position.y in -10f..(h + 10f)
                                            if (!change.previousPressed && inBounds) {
                                                activeIds.add(change.id)
                                                change.consume()
                                            } else if (change.id in activeIds) {
                                                change.consume()
                                            }
                                        } else {
                                            activeIds.remove(change.id)
                                        }
                                    }
                                    val nowPressed = activeIds.isNotEmpty()
                                    if (nowPressed != wasPressed) {
                                        wasPressed = nowPressed
                                        currentOnPressChanged(nowPressed)
                                    }
                                }
                            } finally {
                                if (wasPressed) {
                                    currentOnPressChanged(false)
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isPressed || isPsHome) JoystickColors.OpticalCyan else JoystickColors.PureWhite,
            fontSize = if (isPsHome) 12.sp else 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
fun PlayStationFaceButtons(
    pressedButtonsMask: Int,
    isEditMode: Boolean,
    onButtonChanged: (GamepadButton, Boolean) -> Unit
) {
    val currentOnButtonChanged by rememberUpdatedState(onButtonChanged)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            val pointerToButton = mutableMapOf<PointerId, GamepadButton>()
                            var previousButtons = emptySet<GamepadButton>()
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    for (change in event.changes) {
                                        if (change.pressed) {
                                            if (!change.previousPressed || change.id in pointerToButton) {
                                                val matched = hitTestFaceButton(change.position, w, h)
                                                if (matched != null) {
                                                    pointerToButton[change.id] = matched
                                                    change.consume()
                                                } else if (change.id in pointerToButton) {
                                                    pointerToButton.remove(change.id)
                                                }
                                            }
                                        } else {
                                            pointerToButton.remove(change.id)
                                        }
                                    }
                                    val currentButtons = pointerToButton.values.toSet()
                                    if (currentButtons != previousButtons) {
                                        for (btn in currentButtons - previousButtons) {
                                            currentOnButtonChanged(btn, true)
                                        }
                                        for (btn in previousButtons - currentButtons) {
                                            currentOnButtonChanged(btn, false)
                                        }
                                        previousButtons = currentButtons
                                    }
                                }
                            } finally {
                                for (btn in previousButtons) {
                                    currentOnButtonChanged(btn, false)
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        FaceActionButtonVisual(
            button = GamepadButton.TRIANGLE,
            isPressed = (pressedButtonsMask and GamepadButton.TRIANGLE.bitMask) != 0,
            modifier = Modifier
                .fillMaxSize(0.38f)
                .align(Alignment.TopCenter)
        )
        FaceActionButtonVisual(
            button = GamepadButton.CIRCLE,
            isPressed = (pressedButtonsMask and GamepadButton.CIRCLE.bitMask) != 0,
            modifier = Modifier
                .fillMaxSize(0.38f)
                .align(Alignment.CenterEnd)
        )
        FaceActionButtonVisual(
            button = GamepadButton.CROSS,
            isPressed = (pressedButtonsMask and GamepadButton.CROSS.bitMask) != 0,
            modifier = Modifier
                .fillMaxSize(0.38f)
                .align(Alignment.BottomCenter)
        )
        FaceActionButtonVisual(
            button = GamepadButton.SQUARE,
            isPressed = (pressedButtonsMask and GamepadButton.SQUARE.bitMask) != 0,
            modifier = Modifier
                .fillMaxSize(0.38f)
                .align(Alignment.CenterStart)
        )
    }
}

private fun hitTestFaceButton(pos: Offset, w: Float, h: Float): GamepadButton? {
    if (w <= 0f || h <= 0f) return null
    val minDim = w.coerceAtMost(h)
    val maxHitRadius = minDim * 0.36f
    val candidates = arrayOf(
        GamepadButton.TRIANGLE to Offset(w * 0.50f, h * 0.19f),
        GamepadButton.CIRCLE to Offset(w * 0.81f, h * 0.50f),
        GamepadButton.CROSS to Offset(w * 0.50f, h * 0.81f),
        GamepadButton.SQUARE to Offset(w * 0.19f, h * 0.50f)
    )
    var bestButton: GamepadButton? = null
    var bestDist = Float.MAX_VALUE
    for ((btn, center) in candidates) {
        val d = hypot(pos.x - center.x, pos.y - center.y)
        if (d < bestDist) {
            bestDist = d
            bestButton = btn
        }
    }
    return if (bestDist <= maxHitRadius) bestButton else null
}

@Composable
private fun FaceActionButtonVisual(
    button: GamepadButton,
    isPressed: Boolean,
    modifier: Modifier = Modifier
) {
    val fillBrush = if (isPressed) {
        Brush.radialGradient(
            listOf(
                JoystickColors.OpticalCyan.copy(alpha = 0.42f),
                JoystickColors.EmeraldGlow.copy(alpha = 0.22f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                JoystickColors.GlassTopFill,
                JoystickColors.GlassBottomFill
            )
        )
    }
    val ringBrush = if (isPressed) {
        Brush.verticalGradient(listOf(JoystickColors.OpticalCyan, JoystickColors.EmeraldGlow))
    } else {
        Brush.verticalGradient(listOf(JoystickColors.GlassSpecularTop, JoystickColors.GlassBorderSide))
    }
    val symbolColor = if (isPressed) JoystickColors.OpticalCyan else JoystickColors.PureWhite

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(fillBrush)
            .border(1.4.dp, ringBrush, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize(0.46f)) {
            val stroke = Stroke(
                width = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
            when (button) {
                GamepadButton.TRIANGLE -> {
                    val path = Path().apply {
                        moveTo(size.width * 0.5f, size.height * 0.1f)
                        lineTo(size.width * 0.9f, size.height * 0.88f)
                        lineTo(size.width * 0.1f, size.height * 0.88f)
                        close()
                    }
                    drawPath(path, color = symbolColor, style = stroke)
                }

                GamepadButton.CIRCLE -> {
                    drawCircle(
                        color = symbolColor,
                        radius = size.minDimension * 0.42f,
                        style = stroke
                    )
                }

                GamepadButton.CROSS -> {
                    val pad = size.minDimension * 0.14f
                    drawLine(
                        color = symbolColor,
                        start = Offset(pad, pad),
                        end = Offset(size.width - pad, size.height - pad),
                        strokeWidth = stroke.width,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = symbolColor,
                        start = Offset(size.width - pad, pad),
                        end = Offset(pad, size.height - pad),
                        strokeWidth = stroke.width,
                        cap = StrokeCap.Round
                    )
                }

                GamepadButton.SQUARE -> {
                    val pad = size.minDimension * 0.14f
                    drawRect(
                        color = symbolColor,
                        topLeft = Offset(pad, pad),
                        size = Size(
                            size.width - pad * 2f,
                            size.height - pad * 2f
                        ),
                        style = stroke
                    )
                }

                else -> Unit
            }
        }
    }
}

@Composable
fun PlayStationDpad(
    dpadMask: Int,
    isEditMode: Boolean,
    onDpadChanged: (Int) -> Unit
) {
    val currentOnDpadChanged by rememberUpdatedState(onDpadChanged)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            val activePointers = mutableMapOf<PointerId, Offset>()
                            var lastMask = 0
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    for (change in event.changes) {
                                        if (change.pressed) {
                                            val inBounds = change.position.x in -14f..(w + 14f) &&
                                                change.position.y in -14f..(h + 14f)
                                            if (!change.previousPressed && inBounds) {
                                                activePointers[change.id] = change.position
                                                change.consume()
                                            } else if (change.id in activePointers) {
                                                activePointers[change.id] = change.position
                                                change.consume()
                                            }
                                        } else {
                                            activePointers.remove(change.id)
                                        }
                                    }
                                    var combinedMask = 0
                                    for (pos in activePointers.values) {
                                        combinedMask = combinedMask or computeDpadMask(pos, w, h)
                                    }
                                    if (combinedMask != lastMask) {
                                        lastMask = combinedMask
                                        currentOnDpadChanged(combinedMask)
                                    }
                                }
                            } finally {
                                if (lastMask != 0) {
                                    currentOnDpadChanged(0)
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val armW = w * 0.34f
            val armH = h * 0.34f

            drawCircle(
                color = JoystickColors.GlassBorderSide,
                radius = size.minDimension * 0.49f,
                style = Stroke(width = 1.dp.toPx())
            )

            drawDpadArm(
                center = Offset(cx, h * 0.19f),
                w = armW,
                h = armH,
                active = (dpadMask and DpadDirection.UP.bit) != 0
            )
            drawDpadArm(
                center = Offset(cx, h * 0.81f),
                w = armW,
                h = armH,
                active = (dpadMask and DpadDirection.DOWN.bit) != 0
            )
            drawDpadArm(
                center = Offset(w * 0.19f, cy),
                w = armH,
                h = armW,
                active = (dpadMask and DpadDirection.LEFT.bit) != 0
            )
            drawDpadArm(
                center = Offset(w * 0.81f, cy),
                w = armH,
                h = armW,
                active = (dpadMask and DpadDirection.RIGHT.bit) != 0
            )

            drawCircle(
                color = if (dpadMask != 0) JoystickColors.OpticalCyan else JoystickColors.GlassSpecularTop,
                radius = size.minDimension * 0.05f,
                center = Offset(cx, cy)
            )
        }
    }
}

private fun DrawScope.drawDpadArm(
    center: Offset,
    w: Float,
    h: Float,
    active: Boolean
) {
    val topLeft = Offset(center.x - w / 2f, center.y - h / 2f)
    val corner = CornerRadius(11.dp.toPx(), 11.dp.toPx())
    val rectSize = Size(w, h)
    val fillBrush = if (active) {
        Brush.verticalGradient(
            colors = listOf(
                JoystickColors.OpticalCyan.copy(alpha = 0.40f),
                JoystickColors.EmeraldGlow.copy(alpha = 0.22f)
            ),
            startY = topLeft.y,
            endY = topLeft.y + h
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill),
            startY = topLeft.y,
            endY = topLeft.y + h
        )
    }
    drawRoundRect(
        brush = fillBrush,
        topLeft = topLeft,
        size = rectSize,
        cornerRadius = corner
    )
    drawRoundRect(
        color = if (active) JoystickColors.OpticalCyan else JoystickColors.GlassSpecularTop,
        topLeft = topLeft,
        size = rectSize,
        cornerRadius = corner,
        style = Stroke(width = 1.3.dp.toPx())
    )
}

private fun computeDpadMask(pos: Offset, width: Float, height: Float): Int {
    val dx = pos.x - width / 2f
    val dy = pos.y - height / 2f
    val dist = hypot(dx, dy)
    if (dist < width * 0.06f) return 0

    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
    if (angle < 0) angle += 360.0

    var mask = 0
    if (angle >= 202.5 && angle <= 337.5) mask = mask or DpadDirection.UP.bit
    if (angle >= 22.5 && angle <= 157.5) mask = mask or DpadDirection.DOWN.bit
    if (angle >= 112.5 && angle <= 247.5) mask = mask or DpadDirection.LEFT.bit
    if (angle <= 67.5 || angle >= 292.5) mask = mask or DpadDirection.RIGHT.bit
    return mask
}

@Composable
fun AnalogStickControl(
    label: String,
    isEditMode: Boolean,
    onAxisChanged: (Byte, Byte) -> Unit
) {
    val currentOnAxisChanged by rememberUpdatedState(onAxisChanged)
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isActive by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(label) {
                        awaitPointerEventScope {
                            var activeId: PointerId? = null
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val maxRadius = (size.width.coerceAtMost(size.height) * 0.35f).coerceAtLeast(1f)

                                    fun updateFrom(pos: Offset) {
                                        val delta = pos - center
                                        val dist = hypot(delta.x, delta.y)
                                        val clamped = if (dist > maxRadius) {
                                            val angle = atan2(delta.y, delta.x)
                                            Offset(cos(angle) * maxRadius, sin(angle) * maxRadius)
                                        } else {
                                            delta
                                        }
                                        knobOffset = clamped
                                        val normX = (clamped.x / maxRadius).coerceIn(-1f, 1f)
                                        val normY = (clamped.y / maxRadius).coerceIn(-1f, 1f)
                                        val deadzone = 0.06f
                                        val xByte = if (abs(normX) < deadzone) 0 else (normX * 127f).roundToInt().coerceIn(-127, 127)
                                        val yByte = if (abs(normY) < deadzone) 0 else (normY * 127f).roundToInt().coerceIn(-127, 127)
                                        currentOnAxisChanged(xByte.toByte(), yByte.toByte())
                                    }

                                    if (activeId == null) {
                                        val down = event.changes.firstOrNull { change ->
                                            change.pressed && !change.previousPressed &&
                                                change.position.x in -12f..(size.width + 12f) &&
                                                change.position.y in -12f..(size.height + 12f)
                                        }
                                        if (down != null) {
                                            activeId = down.id
                                            isActive = true
                                            down.consume()
                                            updateFrom(down.position)
                                        }
                                    } else {
                                        val pointer = event.changes.firstOrNull { it.id == activeId }
                                        if (pointer == null || !pointer.pressed) {
                                            activeId = null
                                            isActive = false
                                            knobOffset = Offset.Zero
                                            currentOnAxisChanged(0, 0)
                                        } else {
                                            pointer.consume()
                                            updateFrom(pointer.position)
                                        }
                                    }
                                }
                            } finally {
                                isActive = false
                                knobOffset = Offset.Zero
                                currentOnAxisChanged(0, 0)
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseRadius = size.minDimension * 0.47f
            val knobRadius = size.minDimension * 0.25f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        JoystickColors.GlassTopFill,
                        JoystickColors.GlassBottomFill
                    ),
                    center = center,
                    radius = baseRadius
                ),
                radius = baseRadius,
                center = center
            )
            drawCircle(
                color = if (isActive) JoystickColors.OpticalCyan else JoystickColors.GlassSpecularTop,
                radius = baseRadius,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )

            val knobCenter = center + knobOffset
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (isActive) {
                        listOf(
                            JoystickColors.OpticalCyan.copy(alpha = 0.55f),
                            JoystickColors.EmeraldGlow.copy(alpha = 0.25f)
                        )
                    } else {
                        listOf(
                            Color(0x2EFFFFFF),
                            JoystickColors.SurfaceElevated
                        )
                    },
                    center = Offset(knobCenter.x, knobCenter.y - knobRadius * 0.35f),
                    radius = knobRadius * 1.25f
                ),
                radius = knobRadius,
                center = knobCenter
            )
            drawCircle(
                color = if (isActive) JoystickColors.OpticalCyan else JoystickColors.GlassSpecularTop,
                radius = knobRadius,
                center = knobCenter,
                style = Stroke(width = 1.8.dp.toPx())
            )
        }
    }
}
