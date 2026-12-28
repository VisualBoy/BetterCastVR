package com.bettercast.receiver.input

import android.content.Context
import android.os.Build
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.bettercast.receiver.data.QuestControllerMode
import com.bettercast.receiver.viewmodel.ReceiverState
import com.bettercast.receiver.viewmodel.ReceiverViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Meta Quest 2 Touch controller input adapter for 2D Horizon OS panels.
 *
 * - Always keeps [ReceiverViewModel.cursorPosition] updated during laser hover.
 * - DESKTOP mode: Right thumbstick (AXIS_Z / AXIS_RZ) sends continuous 60 Hz scroll events.
 * - GAMEPAD mode: Left thumbstick (AXIS_X / AXIS_Y) emulates W/A/S/D keys and right
 *   thumbstick (AXIS_Z / AXIS_RZ) moves the pointer continuously at 60 Hz.
 * - B / X buttons send right mouse button down/up and block Horizon OS BACK fallback.
 * - Grip buttons (L1 / R1) hold left mouse button for drag-and-drop.
 * - Y button toggles the Android/Quest virtual soft keyboard.
 */
class QuestControllerInput(
    private val viewModel: ReceiverViewModel,
    private val scope: CoroutineScope,
    private val windowSizeProvider: () -> Pair<Int, Int>,
    private val onToggleSoftKeyboard: () -> Unit
) {

    companion object {
        private const val TICK_INTERVAL_MS = 16L

        // macOS virtual CGKeyCode values expected by BetterCastSender/InputHandler.swift
        private const val MAC_KEY_A = 0
        private const val MAC_KEY_S = 1
        private const val MAC_KEY_D = 2
        private const val MAC_KEY_W = 13

        private val ANDROID_TO_MAC_KEYCODE = mapOf(
            KeyEvent.KEYCODE_A to 0,
            KeyEvent.KEYCODE_S to 1,
            KeyEvent.KEYCODE_D to 2,
            KeyEvent.KEYCODE_F to 3,
            KeyEvent.KEYCODE_H to 4,
            KeyEvent.KEYCODE_G to 5,
            KeyEvent.KEYCODE_Z to 6,
            KeyEvent.KEYCODE_X to 7,
            KeyEvent.KEYCODE_C to 8,
            KeyEvent.KEYCODE_V to 9,
            KeyEvent.KEYCODE_B to 11,
            KeyEvent.KEYCODE_Q to 12,
            KeyEvent.KEYCODE_W to 13,
            KeyEvent.KEYCODE_E to 14,
            KeyEvent.KEYCODE_R to 15,
            KeyEvent.KEYCODE_Y to 16,
            KeyEvent.KEYCODE_T to 17,
            KeyEvent.KEYCODE_1 to 18,
            KeyEvent.KEYCODE_2 to 19,
            KeyEvent.KEYCODE_3 to 20,
            KeyEvent.KEYCODE_4 to 21,
            KeyEvent.KEYCODE_6 to 22,
            KeyEvent.KEYCODE_5 to 23,
            KeyEvent.KEYCODE_EQUALS to 24,
            KeyEvent.KEYCODE_9 to 25,
            KeyEvent.KEYCODE_7 to 26,
            KeyEvent.KEYCODE_MINUS to 27,
            KeyEvent.KEYCODE_8 to 28,
            KeyEvent.KEYCODE_0 to 29,
            KeyEvent.KEYCODE_RIGHT_BRACKET to 30,
            KeyEvent.KEYCODE_O to 31,
            KeyEvent.KEYCODE_U to 32,
            KeyEvent.KEYCODE_LEFT_BRACKET to 33,
            KeyEvent.KEYCODE_I to 34,
            KeyEvent.KEYCODE_P to 35,
            KeyEvent.KEYCODE_ENTER to 36,
            KeyEvent.KEYCODE_NUMPAD_ENTER to 36,
            KeyEvent.KEYCODE_L to 37,
            KeyEvent.KEYCODE_J to 38,
            KeyEvent.KEYCODE_APOSTROPHE to 39,
            KeyEvent.KEYCODE_K to 40,
            KeyEvent.KEYCODE_SEMICOLON to 41,
            KeyEvent.KEYCODE_BACKSLASH to 42,
            KeyEvent.KEYCODE_COMMA to 43,
            KeyEvent.KEYCODE_SLASH to 44,
            KeyEvent.KEYCODE_N to 45,
            KeyEvent.KEYCODE_M to 46,
            KeyEvent.KEYCODE_PERIOD to 47,
            KeyEvent.KEYCODE_TAB to 48,
            KeyEvent.KEYCODE_SPACE to 49,
            KeyEvent.KEYCODE_GRAVE to 50,
            KeyEvent.KEYCODE_DEL to 51,
            KeyEvent.KEYCODE_ESCAPE to 53,
            KeyEvent.KEYCODE_DPAD_LEFT to 123,
            KeyEvent.KEYCODE_DPAD_RIGHT to 124,
            KeyEvent.KEYCODE_DPAD_DOWN to 125,
            KeyEvent.KEYCODE_DPAD_UP to 126
        )

        /** Detects Meta Quest / Oculus / Horizon OS devices for adaptive 2D panel behavior. */
        fun isQuestOrVrDevice(context: Context): Boolean {
            val fingerprint = "${Build.MANUFACTURER} ${Build.BRAND} ${Build.MODEL} ${Build.PRODUCT}".lowercase()
            if (fingerprint.contains("oculus") ||
                fingerprint.contains("meta") ||
                fingerprint.contains("quest") ||
                fingerprint.contains("horizon")
            ) {
                return true
            }
            val pm = context.packageManager
            return pm.hasSystemFeature("oculus.hardware.vr.headset") ||
                pm.hasSystemFeature("android.hardware.vr.headtracking")
        }
    }

    private var rightStickX = 0f
    private var rightStickY = 0f
    private var stickLoopJob: Job? = null

    private var rightButtonHeld = false
    private val heldGripButtons = mutableSetOf<Int>()
    private val heldWasdKeys = mutableSetOf<String>()

    private val isActiveSession: Boolean
        get() = viewModel.state.value == ReceiverState.CONNECTED &&
            viewModel.settings.questControllerEnabled.value

    fun handleGenericMotionEvent(event: MotionEvent): Boolean {
        if (!isActiveSession) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_MOVE, MotionEvent.ACTION_HOVER_ENTER -> {
                val (nx, ny) = normalizeWindowPoint(event.x, event.y)
                viewModel.updateCursorPosition(nx, ny)
                viewModel.sendInputEvent(InputEvent.mouseMove(nx.toDouble(), ny.toDouble()))
                return true
            }

            MotionEvent.ACTION_SCROLL -> {
                val vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                val hScroll = event.getAxisValue(MotionEvent.AXIS_HSCROLL)
                if (vScroll != 0f || hScroll != 0f) {
                    val speed = viewModel.settings.questScrollSpeed.value
                    val invertY = viewModel.settings.questInvertScrollY.value
                    val deltaV = (if (invertY) -vScroll else vScroll) * speed
                    val deltaH = hScroll * speed
                    viewModel.sendInputEvent(
                        InputEvent.scroll(
                            viewModel.lastCursorX.toDouble(),
                            viewModel.lastCursorY.toDouble(),
                            deltaH.toDouble(),
                            deltaV.toDouble()
                        )
                    )
                    return true
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (event.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
                    val deadzone = viewModel.settings.questStickDeadzone.value
                    val mode = viewModel.settings.questControllerMode.value

                    // Right thumbstick (AXIS_Z / AXIS_RZ): scroll in DESKTOP, mouse move in GAMEPAD
                    val rawRZ = event.getAxisValue(MotionEvent.AXIS_RZ)
                    val rawZ = event.getAxisValue(MotionEvent.AXIS_Z)
                    rightStickX = applyDeadzone(rawZ, deadzone)
                    rightStickY = applyDeadzone(rawRZ, deadzone)

                    if (rightStickX != 0f || rightStickY != 0f) {
                        ensureStickLoopRunning()
                    } else {
                        stopStickLoop()
                    }

                    // Left thumbstick (AXIS_X / AXIS_Y): WASD emulation only in GAMEPAD mode
                    if (mode == QuestControllerMode.GAMEPAD) {
                        val rawLeftX = event.getAxisValue(MotionEvent.AXIS_X)
                        val rawLeftY = event.getAxisValue(MotionEvent.AXIS_Y)
                        updateWasdEmulation(rawLeftX, rawLeftY, deadzone)
                    } else if (heldWasdKeys.isNotEmpty()) {
                        releaseAllWasd()
                    }
                    return true
                }
            }
        }
        return false
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        if (!isActiveSession) return false

        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP
        if (!isDown && !isUp) return false

        return when (event.keyCode) {
            // B or X -> Right mouse click at current cursor position (blocks Horizon OS BACK)
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X -> {
                if (isDown && event.repeatCount == 0 && !rightButtonHeld) {
                    rightButtonHeld = true
                    viewModel.sendInputEvent(
                        InputEvent.rightMouseDown(
                            viewModel.lastCursorX.toDouble(),
                            viewModel.lastCursorY.toDouble()
                        )
                    )
                } else if (isUp && rightButtonHeld) {
                    rightButtonHeld = false
                    viewModel.sendInputEvent(
                        InputEvent.rightMouseUp(
                            viewModel.lastCursorX.toDouble(),
                            viewModel.lastCursorY.toDouble()
                        )
                    )
                }
                true
            }

            // Grip (L1 / R1) -> Hold left mouse button to drag
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1 -> {
                if (isDown && event.repeatCount == 0) {
                    val wasEmpty = heldGripButtons.isEmpty()
                    heldGripButtons.add(event.keyCode)
                    if (wasEmpty) {
                        viewModel.setGripDragging(true)
                        viewModel.sendInputEvent(
                            InputEvent.leftMouseDown(
                                viewModel.lastCursorX.toDouble(),
                                viewModel.lastCursorY.toDouble()
                            )
                        )
                    }
                } else if (isUp) {
                    if (heldGripButtons.remove(event.keyCode) && heldGripButtons.isEmpty()) {
                        viewModel.setGripDragging(false)
                        viewModel.sendInputEvent(
                            InputEvent.leftMouseUp(
                                viewModel.lastCursorX.toDouble(),
                                viewModel.lastCursorY.toDouble()
                            )
                        )
                    }
                }
                true
            }

            // Y -> Toggle Android / Quest virtual soft keyboard (blocks BACK fallback)
            KeyEvent.KEYCODE_BUTTON_Y -> {
                if (isDown && event.repeatCount == 0) {
                    onToggleSoftKeyboard()
                }
                true
            }

            else -> forwardKeyboardEventIfMapped(event, isDown)
        }
    }

    /** Called when switching between DESKTOP and GAMEPAD mode to prevent stuck keys or motion. */
    fun onModeChanged(newMode: QuestControllerMode) {
        if (newMode != QuestControllerMode.GAMEPAD) {
            releaseAllWasd()
        }
        rightStickX = 0f
        rightStickY = 0f
        stopStickLoop()
    }

    /** Safety release for disconnect, pause, focus loss, or disabling Quest controller mode. */
    fun releaseAllInputs() {
        rightStickX = 0f
        rightStickY = 0f
        stopStickLoop()
        releaseAllWasd()

        if (heldGripButtons.isNotEmpty()) {
            heldGripButtons.clear()
            viewModel.setGripDragging(false)
            viewModel.sendInputEvent(
                InputEvent.leftMouseUp(
                    viewModel.lastCursorX.toDouble(),
                    viewModel.lastCursorY.toDouble()
                )
            )
        }

        if (rightButtonHeld) {
            rightButtonHeld = false
            viewModel.sendInputEvent(
                InputEvent.rightMouseUp(
                    viewModel.lastCursorX.toDouble(),
                    viewModel.lastCursorY.toDouble()
                )
            )
        }
    }

    private fun applyDeadzone(value: Float, deadzone: Float): Float {
        val mag = abs(value)
        if (mag <= deadzone) return 0f
        val scaled = ((mag - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
        return if (value < 0f) -scaled else scaled
    }

    private fun ensureStickLoopRunning() {
        if (stickLoopJob?.isActive == true) return
        stickLoopJob = scope.launch {
            while (isActive && isActiveSession && (rightStickX != 0f || rightStickY != 0f)) {
                when (viewModel.settings.questControllerMode.value) {
                    QuestControllerMode.DESKTOP -> {
                        val speed = viewModel.settings.questScrollSpeed.value
                        val invertY = viewModel.settings.questInvertScrollY.value
                        val deltaV = (if (invertY) -rightStickY else rightStickY) * speed
                        val deltaH = rightStickX * speed
                        viewModel.sendInputEvent(
                            InputEvent.scroll(
                                viewModel.lastCursorX.toDouble(),
                                viewModel.lastCursorY.toDouble(),
                                deltaH.toDouble(),
                                deltaV.toDouble()
                            )
                        )
                    }

                    QuestControllerMode.GAMEPAD -> {
                        val mouseSpeed = viewModel.settings.questMouseSpeed.value
                        val nx = (viewModel.lastCursorX + rightStickX * mouseSpeed).coerceIn(0f, 1f)
                        val ny = (viewModel.lastCursorY + rightStickY * mouseSpeed).coerceIn(0f, 1f)
                        viewModel.updateCursorPosition(nx, ny)
                        viewModel.sendInputEvent(InputEvent.mouseMove(nx.toDouble(), ny.toDouble()))
                    }
                }
                delay(TICK_INTERVAL_MS)
            }
        }
    }

    private fun stopStickLoop() {
        stickLoopJob?.cancel()
        stickLoopJob = null
    }

    private fun updateWasdEmulation(leftX: Float, leftY: Float, deadzone: Float) {
        val releaseThreshold = deadzone * 0.7f
        updateWasdKey("W", MAC_KEY_W, shouldPress = leftY < -deadzone, shouldRelease = leftY > -releaseThreshold)
        updateWasdKey("S", MAC_KEY_S, shouldPress = leftY > deadzone, shouldRelease = leftY < releaseThreshold)
        updateWasdKey("A", MAC_KEY_A, shouldPress = leftX < -deadzone, shouldRelease = leftX > -releaseThreshold)
        updateWasdKey("D", MAC_KEY_D, shouldPress = leftX > deadzone, shouldRelease = leftX < releaseThreshold)
    }

    private fun updateWasdKey(label: String, macKeyCode: Int, shouldPress: Boolean, shouldRelease: Boolean) {
        val isHeld = heldWasdKeys.contains(label)
        if (!isHeld && shouldPress) {
            heldWasdKeys.add(label)
            viewModel.sendInputEvent(InputEvent.keyDown(macKeyCode))
            viewModel.setActiveWasdKeys(heldWasdKeys.toSet())
        } else if (isHeld && shouldRelease) {
            heldWasdKeys.remove(label)
            viewModel.sendInputEvent(InputEvent.keyUp(macKeyCode))
            viewModel.setActiveWasdKeys(heldWasdKeys.toSet())
        }
    }

    private fun releaseAllWasd() {
        if (heldWasdKeys.isEmpty()) return
        val toRelease = heldWasdKeys.toList()
        heldWasdKeys.clear()
        toRelease.forEach { label ->
            val code = when (label) {
                "W" -> MAC_KEY_W
                "A" -> MAC_KEY_A
                "S" -> MAC_KEY_S
                "D" -> MAC_KEY_D
                else -> return@forEach
            }
            viewModel.sendInputEvent(InputEvent.keyUp(code))
        }
        viewModel.setActiveWasdKeys(emptySet())
    }

    private fun forwardKeyboardEventIfMapped(event: KeyEvent, isDown: Boolean): Boolean {
        // Never intercept system volume, power, or back buttons from non-gamepad sources.
        if (event.keyCode == KeyEvent.KEYCODE_BACK ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            event.keyCode == KeyEvent.KEYCODE_POWER
        ) {
            return false
        }
        val macKey = ANDROID_TO_MAC_KEYCODE[event.keyCode] ?: return false
        viewModel.sendInputEvent(if (isDown) InputEvent.keyDown(macKey) else InputEvent.keyUp(macKey))
        return true
    }

    private fun normalizeWindowPoint(x: Float, y: Float): Pair<Float, Float> {
        val rect = viewModel.videoRect.value
        if (rect != null && rect.width() > 0 && rect.height() > 0) {
            val nx = ((x - rect.left) / rect.width().toFloat()).coerceIn(0f, 1f)
            val ny = ((y - rect.top) / rect.height().toFloat()).coerceIn(0f, 1f)
            return nx to ny
        }
        val (w, h) = windowSizeProvider()
        if (w <= 0 || h <= 0) return viewModel.lastCursorX to viewModel.lastCursorY
        return (x / w.toFloat()).coerceIn(0f, 1f) to (y / h.toFloat()).coerceIn(0f, 1f)
    }
}
