package com.missionbreak56.arcadia8

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.view.PixelCopy
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
import android.content.Context
import android.content.Intent
import android.hardware.input.InputManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import android.util.SparseIntArray
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.ShaderConfig
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

/**
 * Fullscreen NES player built on LibretroDroid's GLRetroView with the fceumm core.
 *
 * Runs in its own process (":player") and is noHistory: leaving it (Quit, Home, another app) saves an
 * automatic state and SRAM, and the next launch of the same game resumes from that state.
 *
 * Controller mapping (positional, Nintendo layout; see README):
 *   Xbox A or X  -> NES B        Xbox B or Y -> NES A
 *   Start (Menu) -> NES Start    View (Back) -> NES Select
 *   D-pad / left stick -> NES D-pad
 *   Guide, Select + Start, or remote Back -> in-game menu
 *   TV remote: D-pad -> D-pad, OK -> NES A, Menu -> NES Start
 */
class PlayerActivity : ComponentActivity() {

    private lateinit var retroView: GLRetroView
    private lateinit var root: FrameLayout
    private lateinit var loading: View
    private lateinit var loadingTitle: TextView
    private lateinit var osd: TextView
    private lateinit var menu: View
    private lateinit var menuAspect: TextView
    private lateinit var menuFilter: TextView
    private lateinit var menuLoad: TextView
    private lateinit var menuSlot: TextView
    private lateinit var slotOne: TextView
    private lateinit var slotTwo: TextView
    private lateinit var slotThree: TextView
    private var selectedSlot = 1
    private var menuFrame: Bitmap? = null
    private var captureGeneration = 0
    private val triggerHeld = Array(PORTS) { BooleanArray(2) }

    private lateinit var key: String
    private lateinit var consoleSystem: ConsoleSystem
    private lateinit var controllerProfiles: ControllerProfiles
    private var ready = false
    private var failed = false
    private var quitting = false
    private var menuOpen = false
    private var enginePaused = false
    private var pixelPerfect = false
    private var smooth = false

    /** Per port press counts for each RetroPad key, so two physical buttons mapped to one key behave. */
    private val held = Array(PORTS) { SparseIntArray() }
    private val selectHeldDevices = mutableSetOf<Int>()
    private val startHeldDevices = mutableSetOf<Int>()
    private val dpadX = IntArray(PORTS)
    private val dpadY = IntArray(PORTS)
    /** Gamepad device id to player slot, in order of first use. */
    private val padPorts = SparseIntArray()
    /** Press counts by physical device, so disconnecting one pad cannot release another pad's keys. */
    private val deviceHeld = mutableMapOf<Int, SparseIntArray>()
    private val deviceInputPorts = mutableMapOf<Int, Int>()
    private val inputManager by lazy { getSystemService(Context.INPUT_SERVICE) as InputManager }
    private var inputListenerRegistered = false
    private val inputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = Unit

        override fun onInputDeviceChanged(deviceId: Int) = Unit

