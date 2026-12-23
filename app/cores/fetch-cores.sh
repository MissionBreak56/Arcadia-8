#!/usr/bin/env bash
# Fetch the official Android libretro cores for NES (FCEUmm), GBA (mGBA) and SNES (Snes9x).
# Binaries are fetched from the Libretro buildbot and are not committed to the repository.
set -euo pipefail
cd "$(dirname "$0")/.."
BASE="${CORE_BASE:-https://buildbot.libretro.com/nightly/android/latest}"
FORCE="${1:-}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
CORES=(fceumm mgba snes9x)
ABIS=(armeabi-v7a arm64-v8a)
for abi in "${ABIS[@]}"; do
  for core in "${CORES[@]}"; do
    out="src/main/jniLibs/$abi/lib${core}_libretro_android.so"
    if [[ -f "$out" && "$FORCE" != "--force" ]]; then
      echo "have $out"
      continue
    fi
    echo "fetching $core for $abi"
    mkdir -p "$TMP/$abi-$core" "$(dirname "$out")"
    curl -fsSL -o "$TMP/$abi-$core/core.zip" "$BASE/$abi/${core}_libretro_android.so.zip"
    unzip -oq "$TMP/$abi-$core/core.zip" -d "$TMP/$abi-$core"
    found="$(find "$TMP/$abi-$core" -name "${core}_libretro_android.so" -type f | head -n 1)"
    [[ -n "$found" ]] || { echo "missing core binary: $core ($abi)" >&2; exit 1; }
    cp "$found" "$out"
  done
done
( cd src/main/jniLibs && sha256sum */lib*_libretro_android.so ) > cores/SHA256SUMS
cat cores/SHA256SUMS
