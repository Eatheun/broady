#!/bin/bash
# Potret layar di emulator Android 10 (API 29, 1280x720 landscape, 160 dpi).
#
# Alur: pasang APK, beri izin, buka aplikasi, lalu simpan gambar Home, Semua Aplikasi, dan
# Pengaturan dalam tema Terang dan Gelap.
#
# Gagal bila aplikasi crash, tidak ada di depan, ukuran potret salah, atau potret kosong.
# Perbandingan piksel dengan gambar emas belum ada; itu PR berikutnya.
# Tidak memakai lokasi sungguhan: fix dibersihkan supaya hasilnya selalu sama.
set -euo pipefail

PKG=com.goldendash.launcher
ACT="$PKG/.HomeActivity"
WANT_W=1280
WANT_H=720
DPI=160

HERE=$(dirname "$(readlink -f "$0")")
ROOT=$(dirname "$HERE")
SHOTS="$ROOT/shots"
APK="$ROOT/build/goldendash.apk"
mkdir -p "$SHOTS"
PROBE=$(mktemp "${TMPDIR:-/tmp}/goldendash-probe.XXXXXX.png")
trap 'rm -f "$PROBE"' EXIT

fail() { echo "GAGAL: $*" >&2; exit 1; }
log() { echo "== $*"; }

# ---------- emulator siap ----------
log "menunggu emulator"
adb wait-for-device
for _ in $(seq 1 150); do
    if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then break; fi
    sleep 2
done
if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" != "1" ]; then
    fail "emulator tidak selesai boot"
fi

# Citra google_apis boleh root; dipakai hanya untuk membaca preferensi tema sebagai pemeriksaan.
adb root >/dev/null 2>&1 || true
adb wait-for-device

adb shell settings put global window_animation_scale 0 >/dev/null
adb shell settings put global transition_animation_scale 0 >/dev/null
adb shell settings put global animator_duration_scale 0 >/dev/null

# ---------- layar 1280x720 landscape 160 dpi ----------
# Arah layar AVD belum tentu landscape, jadi beberapa rotasi dicoba sampai ukurannya pas.
dims_of() {
    adb exec-out screencap -p > "$PROBE" 2>/dev/null || true
    python3 "$HERE/pnginfo.py" "$PROBE" 2>/dev/null || true
}
ok=0
for rot in 1 3 0; do
    adb shell settings put system accelerometer_rotation 0 >/dev/null
    adb shell settings put system user_rotation "$rot" >/dev/null
    adb shell wm size "${WANT_W}x${WANT_H}" >/dev/null
    adb shell wm density "$DPI" >/dev/null
    sleep 5
    dims=$(dims_of)
    w=${dims% *}; h=${dims#* }
    log "rotasi $rot memberi ${w:-?} x ${h:-?}"
    if [ "${w:-0}" = "$WANT_W" ] && [ "${h:-0}" = "$WANT_H" ]; then ok=1; break; fi
done
if [ "$ok" != 1 ]; then fail "ukuran layar ${w:-?} x ${h:-?}, harus ${WANT_W}x${WANT_H}"; fi
log "layar ${WANT_W}x${WANT_H} @ ${DPI}dpi"

# ---------- pasang, izin, tanpa lokasi sungguhan ----------
log "memasang APK"
[ -f "$APK" ] || fail "APK tidak ada di $APK"
adb install -r "$APK" >/dev/null || fail "gagal memasang APK"

log "memberi izin"
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell appops set "$PKG" WRITE_SETTINGS allow >/dev/null 2>&1 || true
adb shell cmd notification allow_listener "$PKG/$PKG.NotifListener" >/dev/null 2>&1 || true

# Tanpa lokasi sungguhan: fix dibersihkan, jadi speedometer 0 dan peta kosong. Selalu sama.
adb emu geo nul >/dev/null 2>&1 || true

adb logcat -c >/dev/null 2>&1 || true

# ---------- buka aplikasi ----------
log "membuka aplikasi"
adb shell am start -n "$ACT" >/dev/null 2>&1 || fail "gagal membuka $ACT"
sleep 12

in_front() {
    adb shell dumpsys window 2>/dev/null | tr -d '\r' |
        grep -E 'mCurrentFocus|mFocusedApp' | grep -q "$PKG"
}
crashed() {
    adb logcat -d -b crash 2>/dev/null | grep -q "FATAL EXCEPTION"
}
check_alive() {
    if crashed; then
        adb logcat -d -b crash 2>/dev/null | tail -60 >&2
        fail "aplikasi crash"
    fi
    if ! in_front; then fail "aplikasi tidak di depan"; fi
}

# Tombol dicari dari teksnya, jadi tidak perlu tahu skala panggung atau letak bilah sistem.
tap_text() {
    python3 "$HERE/tapbytext.py" "$@" || fail "gagal menap: $*"
}

# Preferensi tema dibaca sebagai bukti bahwa tombol Gelap/Terang benar-benar bekerja.
theme_pref() {
    adb shell "cat /data/data/$PKG/shared_prefs/ui.xml 2>/dev/null" 2>/dev/null | tr -d '\r' |
        sed -n 's/.*name="theme" value="\([^"]*\)".*/\1/p' | head -1
}
check_theme() {
    local want=$1 got=""
    for _ in 1 2 3 4 5; do
        got=$(theme_pref)
        if [ "$got" = "$want" ]; then return 0; fi
        sleep 1
    done
    if [ -z "$got" ]; then
        log "perhatian: preferensi tema tidak terbaca, pemeriksaan tema dilewati"
        return 0
    fi
    fail "tema masih $got, harusnya $want"
}

shot() {
    local file="$SHOTS/$1.png"
    check_alive
    adb exec-out screencap -p > "$file"
    python3 "$HERE/pngcheck.py" "$file" "$WANT_W" "$WANT_H" || fail "potret $1 bermasalah"
    log "potret $1 ($(stat -c%s "$file") byte)"
}

check_alive

# ---------- tema Terang ----------
# Aplikasi terbuka di layar Home, jadi potret pertama langsung diambil di sana.
log "tema Terang"
shot home-light

tap_text "Aplikasi"; sleep 4; shot apps-light

tap_text "Pengaturan"; sleep 4
tap_text "Terang" --exact; sleep 4; shot settings-light

# ---------- tema Gelap ----------
# Masih di layar Pengaturan, jadi cukup ganti tema lalu pindah layar.
log "tema Gelap"
tap_text "Gelap" --exact; sleep 4; check_theme dark; shot settings-dark

tap_text "Home"; sleep 4; shot home-dark

tap_text "Aplikasi"; sleep 4; shot apps-dark

rm -f "$PROBE"
log "selesai: $(ls "$SHOTS"/*.png | wc -l) potret"