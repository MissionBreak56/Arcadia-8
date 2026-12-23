package com.missionbreak56.arcadia8

import android.content.Context
import android.view.KeyEvent
import org.json.JSONObject

/** Per-console controller mappings stored independently for NES, GBA and SNES. */
class ControllerProfiles(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun mapKey(system: ConsoleSystem, physicalKeyCode: Int): Int? {
        val saved = readMappings(system)
        if (physicalKeyCode in saved) return saved[physicalKeyCode]
        return defaultMappings(system)[physicalKeyCode]
    }

    fun setActionMapping(system: ConsoleSystem, retroPadKeyCode: Int, physicalKeyCode: Int) {
        val effective = mappings(system).toMutableMap()
        effective.filterValues { it == retroPadKeyCode }.keys.forEach { effective[it] = UNMAPPED }
        effective[physicalKeyCode] = retroPadKeyCode
        val defaults = defaultMappings(system)
        writeMappings(system, effective.filter { (key, value) -> defaults[key] != value })
    }

    fun physicalKeyForAction(system: ConsoleSystem, retroPadKeyCode: Int): Int? =
        mappings(system).entries.firstOrNull { it.value == retroPadKeyCode }?.key

    fun reset(system: ConsoleSystem) { preferences.edit().remove(keyFor(system)).apply() }
    fun resetAll() { preferences.edit().clear().apply() }
    fun mappings(system: ConsoleSystem): Map<Int, Int> = defaultMappings(system) + readMappings(system)

    private fun readMappings(system: ConsoleSystem): Map<Int, Int> {
        val raw = preferences.getString(keyFor(system), null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                val keys = json.keys()
                while (keys.hasNext()) {
                    val key = keys.next().toIntOrNull() ?: continue
                    put(key, json.optInt(key.toString(), UNMAPPED))
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun writeMappings(system: ConsoleSystem, mappings: Map<Int, Int>) {
        val json = JSONObject()
        mappings.forEach { (physical, target) -> json.put(physical.toString(), target) }
        preferences.edit().putString(keyFor(system), json.toString()).apply()
    }

    private fun keyFor(system: ConsoleSystem) = "mapping_${system.id}"

    private fun defaultMappings(system: ConsoleSystem): Map<Int, Int> = buildMap {
        put(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B)
        put(KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_A)
        put(KeyEvent.KEYCODE_BUTTON_X, when (system) {
            ConsoleSystem.NES -> KeyEvent.KEYCODE_BUTTON_B
            ConsoleSystem.SNES -> KeyEvent.KEYCODE_BUTTON_Y
            ConsoleSystem.GBA -> UNMAPPED
        })
        put(KeyEvent.KEYCODE_BUTTON_Y, when (system) {
            ConsoleSystem.NES -> KeyEvent.KEYCODE_BUTTON_A
            ConsoleSystem.SNES -> KeyEvent.KEYCODE_BUTTON_X
            ConsoleSystem.GBA -> UNMAPPED
        })
        put(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BUTTON_A)
        put(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A)
        put(KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A)
        put(KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_START)
        put(KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START)
        put(KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_SELECT)
        put(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_UP)
        put(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)
        put(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT)
        put(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT)
        put(KeyEvent.KEYCODE_BUTTON_L1, if (system != ConsoleSystem.NES) KeyEvent.KEYCODE_BUTTON_L1 else UNMAPPED)
        put(KeyEvent.KEYCODE_BUTTON_R1, if (system != ConsoleSystem.NES) KeyEvent.KEYCODE_BUTTON_R1 else UNMAPPED)
        put(KeyEvent.KEYCODE_BUTTON_L2, UNMAPPED)
        put(KeyEvent.KEYCODE_BUTTON_R2, UNMAPPED)
        put(KeyEvent.KEYCODE_BUTTON_THUMBL, UNMAPPED)
        put(KeyEvent.KEYCODE_BUTTON_THUMBR, UNMAPPED)
    }

    companion object {
        const val UNMAPPED = -1
        private const val PREFS = "controller_profiles"
    }
}`n