        override fun onInputDeviceRemoved(deviceId: Int) {
            if (!::retroView.isInitialized) return
            val port = padPorts.get(deviceId, -1)
            releaseDeviceInputs(deviceId)
            if (port >= 0) {
                dpadX[port] = 0
                dpadY[port] = 0
                triggerHeld[port][0] = false
                triggerHeld[port][1] = false
            }
            // Keep the remaining devices on their existing ports. Reassigning a live pad
            // would leave its currently held state attached to the old Libretro player slot.
            padPorts.delete(deviceId)
        }
    }

    private val hideOsd = Runnable { osd.animate().alpha(0f).setDuration(300).start() }
    private var lastAchievementEvent = ""
    private val achievementPoll = object : Runnable {
        override fun run() {
            if (isFinishing || !::osd.isInitialized) return
            val event = runCatching { LibretroDroid.raGetStatus().split('\n').getOrNull(6).orEmpty() }.getOrDefault("")
            if (event.startsWith("Conquista desbloqueada:") && event != lastAchievementEvent) {
                lastAchievementEvent = event
                showOsd(event)
            }
            if (ready) osd.postDelayed(this, 900)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_player)
        root = findViewById(R.id.playerRoot)
        loading = findViewById(R.id.loading)
        loadingTitle = findViewById(R.id.loadingTitle)
        osd = findViewById(R.id.osd)
        menu = findViewById(R.id.menu)
        menuAspect = findViewById(R.id.menuAspect)
        menuFilter = findViewById(R.id.menuFilter)
        menuLoad = findViewById(R.id.menuLoad)
        menuSlot = findViewById(R.id.menuSlot)
        slotOne = findViewById(R.id.slotOne)
        slotTwo = findViewById(R.id.slotTwo)
        slotThree = findViewById(R.id.slotThree)
        hideSystemUi()

        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        pixelPerfect = prefs.getBoolean(PREF_PIXEL_PERFECT, false)
        smooth = prefs.getBoolean(PREF_SMOOTH, false)

        key = intent.getStringExtra(EXTRA_KEY) ?: run { finish(); return }
        consoleSystem = ConsoleSystem.fromId(intent.getStringExtra(EXTRA_SYSTEM))
        controllerProfiles = ControllerProfiles(this)
        menuAspect.visibility = if (consoleSystem == ConsoleSystem.NES) View.VISIBLE else View.GONE
        val title = intent.getStringExtra(EXTRA_TITLE) ?: ""
        val rom = File(intent.getStringExtra(EXTRA_ROM) ?: "")
        loadingTitle.text = title
        findViewById<TextView>(R.id.menuTitle).text = title

        if (!rom.canRead()) {
            fail(getString(R.string.error_missing))
            return
        }

        val sram = Paths.readAtomic(Paths.sram(this, key), MAX_SRAM_BYTES) ?: byteArrayOf()
        val data = GLRetroViewData(this).apply {
            coreFilePath = File(applicationInfo.nativeLibraryDir, consoleSystem.coreLibrary).absolutePath
            gameFilePath = rom.absolutePath
            systemDirectory = Paths.system(this@PlayerActivity).absolutePath
            savesDirectory = Paths.saves(this@PlayerActivity).absolutePath
            variables = coreVariables()
            saveRAMState = sram
            shader = shaderConfig()
            // Bigger audio buffers: steadier on a slow quad A53 than the low latency path.
            preferLowLatencyAudio = false
            rumbleEventsEnabled = false
        }
        // PlayerActivity runs in :player, so restore the encrypted RA session in this process before the core loads.
        RetroAchievementsStore.load(this)?.let { session ->
            runCatching { LibretroDroid.raLogin(session.username, session.token, true) }
                .onFailure { Log.w(TAG, "RetroAchievements session could not be restored", it) }
        }

        retroView = GLRetroView(this, data).apply {
            isFocusable = false
            isFocusableInTouchMode = false
        }
        root.addView(retroView, 0, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        lifecycle.addObserver(retroView)

        lifecycleScope.launch {
            retroView.getGLRetroErrors().collect { onEmulatorError(it) }
        }
        lifecycleScope.launch {
            retroView.getGLRetroEvents().first { it is GLRetroView.GLRetroEvents.FrameRendered }
            onFirstFrame()
        }

        findViewById<View>(R.id.menuResume).setOnClickListener { closeMenu() }
        findViewById<View>(R.id.menuSave).setOnClickListener { saveSlot() }
        menuLoad.setOnClickListener { loadSlot() }
        slotOne.setOnClickListener { selectedSlot = 1; updateMenuLabels() }
        slotTwo.setOnClickListener { selectedSlot = 2; updateMenuLabels() }
        slotThree.setOnClickListener { selectedSlot = 3; updateMenuLabels() }
        findViewById<View>(R.id.menuAchievements).setOnClickListener { showAchievements() }
        findViewById<View>(R.id.menuReset).setOnClickListener {
            runCatching { retroView.reset(false) }
            closeMenu()
            showOsd(getString(R.string.osd_reset))
        }
        menuAspect.setOnClickListener { toggleAspect() }
        menuFilter.setOnClickListener { toggleFilter() }
        findViewById<View>(R.id.menuQuit).setOnClickListener { quit() }
    }

    /**
     * No overscan crop, so the full 240 lines scale exactly 3x to 720p. "4:3" fills 960x720 centred;
     * "PP" (pixel perfect) is 768x720, an exact 3x in both directions.
     */
    private fun coreVariables(): Array<Variable> = if (consoleSystem == ConsoleSystem.NES) arrayOf(
        Variable("fceumm_aspect", if (pixelPerfect) "PP" else "4:3"),
        Variable("fceumm_overscan_v_top", "0"),
        Variable("fceumm_overscan_v_bottom", "0"),
        Variable("fceumm_overscan_h_left", "0"),
        Variable("fceumm_overscan_h_right", "0"),
    ) else emptyArray()

    private fun shaderConfig(): ShaderConfig = if (smooth) ShaderConfig.Default else ShaderConfig.Sharp

    private fun onFirstFrame() {
        osd.removeCallbacks(achievementPoll)
        osd.post(achievementPoll)
        if (failed) return
        var resumed = false
        val auto = Paths.readAtomic(Paths.autoState(this, key))
        if (auto != null && auto.isNotEmpty()) {
            resumed = runCatching { retroView.unserializeState(auto) }.getOrDefault(false)
        }
        ready = true
        loading.animate().alpha(0f).setDuration(250).withEndAction { loading.visibility = View.GONE }.start()
        if (resumed) showOsd(getString(R.string.osd_resumed))
    }

    private fun onEmulatorError(code: Int) {
        val msg = when (code) {
            GLRetroView.ERROR_LOAD_LIBRARY -> R.string.error_core
            GLRetroView.ERROR_LOAD_GAME -> R.string.error_game
            GLRetroView.ERROR_GL_NOT_COMPATIBLE -> R.string.error_gl
            else -> R.string.error_generic
        }
        fail(getString(msg))
    }

    private fun fail(message: String) {
        failed = true
        ready = false
        loading.visibility = View.VISIBLE
        loading.alpha = 1f
        loadingTitle.textSize = 20f
        loadingTitle.text = message
        root.postDelayed({ finish() }, 3500)
    }

    // ---- lifecycle -------------------------------------------------------------------------------

    override fun onResume() {
        super.onResume()
        pruneDisconnectedPads()
        if (!inputListenerRegistered) {
            inputManager.registerInputDeviceListener(inputDeviceListener, Handler(Looper.getMainLooper()))
            inputListenerRegistered = true
        }
        hideSystemUi()
        // The lifecycle observer restarts the engine after this returns; keep it paused under the menu.
        if (menuOpen) root.post { if (menuOpen) pauseEngine() }
    }

    override fun onPause() {
        // Release held keys before the GL lifecycle observer pauses the emulation core.
        if (::retroView.isInitialized) releaseAllInputs()
        if (inputListenerRegistered) {
            inputManager.unregisterInputDeviceListener(inputDeviceListener)
            inputListenerRegistered = false
        }
        // ON_PAUSE has already been dispatched to GLRetroView here (fragments and lifecycle callbacks run
        // before Activity.onPause), so the GL thread is idle and the core can be touched directly.
        super.onPause()
        enginePaused = false
        if (ready && !quitting && !failed) {
            // GLRetroView's lifecycle observer already paused the surface and Libretro core in super.onPause().
            saveAuto()
        }
    }

    override fun onDestroy() {
        osd.removeCallbacks(achievementPoll)
        super.onDestroy()
        // Start every game from a fresh native state: LibretroDroid and the core are process wide singletons.
        if (isFinishing) Process.killProcess(Process.myPid())
    }

    private fun quit() {
        if (ready && !failed) {
            pauseEngine()
            saveAuto()
        }
        quitting = true
        finish()
    }

    private fun pauseEngine() {
        if (enginePaused || !::retroView.isInitialized) return
        retroView.onPause()
        LibretroDroid.pause()
        enginePaused = true
    }

    private fun resumeEngine() {
        if (!enginePaused) return
        LibretroDroid.resume()
        retroView.onResume()
        enginePaused = false
    }

    // ---- saves (call only while the GL thread is paused) -------------------------------------------

    private fun saveAuto(): Boolean {
        val stateSaved = runCatching {
            val state = retroView.serializeState(false)
            if (state.isEmpty()) {
                Log.e(TAG, "Automatic save state is empty for $key")
                false
            } else {
                val saved = Paths.writeAtomic(Paths.autoState(this, key), state)
                if (!saved) Log.e(TAG, "Failed to write automatic save state for $key")
                saved
            }
        }.getOrElse {
            Log.e(TAG, "Failed to serialize automatic save state for $key", it)
            false
        }

        // Some cores do not expose SRAM. Never replace an existing battery save with empty data.
        val sramSaved = runCatching {
            val sram = retroView.serializeSRAM(false)
            if (sram == null || sram.isEmpty()) {
                true
            } else {
                val saved = Paths.writeAtomic(Paths.sram(this, key), sram)
                if (!saved) Log.e(TAG, "Failed to write SRAM for $key")
                saved
            }
        }.getOrElse {
            Log.e(TAG, "Failed to serialize SRAM for $key", it)
            false
        }

        return stateSaved && sramSaved
    }

    private fun saveSlot() {
        if (Paths.hasAtomicFile(Paths.slotState(this, key, selectedSlot))) {
            AlertDialog.Builder(this)
                .setTitle("Sobrescrever save?")
                .setMessage("O progresso do slot $selectedSlot será substituído.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Sobrescrever") { _, _ -> writeSlot() }
                .show()
        } else writeSlot()
    }

    private fun writeSlot() {
        val ok = runCatching {
            val state = retroView.serializeState(false)
            state.isNotEmpty() && Paths.writeAtomic(Paths.slotState(this, key, selectedSlot), state)
        }.getOrDefault(false)
        if (ok) {
            val image = Paths.slotImage(this, key, selectedSlot)
            val frame = menuFrame
            val written = if (frame != null) runCatching {
                val bytes = ByteArrayOutputStream()
                frame.compress(Bitmap.CompressFormat.PNG, 100, bytes) &&
                    Paths.writeAtomic(image, bytes.toByteArray())
            }.getOrDefault(false) else false
            if (!written) android.util.AtomicFile(image).delete()
        }
        closeMenu()
        showOsd(getString(if (ok) R.string.osd_saved else R.string.osd_save_failed))
    }

    private fun loadSlot() {
        val file = Paths.slotState(this, key, selectedSlot)
        val state = Paths.readAtomic(file)
        if (state == null || state.isEmpty()) {
            showOsd(getString(R.string.osd_no_state))
            return
        }
        val ok = runCatching { retroView.unserializeState(state, false) }.getOrDefault(false)
        closeMenu()
        showOsd(getString(if (ok) R.string.osd_loaded else R.string.osd_load_failed))
    }

    // ---- menu ------------------------------------------------------------------------------------

    private fun openMenu() {
        if (!ready || menuOpen || failed) return
        releaseAllInputs()
        captureMenuFrame()
        pauseEngine()
        menuOpen = true
        updateMenuLabels()
        menu.visibility = View.VISIBLE
        menu.alpha = 0f
        menu.animate().alpha(1f).setDuration(160).start()
        findViewById<View>(R.id.menuResume).requestFocus()
    }

    private fun captureMenuFrame() {
        val generation = ++captureGeneration
        menuFrame = null
        if (android.os.Build.VERSION.SDK_INT < 26 || !retroView.holder.surface.isValid) return
        val width = 240
        val height = (width * retroView.height.toFloat() / retroView.width.coerceAtLeast(1)).toInt().coerceIn(80, 180)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        runCatching {
            PixelCopy.request(retroView, bitmap, { result ->
                if (result == PixelCopy.SUCCESS && generation == captureGeneration) menuFrame = bitmap
                else bitmap.recycle()
            }, Handler(Looper.getMainLooper()))
        }.onFailure { bitmap.recycle() }
    }

    private fun closeMenu() {
        if (!menuOpen) return
        captureGeneration++
        menuFrame = null
        menuOpen = false
        menu.visibility = View.GONE
        resumeEngine()
    }


    private fun showAchievements() {
        val content = runCatching { LibretroDroid.raGetAchievements() }.getOrDefault("")
        val message = if (content.isBlank()) "Nenhum conjunto de conquistas foi carregado para esta ROM. Confirme se o jogo foi identificado e se a conta está conectada." else content
        android.app.AlertDialog.Builder(this)
            .setTitle("Conquistas RetroAchievements")
            .setMessage(message)
            .setPositiveButton("Fechar", null)
            .show()
    }
    private fun updateMenuLabels() {
        menuAspect.setText(if (pixelPerfect) R.string.menu_aspect_pp else R.string.menu_aspect_43)
        menuFilter.setText(if (smooth) R.string.menu_filter_smooth else R.string.menu_filter_sharp)
        val stateFiles = (1..3).map { Paths.hasAtomicFile(Paths.slotState(this, key, it)) }
        menuSlot.text = getString(R.string.menu_slot_selected, selectedSlot)
        listOf(slotOne, slotTwo, slotThree).forEachIndexed { index, view ->
            val slot = index + 1
            val state = Paths.slotState(this, key, slot)
            val date = if (stateFiles[index]) SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(state.lastModified())) else ""
            view.text = if (date.isNotEmpty()) "Slot $slot\n$date" else "Slot $slot\nVazio"
            val image = Paths.slotImage(this, key, slot)
            val bitmap = if (stateFiles[index]) readThumbnail(image) else null
            val drawable = bitmap?.let {
                BitmapDrawable(resources, it).apply {
                    val h = (resources.displayMetrics.density * 38).toInt()
                    val w = (h * it.width.toFloat() / it.height.coerceAtLeast(1)).toInt()
                    setBounds(0, 0, w, h)
                }
            }
            view.setCompoundDrawables(null, drawable, null, null)
            view.alpha = if (slot == selectedSlot) 1f else 0.72f
            view.isSelected = slot == selectedSlot
        }
        menuSaveLabel()
        menuLoad.alpha = if (stateFiles[selectedSlot - 1]) 1f else 0.45f
    }

    private fun readThumbnail(file: File): Bitmap? = runCatching {
        if (!file.isFile || file.length() > 1024 * 1024) return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        if (options.outWidth !in 1..1024 || options.outHeight !in 1..1024) return null
        options.inJustDecodeBounds = false
        BitmapFactory.decodeFile(file.absolutePath, options)
    }.getOrNull()

    private fun menuSaveLabel() {
        findViewById<TextView>(R.id.menuSave).text = getString(R.string.menu_save_slot, selectedSlot)
        menuLoad.text = getString(R.string.menu_load_slot, selectedSlot)
    }

    private fun toggleAspect() {
        pixelPerfect = !pixelPerfect
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(PREF_PIXEL_PERFECT, pixelPerfect).apply()
        runCatching { retroView.updateVariables(*coreVariables()) }
        updateMenuLabels()
    }

    private fun toggleFilter() {
        smooth = !smooth
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(PREF_SMOOTH, smooth).apply()
        runCatching { retroView.shader = shaderConfig() }
        updateMenuLabels()
    }

    private fun showOsd(text: String) {
        osd.removeCallbacks(hideOsd)
        osd.text = text
        osd.animate().alpha(1f).setDuration(150).start()
        osd.postDelayed(hideOsd, 1800)
    }

    // ---- input -----------------------------------------------------------------------------------

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        val down = event.action == KeyEvent.ACTION_DOWN
        val first = down && event.repeatCount == 0

        if (failed || !::retroView.isInitialized) {
            if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_BUTTON_B) {
                if (first) finish()
                return true
            }
            return super.dispatchKeyEvent(event)
        }

        if (menuOpen) {
            when (code) {
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_MODE -> {
                    if (first) closeMenu()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_A -> {
                    if (first) currentFocus?.performClick()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT -> return true
            }
            return super.dispatchKeyEvent(event)
        }

        if (!ready) {
            // Back leaves while loading; game buttons are swallowed; system keys pass through.
            if (code == KeyEvent.KEYCODE_BACK) {
                if (first) finish()
                return true
            }
            return controllerProfiles.mapKey(consoleSystem, code) != null || super.dispatchKeyEvent(event)
        }

        val port = portOf(event)
        if (port < 0) return true // Ignore controllers beyond the four Libretro player ports.
        when (code) {
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_MODE -> {
                if (first) openMenu()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_SELECT -> if (down) selectHeldDevices.add(event.deviceId) else selectHeldDevices.remove(event.deviceId)
            KeyEvent.KEYCODE_BUTTON_START -> if (down) startHeldDevices.add(event.deviceId) else startHeldDevices.remove(event.deviceId)
        }
        if (first && event.deviceId in selectHeldDevices && event.deviceId in startHeldDevices) {
            openMenu()
            return true
        }

        val target = controllerProfiles.mapKey(consoleSystem, code) ?: return super.dispatchKeyEvent(event)
        if (target == ControllerProfiles.UNMAPPED || event.repeatCount > 0) return true
        press(event.deviceId, port, target, down)
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (menuOpen || !ready || !event.isFromSource(InputDevice.SOURCE_JOYSTICK) ||
            event.actionMasked != MotionEvent.ACTION_MOVE) {
            return super.dispatchGenericMotionEvent(event)
        }
        val port = portOf(event.device)
        if (port < 0) return true
        val x = axisToDpad(event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_X))
        val y = axisToDpad(event.getAxisValue(MotionEvent.AXIS_HAT_Y), event.getAxisValue(MotionEvent.AXIS_Y))
        updateAxis(event.deviceId, port, dpadX[port], x, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
        updateAxis(event.deviceId, port, dpadY[port], y, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)
        dpadX[port] = x
        dpadY[port] = y
        updateTrigger(event.deviceId, port, 0, maxOf(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE)), KeyEvent.KEYCODE_BUTTON_L2)
        updateTrigger(event.deviceId, port, 1, maxOf(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS)), KeyEvent.KEYCODE_BUTTON_R2)
        return true
    }

    private fun axisToDpad(hat: Float, stick: Float): Int = when {
        abs(hat) > 0.5f -> if (hat > 0) 1 else -1
        abs(stick) > STICK_DEADZONE -> if (stick > 0) 1 else -1
        else -> 0
    }

    /** Routes analog-stick directions through the same per-console remapping as physical D-pad keys. */
    private fun updateAxis(deviceId: Int, port: Int, previous: Int, next: Int, negativeKey: Int, positiveKey: Int) {
        if (previous == next) return
        fun mapped(value: Int): Int? = if (value == 0) null else
            controllerProfiles.mapKey(consoleSystem, if (value < 0) negativeKey else positiveKey)
                ?.takeIf { it != ControllerProfiles.UNMAPPED }
        mapped(previous)?.let { press(deviceId, port, it, false) }
        mapped(next)?.let { press(deviceId, port, it, true) }
    }

    private fun updateTrigger(deviceId: Int, port: Int, index: Int, value: Float, physicalKey: Int) {
        val down = value > 0.55f
        if (triggerHeld[port][index] == down) return
        val mapped = controllerProfiles.mapKey(consoleSystem, physicalKey)
        if (mapped != null && mapped != ControllerProfiles.UNMAPPED) press(deviceId, port, mapped, down)
        triggerHeld[port][index] = down
    }

    private fun press(deviceId: Int, port: Int, retroKey: Int, down: Boolean) {
        val perDevice = if (down) {
            deviceHeld.getOrPut(deviceId) { SparseIntArray() }
        } else {
            deviceHeld[deviceId] ?: return
        }
        val deviceCount = perDevice.get(retroKey)
        val portCounts = held[port]
        val portCount = portCounts.get(retroKey)
        if (down) {
            perDevice.put(retroKey, deviceCount + 1)
            deviceInputPorts[deviceId] = port
            portCounts.put(retroKey, portCount + 1)
            if (portCount == 0) retroView.sendKeyEvent(KeyEvent.ACTION_DOWN, retroKey, port)
        } else if (deviceCount > 0) {
            if (deviceCount == 1) perDevice.delete(retroKey) else perDevice.put(retroKey, deviceCount - 1)
            if (portCount > 0) {
                if (portCount == 1) {
                    portCounts.delete(retroKey)
                    retroView.sendKeyEvent(KeyEvent.ACTION_UP, retroKey, port)
                } else {
                    portCounts.put(retroKey, portCount - 1)
                }
            }
            if (perDevice.size() == 0) {
                deviceHeld.remove(deviceId)
                deviceInputPorts.remove(deviceId)
            }
        }
    }

    /** Releases only the keys contributed by one disconnected physical device. */
    private fun releaseDeviceInputs(deviceId: Int) {
        selectHeldDevices.remove(deviceId)
        startHeldDevices.remove(deviceId)
        val perDevice = deviceHeld.remove(deviceId) ?: return
        val port = deviceInputPorts.remove(deviceId) ?: return
        val portCounts = held[port]
        for (i in 0 until perDevice.size()) {
            val retroKey = perDevice.keyAt(i)
            val remaining = (portCounts.get(retroKey) - perDevice.valueAt(i)).coerceAtLeast(0)
            if (remaining == 0) {
                portCounts.delete(retroKey)
                retroView.sendKeyEvent(KeyEvent.ACTION_UP, retroKey, port)
            } else {
                portCounts.put(retroKey, remaining)
            }
        }
    }

    private fun releaseAllInputs() {
        for (port in 0 until PORTS) {
            val counts = held[port]
            for (i in 0 until counts.size()) {
                if (counts.valueAt(i) > 0) retroView.sendKeyEvent(KeyEvent.ACTION_UP, counts.keyAt(i), port)
            }
            counts.clear()
            dpadX[port] = 0
            dpadY[port] = 0
            triggerHeld[port][0] = false
            triggerHeld[port][1] = false
        }
        selectHeldDevices.clear()
        startHeldDevices.clear()
        deviceHeld.clear()
        deviceInputPorts.clear()
    }

    private fun portOf(event: KeyEvent) = portOf(event.device)

    /**
     * Input-device removal callbacks are not delivered while this Activity is paused.
     * Reconcile stale IDs on resume so disconnected pads cannot reserve player slots.
     */
    private fun pruneDisconnectedPads() {
        for (index in padPorts.size() - 1 downTo 0) {
            val deviceId = padPorts.keyAt(index)
            if (InputDevice.getDevice(deviceId) == null) {
                val port = padPorts.valueAt(index)
                releaseDeviceInputs(deviceId)
                dpadX[port] = 0
                dpadY[port] = 0
                triggerHeld[port][0] = false
                triggerHeld[port][1] = false
                padPorts.removeAt(index)
            }
        }
    }

    /**
     * Player slot for a device. Remotes and other non-joystick devices always play as player 1.
     * Gamepads take slots in the order they are first used. Android's controllerNumber is not
     * used: TV remotes that register as gamepads take number 1, which pushed a lone Xbox pad to
     * player 2 on the MiTV-AXSO0.
     */
    private fun portOf(device: InputDevice?): Int {
        if (device == null || !device.supportsSource(InputDevice.SOURCE_JOYSTICK)) return 0
        val i = padPorts.indexOfKey(device.id)
        if (i >= 0) return padPorts.valueAt(i)
        // Never merge additional physical controllers into player 4: that would combine inputs.
        if (padPorts.size() >= PORTS) return -1
        val occupiedPorts = (0 until padPorts.size()).map { padPorts.valueAt(it) }.toSet()
        val port = (0 until PORTS).firstOrNull { it !in occupiedPorts } ?: return -1
        padPorts.put(device.id, port)
        return port
    }

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }

    companion object {
        private const val TAG = "ArcadiaPlayer"
        const val EXTRA_KEY = "key"
        const val EXTRA_TITLE = "title"
        const val EXTRA_ROM = "rom"
        const val EXTRA_SYSTEM = "system"

        private const val PREFS = "player"
        private const val PREF_PIXEL_PERFECT = "pixel_perfect"
        private const val PREF_SMOOTH = "smooth"
        private const val PORTS = 4
        private const val MAX_SRAM_BYTES = 16 * 1024 * 1024
        private const val STICK_DEADZONE = 0.5f

        fun intent(context: Context, game: Game): Intent =
            Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_KEY, game.key)
                .putExtra(EXTRA_TITLE, game.title)
                .putExtra(EXTRA_ROM, game.romFile?.absolutePath)
                .putExtra(EXTRA_SYSTEM, game.system.id)
    }
}