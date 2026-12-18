#!/bin/bash
# Potret layar di emulator Android 10 (API 29, 1280x720 landscape, 160 dpi).
#
# Alur: pasang APK, beri izin, buka aplikasi, lalu simpan gambar Home, Semua Aplikasi, dan
# Pengaturan dalam tema Terang dan Gelap.
#
# Gagal bila aplikasi crash, tidak ada di depan, layarnya bukan yang dimaksud, ukuran potret salah,
# atau potret kosong. Perbandingan piksel dengan gambar emas belum ada; itu PR berikutnya.
# Lokasi emulator dimatikan, jadi cuaca, kota, dan peta langsung tidak ikut mengubah potret. Jam dan
# tanggal tetap mengikuti waktu potret diambil.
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
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 0
adb shell wm size "${WANT_W}x${WANT_H}"
adb shell wm density "$DPI"
applied() { adb shell wm "$1" | tr -d '\r' | sed -n '$s/.*: //p'; }
size=$(applied size)
density=$(applied density)
[ "$size @ $density" = "${WANT_W}x${WANT_H} @ $DPI" ] ||
    fail "layar $size @ ${density}dpi, harus ${WANT_W}x${WANT_H} @ ${DPI}dpi"
log "layar $size @ ${density}dpi"

# ---------- pasang, izin, tanpa lokasi sungguhan ----------
log "memasang APK"
[ -f "$APK" ] || fail "APK tidak ada di $APK"
adb install -r "$APK" >/dev/null || fail "gagal memasang APK"

log "memberi izin"
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION
adb shell appops set "$PKG" WRITE_SETTINGS allow
adb shell cmd notification allow_listener "$PKG/$PKG.NotifListener"

log "mematikan lokasi"
adb shell settings put secure location_mode 0
[ "$(adb shell settings get secure location_mode | tr -d '\r')" = 0 ] || fail "lokasi tidak bisa dimatikan"

adb logcat -c >/dev/null 2>&1 || true

# ---------- buka aplikasi ----------
log "membuka aplikasi"
adb shell am start -n "$ACT" >/dev/null 2>&1 || fail "gagal membuka $ACT"
sleep 12

check_alive() {
    local crash window
    crash=$(adb logcat -d -b crash)
    if grep -qF "Process: $PKG," <<<"$crash"; then
        tail -60 <<<"$crash" >&2
        fail "aplikasi crash"
    fi
    window=$(adb shell dumpsys window)
    if ! grep -qE "mCurrentFocus=.* $PKG/$PKG\.HomeActivity\}" <<<"$window"; then
        grep 'mCurrentFocus' <<<"$window" >&2 || true
        fail "aplikasi tidak di depan"
    fi
}

# Tombol dicari dari teksnya, jadi tidak perlu tahu skala panggung atau letak bilah sistem.
tap_text() {
    python3 "$HERE/tapbytext.py" "$@" || fail "gagal menap: $*"
}

# Preferensi tema dibaca sebagai bukti bahwa tombol Gelap/Terang benar-benar bekerja.
check_theme() {
    local want=$1 xml got=""
    for _ in 1 2 3 4 5; do
        xml=$(adb shell cat "/data/data/$PKG/shared_prefs/ui.xml" || true)
        got=$(sed -n 's/.*<string name="theme">\([^<]*\)<.*/\1/p' <<<"$xml")
        if [ "$got" = "$want" ]; then return 0; fi
        sleep 1
    done
    [ -n "$got" ] || fail "preferensi tema tidak terbaca"
    fail "tema masih $got, harusnya $want"
}

shot() { # shot <nama> <teks yang hanya ada di layar itu>
    local file="$SHOTS/$1.png"
    check_alive
    python3 "$HERE/expecttext.py" "$2" || fail "layar untuk potret $1 salah"
    adb exec-out screencap -p > "$file"
    python3 "$HERE/pngcheck.py" "$file" "$WANT_W" "$WANT_H" || fail "potret $1 bermasalah"
    log "potret $1 ($(stat -c%s "$file") byte)"
}

check_alive

# ---------- tema Terang ----------
# Aplikasi terbuka di layar Home, jadi potret pertama langsung diambil di sana.
log "tema Terang"
shot home-light "Pintasan"

tap_text "Aplikasi"; sleep 4; shot apps-light "Semua Aplikasi"

tap_text "Pengaturan"; sleep 4
tap_text "Terang" --exact; sleep 4; check_theme light; shot settings-light "Posisi menu"

# ---------- tema Gelap ----------
# Masih di layar Pengaturan, jadi cukup ganti tema lalu pindah layar.
log "tema Gelap"
tap_text "Gelap" --exact; sleep 4; check_theme dark; shot settings-dark "Posisi menu"

tap_text "Home"; sleep 4; shot home-dark "Pintasan"

tap_text "Aplikasi"; sleep 4; shot apps-dark "Semua Aplikasi"

log "selesai: $(ls "$SHOTS"/*.png | wc -l) potret"
