package com.missionbreak56.arcadia8

/** Supported libretro systems. Core filenames are kept explicit to avoid guessing at runtime. */
enum class ConsoleSystem(
    val id: String,
    val displayName: String,
    val romExtension: String,
    val coreLibrary: String,
) {
    NES("nes", "NES", "nes", "libfceumm_libretro_android.so"),
    GBA("gba", "Game Boy Advance", "gba", "libmgba_libretro_android.so"),
    SNES("snes", "Super Nintendo", "sfc", "libsnes9x_libretro_android.so");

    companion object {
        fun fromId(value: String?): ConsoleSystem = entries.firstOrNull { it.id == value?.lowercase() } ?: NES

        fun fromFileName(name: String): ConsoleSystem? {
            val extension = name.substringAfterLast('.', "").lowercase()
            return when (extension) {
                "nes" -> NES
                "gba" -> GBA
                "sfc", "smc" -> SNES
                else -> null
            }
        }
    }
}`n