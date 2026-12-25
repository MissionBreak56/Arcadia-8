package com.missionbreak56.arcadia8

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.InputDevice
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity

/** Android-TV-friendly controller remapping screen. A focused action waits for the next physical key. */
class ControllerSettingsActivity : ComponentActivity() {
    private lateinit var profiles: ControllerProfiles
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private var selectedSystem = ConsoleSystem.NES
    private var waitingForTarget: Int? = null
    private var capturedKeyCode: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        profiles = ControllerProfiles(this)
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(10, 12, 16))
            isFillViewport = true
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(44), dp(30), dp(44), dp(36))
        }
        scroll.addView(content)
        setContentView(scroll)
        render()
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val captured = capturedKeyCode
        if (captured != null && event.keyCode == captured) {
            if (event.action == KeyEvent.ACTION_UP) capturedKeyCode = null
            return true
        }
        val target = waitingForTarget
        if (target != null && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            capturedKeyCode = event.keyCode
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                waitingForTarget = null
                renderRowsOnly()
                status.text = getString(R.string.controller_capture_cancelled)
            } else if (event.keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
                waitingForTarget = null
                renderRowsOnly()
                status.text = getString(R.string.controller_capture_reserved)
            } else {
                profiles.setActionMapping(selectedSystem, target, event.keyCode)
                waitingForTarget = null
                renderRowsOnly(target)
                status.text = getString(R.string.controller_mapping_saved, keyLabel(event.keyCode))
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val target = waitingForTarget
        if (target != null && event.isFromSource(InputDevice.SOURCE_JOYSTICK) &&
            event.actionMasked == MotionEvent.ACTION_MOVE) {
            val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val stickX = event.getAxisValue(MotionEvent.AXIS_X)
            val stickY = event.getAxisValue(MotionEvent.AXIS_Y)
            val leftTrigger = maxOf(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE))
            val rightTrigger = maxOf(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS))
            val physicalKey = when {
                leftTrigger > 0.65f -> KeyEvent.KEYCODE_BUTTON_L2
                rightTrigger > 0.65f -> KeyEvent.KEYCODE_BUTTON_R2
                abs(hatX) > 0.65f -> if (hatX < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
                abs(hatY) > 0.65f -> if (hatY < 0) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN
                abs(stickX) > 0.65f -> if (stickX < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
                abs(stickY) > 0.65f -> if (stickY < 0) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN
                else -> null
            }
            if (physicalKey != null) {
                profiles.setActionMapping(selectedSystem, target, physicalKey)
                waitingForTarget = null
                renderRowsOnly(target)
                status.text = getString(R.string.controller_analog_assigned)
                return true
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }
    private fun render(focusSystem: Boolean = true) {
        content.removeAllViews()
        content.addView(TextView(this).apply {
            text = getString(R.string.controller_title)
            setTextColor(Color.WHITE); textSize = 28f; setPadding(0, 0, 0, dp(8))
        })
        content.addView(TextView(this).apply {
            text = getString(R.string.controller_description)
            setTextColor(0xFFB8BEC8.toInt()); textSize = 15f; setPadding(0, 0, 0, dp(18))
        })
        val systems = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            tag = "console-selector"
        }
        ConsoleSystem.entries.forEach { system ->
            systems.addView(makeButton(system.displayName) {
                selectedSystem = system; waitingForTarget = null; render()
            }.apply { alpha = if (selectedSystem == system) 1f else 0.62f },
                LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(10) })
        }
        content.addView(systems)
        if (focusSystem) {
            systems.post { systems.getChildAt(ConsoleSystem.entries.indexOf(selectedSystem))?.requestFocus() }
        }
        status = TextView(this).apply {
            text = getString(R.string.controller_ready, selectedSystem.displayName)
            setTextColor(0xFFFFC66D.toInt()); textSize = 14f; setPadding(0, dp(16), 0, dp(12))
        }
        content.addView(status)
        content.addView(TextView(this).apply {
            text = connectedControllerSummary()
            setTextColor(0xFF8FD8C1.toInt())
            textSize = 14f
            setPadding(0, dp(2), 0, dp(14))
        })
        addMappingRows()
        content.addView(makeButton(getString(R.string.controller_reset)) {
            profiles.reset(selectedSystem); waitingForTarget = null; renderRowsOnly()
            status.text = getString(R.string.controller_reset_done, selectedSystem.displayName)
        }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(20) })
        content.addView(makeButton(getString(R.string.action_back_to_library)) { finish() },
            LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(10) })
    }

    private fun renderRowsOnly(focusTarget: Int? = null) {
        // Rebuilding rows must not asynchronously steal focus back to the console selector.
        render(focusSystem = false)
        content.post {
            var targetView: View? = null
            for (index in 0 until content.childCount) {
                val row = content.getChildAt(index) as? LinearLayout ?: continue
                if (row.tag == "console-selector") continue
                for (childIndex in 0 until row.childCount) {
                    val child = row.getChildAt(childIndex)
                    if (focusTarget != null && child.tag == focusTarget) {
                        targetView = child
                        break
                    }
                    if (focusTarget == null && targetView == null && child is Button) {
                        targetView = child
                    }
                }
                if (targetView != null) break
            }
            targetView?.requestFocus()
        }
    }

    private fun addMappingRows() {
        val actions = buildList {
            add(getString(R.string.controller_action_a) to KeyEvent.KEYCODE_BUTTON_A)
            add(getString(R.string.controller_action_b) to KeyEvent.KEYCODE_BUTTON_B)
            if (selectedSystem == ConsoleSystem.SNES) {
                add(getString(R.string.controller_action_x) to KeyEvent.KEYCODE_BUTTON_X)
                add(getString(R.string.controller_action_y) to KeyEvent.KEYCODE_BUTTON_Y)
            }
            if (selectedSystem != ConsoleSystem.NES) {
                add(getString(R.string.controller_action_l) to KeyEvent.KEYCODE_BUTTON_L1)
                add(getString(R.string.controller_action_r) to KeyEvent.KEYCODE_BUTTON_R1)
            }
            add(getString(R.string.controller_action_start) to KeyEvent.KEYCODE_BUTTON_START)
            add(getString(R.string.controller_action_select) to KeyEvent.KEYCODE_BUTTON_SELECT)
            add(getString(R.string.controller_action_up) to KeyEvent.KEYCODE_DPAD_UP)
            add(getString(R.string.controller_action_down) to KeyEvent.KEYCODE_DPAD_DOWN)
            add(getString(R.string.controller_action_left) to KeyEvent.KEYCODE_DPAD_LEFT)
            add(getString(R.string.controller_action_right) to KeyEvent.KEYCODE_DPAD_RIGHT)
        }
        actions.forEach { (label, target) ->
            val physical = profiles.physicalKeyForAction(selectedSystem, target)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, dp(4))
            }
            row.addView(TextView(this).apply {
                text = label; setTextColor(Color.WHITE); textSize = 17f
            }, LinearLayout.LayoutParams(0, dp(48), 1f))
            row.addView(makeButton(
                if (waitingForTarget == target) getString(R.string.controller_press_button)
                else physical?.let { keyLabel(it) } ?: getString(R.string.controller_not_assigned)
            ) {
                waitingForTarget = target; renderRowsOnly(target)
                status.text = getString(R.string.controller_waiting, label)
            }.apply { tag = target }, LinearLayout.LayoutParams(dp(300), dp(48)))
            content.addView(row)
        }
    }

    private fun keyLabel(code: Int): String = when (code) {
        KeyEvent.KEYCODE_BUTTON_A -> "Botão A"
        KeyEvent.KEYCODE_BUTTON_B -> "Botão B"
        KeyEvent.KEYCODE_BUTTON_X -> "Botão X"
        KeyEvent.KEYCODE_BUTTON_Y -> "Botão Y"
        KeyEvent.KEYCODE_BUTTON_L1 -> "L1"
        KeyEvent.KEYCODE_BUTTON_R1 -> "R1"
        KeyEvent.KEYCODE_BUTTON_L2 -> "L2"
        KeyEvent.KEYCODE_BUTTON_R2 -> "R2"
        KeyEvent.KEYCODE_BUTTON_THUMBL -> "Analógico esquerdo (clique)"
        KeyEvent.KEYCODE_BUTTON_THUMBR -> "Analógico direito (clique)"
        KeyEvent.KEYCODE_BUTTON_START -> "Start"
        KeyEvent.KEYCODE_BUTTON_SELECT -> "Select"
        KeyEvent.KEYCODE_BUTTON_MODE -> "Botão Mode"
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "Confirmar"
        KeyEvent.KEYCODE_DPAD_UP -> "Direcional ↑"
        KeyEvent.KEYCODE_DPAD_DOWN -> "Direcional ↓"
        KeyEvent.KEYCODE_DPAD_LEFT -> "Direcional ←"
        KeyEvent.KEYCODE_DPAD_RIGHT -> "Direcional →"
        KeyEvent.KEYCODE_BACK -> "Voltar"
        else -> "Tecla $code"
    }

    private fun connectedControllerSummary(): String {
        val devices = InputDevice.getDeviceIds().map { InputDevice.getDevice(it) }.filterNotNull()
            .filter { !it.isVirtual && !it.name.startsWith("sim-") && !it.name.startsWith("virtual-") && (it.supportsSource(InputDevice.SOURCE_GAMEPAD) || it.supportsSource(InputDevice.SOURCE_JOYSTICK)) }
        if (devices.isEmpty()) return getString(R.string.controller_none)
        return devices.joinToString(" | ") { device ->
            getString(R.string.controller_detected, device.name) + " - " +
                (if (device.supportsSource(InputDevice.SOURCE_GAMEPAD)) "Gamepad " else "") +
                (if (device.supportsSource(InputDevice.SOURCE_JOYSTICK)) "Analog joystick" else "")
        }
    }

    private fun makeButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        isFocusable = true
        isFocusableInTouchMode = true
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            setColor(0xFF252D3B.toInt())
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), 0xFF56647A.toInt())
        }
        setPadding(dp(14), 0, dp(14), 0)
        setOnFocusChangeListener { view, focused ->
            view.background = GradientDrawable().apply {
                setColor(if (focused) 0xFFBFB3F2.toInt() else 0xFF252D3B.toInt())
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), if (focused) 0xFFF6EFFF.toInt() else 0xFF56647A.toInt())
            }
            (view as Button).setTextColor(if (focused) 0xFF171522.toInt() else Color.WHITE)
        }
        setOnClickListener { action() }
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}