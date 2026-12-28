package uz.alijonov.joystick.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
    val borderColor = if (isPressed) JoystickColors.OpticalCyan else JoystickColors.StrokeMuted
    val bgColor = if (isPressed) JoystickColors.OpticalCyanDim else JoystickColors.SurfaceDark.copy(alpha = 0.65f)
    val textColor = if (isPressed) JoystickColors.OpticalCyan else JoystickColors.PureWhite

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.4.dp, borderColor, RoundedCornerShape(14.dp))
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(label) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            currentOnPressChanged(true)
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                } while (event.changes.any { it.id == pointerId && it.pressed })
                            } finally {
                                currentOnPressChanged(false)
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
    val borderColor = if (isPressed || isPsHome) JoystickColors.OpticalCyan else JoystickColors.StrokeMuted
    val bgColor = if (isPressed) JoystickColors.OpticalCyanDim else JoystickColors.SurfaceDark.copy(alpha = 0.7f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(bgColor)
            .border(1.2.dp, borderColor, shape)
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(label) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            currentOnPressChanged(true)
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                } while (event.changes.any { it.id == pointerId && it.pressed })
                            } finally {
                                currentOnPressChanged(false)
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
    Box(modifier = Modifier.fillMaxSize()) {
        // Top: Triangle
        FaceActionButton(
            button = GamepadButton.TRIANGLE,
            isPressed = (pressedButtonsMask and GamepadButton.TRIANGLE.bitMask) != 0,
            isEditMode = isEditMode,
            modifier = Modifier
                .fillMaxSize(0.36f)
                .align(Alignment.TopCenter),
            onPressChanged = { onButtonChanged(GamepadButton.TRIANGLE, it) }
        )
        // Right: Circle
        FaceActionButton(
            button = GamepadButton.CIRCLE,
            isPressed = (pressedButtonsMask and GamepadButton.CIRCLE.bitMask) != 0,
            isEditMode = isEditMode,
            modifier = Modifier
                .fillMaxSize(0.36f)
                .align(Alignment.CenterEnd),
            onPressChanged = { onButtonChanged(GamepadButton.CIRCLE, it) }
        )
        // Bottom: Cross
        FaceActionButton(
            button = GamepadButton.CROSS,
            isPressed = (pressedButtonsMask and GamepadButton.CROSS.bitMask) != 0,
            isEditMode = isEditMode,
            modifier = Modifier
                .fillMaxSize(0.36f)
                .align(Alignment.BottomCenter),
            onPressChanged = { onButtonChanged(GamepadButton.CROSS, it) }
        )
        // Left: Square
        FaceActionButton(
            button = GamepadButton.SQUARE,
            isPressed = (pressedButtonsMask and GamepadButton.SQUARE.bitMask) != 0,
            isEditMode = isEditMode,
            modifier = Modifier
                .fillMaxSize(0.36f)
                .align(Alignment.CenterStart),
            onPressChanged = { onButtonChanged(GamepadButton.SQUARE, it) }
        )
    }
}

@Composable
private fun FaceActionButton(
    button: GamepadButton,
    isPressed: Boolean,
    isEditMode: Boolean,
    modifier: Modifier = Modifier,
    onPressChanged: (Boolean) -> Unit
) {
    val currentOnPressChanged by rememberUpdatedState(onPressChanged)
    val ringColor = if (isPressed) JoystickColors.OpticalCyan else JoystickColors.StrokeMuted
    val symbolColor = if (isPressed) JoystickColors.OpticalCyan else JoystickColors.PureWhite
    val fillColor = if (isPressed) JoystickColors.OpticalCyanDim else JoystickColors.SurfaceDark.copy(alpha = 0.72f)

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(fillColor)
            .border(1.4.dp, ringColor, CircleShape)
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(button) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            currentOnPressChanged(true)
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                } while (event.changes.any { it.id == pointerId && it.pressed })
                            } finally {
                                currentOnPressChanged(false)
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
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
                        size = androidx.compose.ui.geometry.Size(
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
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            currentOnDpadChanged(computeDpadMask(down.position, size.width.toFloat(), size.height.toFloat()))
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val active = event.changes.firstOrNull { it.id == pointerId }
                                    if (active == null || !active.pressed) {
                                        break
                                    }
                                    active.consume()
                                    currentOnDpadChanged(computeDpadMask(active.position, size.width.toFloat(), size.height.toFloat()))
                                }
                            } finally {
                                currentOnDpadChanged(0)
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
            val armW = w * 0.32f
            val armH = h * 0.32f

            drawCircle(
                color = JoystickColors.StrokeMuted.copy(alpha = 0.25f),
                radius = size.minDimension * 0.48f,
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
                color = JoystickColors.StrokeMuted,
                radius = size.minDimension * 0.05f,
                center = Offset(cx, cy)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDpadArm(
    center: Offset,
    w: Float,
    h: Float,
    active: Boolean
) {
    val topLeft = Offset(center.x - w / 2f, center.y - h / 2f)
    val corner = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx(), 10.dp.toPx())
    val rectSize = androidx.compose.ui.geometry.Size(w, h)
    drawRoundRect(
        color = if (active) JoystickColors.OpticalCyanDim else JoystickColors.SurfaceDark.copy(alpha = 0.72f),
        topLeft = topLeft,
        size = rectSize,
        cornerRadius = corner
    )
    drawRoundRect(
        color = if (active) JoystickColors.OpticalCyan else JoystickColors.StrokeMuted,
        topLeft = topLeft,
        size = rectSize,
        cornerRadius = corner,
        style = Stroke(width = 1.4.dp.toPx())
    )
}

private fun computeDpadMask(pos: Offset, width: Float, height: Float): Int {
    val dx = pos.x - width / 2f
    val dy = pos.y - height / 2f
    val dist = hypot(dx, dy)
    if (dist < width * 0.12f) return 0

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
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            isActive = true
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val maxRadius = (size.width.coerceAtMost(size.height) * 0.34f).coerceAtLeast(1f)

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
                                val deadzone = 0.08f
                                val xByte = if (kotlin.math.abs(normX) < deadzone) 0 else (normX * 127f).roundToInt().coerceIn(-127, 127)
                                val yByte = if (kotlin.math.abs(normY) < deadzone) 0 else (normY * 127f).roundToInt().coerceIn(-127, 127)
                                currentOnAxisChanged(xByte.toByte(), yByte.toByte())
                            }

                            try {
                                updateFrom(down.position)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pointer = event.changes.firstOrNull { it.id == pointerId }
                                    if (pointer == null || !pointer.pressed) {
                                        break
                                    }
                                    pointer.consume()
                                    updateFrom(pointer.position)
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
            val baseRadius = size.minDimension * 0.46f
            val knobRadius = size.minDimension * 0.24f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = JoystickColors.SurfaceDark.copy(alpha = 0.7f),
                radius = baseRadius,
                center = center
            )
            drawCircle(
                color = if (isActive) JoystickColors.OpticalCyan else JoystickColors.StrokeMuted,
                radius = baseRadius,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )

            val knobCenter = center + knobOffset
            drawCircle(
                color = if (isActive) JoystickColors.OpticalCyanDim else JoystickColors.SurfaceElevated,
                radius = knobRadius,
                center = knobCenter
            )
            drawCircle(
                color = if (isActive) JoystickColors.OpticalCyan else JoystickColors.PureWhite.copy(alpha = 0.85f),
                radius = knobRadius,
                center = knobCenter,
                style = Stroke(width = 1.8.dp.toPx())
            )
        }
    }
}
