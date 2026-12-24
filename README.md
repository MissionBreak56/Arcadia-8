# Arcadia 8

An independent Android TV retro gaming app with NES, Game Boy Advance and Super Nintendo support. Android package: `com.missionbreak56.arcadia8`.
It is made for low end TVs: it runs well on a 32 bit, 1 GB RAM, GLES 2.0 only television.

## Original project and attribution

Arcadia 8 is based on **Retro**, an original Android TV retro gaming app created by **Udhaykumar Bala**. The project began from the upstream source and has since been substantially modified and expanded into a multi-system application, including NES, Game Boy Advance and Super Nintendo support, an expanded ROM library and explorer, controller profiles, and additional save-state and library features.

- **Original project:** [udhaykumarbala/tv-vibehack-retro](https://github.com/udhaykumarbala/tv-vibehack-retro)
- **Original author:** [Udhaykumar Bala](https://github.com/udhaykumarbala)
- **Original license:** GNU General Public License v3.0 (GPL-3.0). The Arcadia 8 derivative remains under GPL-3.0; see [LICENSE](LICENSE) and the [upstream license](https://github.com/udhaykumarbala/tv-vibehack-retro/blob/main/LICENSE).

Arcadia 8 is an independent derivative project, not the official upstream repository. The original project and its author are credited here; changes made in Arcadia 8 are separate from the original author's work.

## What it does

- **Library**: a hero area for the focused game and separate shelves for **Continue**, **NES**, **Game Boy Advance**, **Super Nintendo** and **Favourites**.
  Pitch black background, Outfit type, an ambient glow in the focused game's colour and one glass
  highlight that springs between tiles.
- **Free homebrew catalog**: games listed in `catalog/nes.json` show a **Get** label. Press A to download
  the game from its author's own download link; the file is checked against the catalog's SHA-256 before it
  is stored in app private storage.
  Games hosted on itch.io are fetched the way the page's Download button does it (an empty POST returns a
  short lived signed link), only when you ask, with a back off when itch.io rate limits. If the file no longer
  matches the catalog checksum (the author uploaded a new build), it is shown as "Updated by author, not
  verified" and is not installed. Installed catalog games are checked again before every launch.
- **Your own files**: `.nes`, `.gba`, `.sfc` and `.smc` files are scanned from `/sdcard/Roms/NES/`, `/sdcard/Roms/GBA/` and `/sdcard/Roms/SNES/`. The built-in TV-friendly file explorer also browses internal/shared storage, opens Downloads, imports individual ROMs and extracts compatible ROMs from ZIP files.
- **Built in players**: [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) with FCEUmm for NES, mGBA for GBA and Snes9x for SNES. Three manual save-state slots, battery saves and automatic resume are available per game.

## Controls

### Library

| Action | Xbox controller | TV remote |
| --- | --- | --- |
| Move | D-pad or left stick | D-pad |
| Play / Get | A | OK |
| Favourite | Y | Menu, or hold OK |
| Back / exit | B | Back |

### In game

The default mapping follows a Nintendo-style layout. Open **Controller setup** in the library to remap physical buttons and analog-stick directions. Profiles are saved separately for NES, GBA and SNES.

| NES | Xbox controller | TV remote |
| --- | --- | --- |
| D-pad | D-pad or left stick | D-pad |
| A | B or Y | OK |
| B | A or X | |
| Start | Start (Menu button) | Menu |
| Select | Select (View button) | |
| In-game menu | Guide, or Select + Start together | Back |

Each additional controller plays as the next player (player 2 is the second pad).

The in-game menu has **Resume**, a selector for three independent save slots, **Save state**, **Load state**, **Reset**, **Aspect** (NES only), **Filter** and **Quit to library**. Leaving a game in any way (Quit, Home,
switching apps) saves an automatic state; the game's tile then says **Continue**.

### Display

NES display settings retain the original 4:3 and pixel-perfect modes. GBA and SNES use their core defaults.

## Known limitations

- **RAR downloads are not supported.** Sir Ababol is only distributed as a RAR archive, and the available
  pure Java RAR readers carry the UnRAR license restriction, which does not fit GPL-3.0. The game is listed
  with a link to the author's page: download it there and copy the `.nes` to `/sdcard/Roms/NES/`. Its
  checksum matches the catalog entry, so it then appears as installed.
- itch.io downloads use the same endpoint as the site's Download button, which is not a documented API. It may
  rate limit or change.

## Standalone app

Arcadia 8 is independent and starts from the Android TV launcher through its own `LEANBACK_LAUNCHER` activity. It has no runtime dependency on tv-vibehack.

### Verifying a release APK

Before installing a release APK, check that it is the published file and that it is signed with Retro's release
key. Each release lists the APK's SHA-256 and the signer digest in its release notes.

```sh
shasum -a 256 retro-release.apk                 # or: sha256sum retro-release.apk
apksigner verify -print-certs retro-release.apk  # from the Android SDK build-tools
```

The debug APK produced in this working copy is signed with the PC's existing Android debug key. It is not a release build and must not be treated as an official signed release.

## Legal policy

- **No commercial ROMs.** This project does not ship, link to or help find copyrighted games.
- The catalog only lists **free homebrew** whose authors allow free distribution. Catalog downloads come from each author's own `download_url` and are verified against the checksum in the catalog. Each entry records its license and source page.
- You can add **your own dumps** of cartridges you own to `/sdcard/Roms/NES/`, `/sdcard/Roms/GBA/` and `/sdcard/Roms/SNES/`.
- Personal ROM dumps are local data and must not be committed or redistributed. ROM files are intentionally excluded from this source repository; import your own legally obtained files into the app.

## Repository layout

```
LICENSE                 GPL-3.0
catalog/*.json           per-console game catalogs (metadata only), bundled into the APK at build time when present
app/                    the Android app (Gradle project)
  cores/fetch-cores.sh  downloads FCEUmm, mGBA and Snes9x for both Android ABIs
  cores/SHA256SUMS      checksums of the native cores used by the last build
```

### Catalog schema

Each `catalog/<system>.json` is an array (or `{"games": [...]}`) of objects. GBA and SNES catalogs are currently empty; local ROM scanning is supported for both.

`id`, `title`, `author`, `year`, `genre`, `players`, `description`, `license`, `redistribution`,
`source_page`, `download_url`, `zip_entry` (optional: the `.nes` inside a zip download), `rom_sha256`,
`rom_crc32`, `mapper`, `cover_url`.

## Building

Requirements: JDK 17 and the Android SDK (platform 34, build tools 34).

```sh
cd app
cores/fetch-cores.sh            # fetch all three cores for armeabi-v7a and arm64-v8a
./gradlew assembleDebug         # app/build/outputs/apk/debug/retro-debug.apk
```

Install with `adb install -r`.

Debug builds use the existing Android user debug key at `~/.android/debug.keystore`. Release builds (`./gradlew assembleRelease`) are signed
with a private key that is not part of this repository. Point the build at it with `app/keystore.properties`
(ignored by git):

```properties
storeFile=/path/outside/the/repo/release.jks
storePasswordFile=/path/outside/the/repo/release.password
keyAlias=retro-release
```

or with the `RETRO_RELEASE_STORE_FILE`, `RETRO_RELEASE_STORE_PASSWORD_FILE` and `RETRO_RELEASE_KEY_ALIAS`
environment variables. A release build without them stops with an error instead of producing an APK signed
with another key.

The APK contains FCEUmm, mGBA and Snes9x native cores for `armeabi-v7a` (32-bit ARM) and `arm64-v8a`.

## Tested device

Validated on a TCL 43S615-class Android TV (Android 11, 32-bit ARM) over wireless ADB: installation, library launch, GBA and SNES game launch/rendering, three GBA save-state slots (create and load), library navigation, file explorer, and controller-settings screen. Physical gamepad remapping and NES playback still require hands-on controller/ROM validation.

## Credits

- **Original application:** [Retro / tv-vibehack-retro](https://github.com/udhaykumarbala/tv-vibehack-retro), created by [Udhaykumar Bala](https://github.com/udhaykumarbala). Arcadia 8 is a modified derivative of this project.

- [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) by Filippo Scognamiglio, GPL-3.0: the libretro
  frontend that powers Lemuroid.
- [FCEUmm](https://github.com/libretro/libretro-fceumm), [mGBA](https://github.com/libretro/mgba) and [Snes9x](https://github.com/libretro/snes9x) libretro cores, built by the [Libretro buildbot](https://buildbot.libretro.com/).
- [Outfit](https://github.com/Outfitio/Outfit-Fonts) typeface, SIL Open Font License 1.1
  (see `app/FONT-LICENSE-OFL.txt`).
- Visual design and the glass highlight are adapted from
  [tv-vibehack](https://github.com/Gathin23/tv-vibehack) by Gathin23 (MIT).
- Every catalog game belongs to its author; see each entry's `license` and `source_page`.

## License

GPL-3.0. See [LICENSE](LICENSE).
