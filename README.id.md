# Broady

[![CI status](https://github.com/Eatheun/broady/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Eatheun/broady/actions/workflows/ci.yml) [![Latest release](https://img.shields.io/github/v/release/Eatheun/broady)](https://github.com/Eatheun/broady/releases) [![Licence: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE) [![Android 7.0 or newer](https://img.shields.io/badge/Android-7.0+-green.svg)](docs/UNITS.md)

[English](README.md) | **Bahasa Indonesia** | [Deutsch](README.de.md) | [Español](README.es.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Tiếng Việt](README.vi.md) | [Русский](README.ru.md) | [தமிழ்](README.ta.md) | [日本語](README.ja.md) | [简体中文](README.zh-CN.md)

Diterjemahkan dengan perangkat lunak. Perbaikan sangat diterima.

Broady adalah launcher yang ringan, gratis, dan open source untuk head unit Android di mobil. Layar utama diganti dengan satu dasbor: peta, jam, cuaca, kecepatan, petunjuk belokan dari aplikasi navigasi, pemutar untuk aplikasi musik apa pun, dan empat pintasan.

- Tanpa akun, tanpa iklan, dan tanpa analitik. Broady tidak mengumpulkan apa pun.
- Memerlukan Android 7.0 atau yang lebih baru.
- Tujuh palet warna, untuk siang dan malam, serta tiga tata letak untuk tampilan utama.

Bahasa Inggris sudah ada di aplikasi. Bahasa lain diunduh satu kali saat dipilih, lalu berfungsi tanpa internet. Bahasa bisa diganti di Pengaturan, Bahasa.

![Tampilan utama saat siang dalam tata letak Solid: di atas jam, cuaca, volume, dan kecerahan; di bawahnya speedometer, pemutar, dan empat pintasan sebagai kartu.](docs/screenshots/home-day.png)

## Tangkapan Layar

| | |
|---|---|
| ![Tampilan utama yang sama di malam hari, dengan teks terang di atas hitam.](docs/screenshots/home-night.png)<br>Tampilan utama di malam hari | ![Petunjuk belokan di kiri atas: 300 m, belok kiri di Example Street, dengan panah ke kiri; waktu tiba dan waktu tersisa di samping speedometer.](docs/screenshots/turn.png)<br>Petunjuk belokan |
| ![Tata letak Dock: speedometer dan pemutar di kiri, peta terbuka di kanan, bilah bawah berisi aplikasi favorit.](docs/screenshots/layout-dock.png)<br>Tata letak Dock | ![Tata letak Column: bilah sempit di kiri, speedometer dan pemutar di sampingnya, peta terbuka di kanan.](docs/screenshots/layout-column.png)<br>Tata letak Column |
| ![Halaman Warna dengan tujuh palet warna.](docs/screenshots/colours.png)<br>Tujuh palet warna | ![Halaman Pengaturan dengan tema, speedometer, tata letak, bahasa, ukuran teks, pengurangan gerakan, kontras tinggi, izin, warna, dan lanjutan.](docs/screenshots/settings.png)<br>Pengaturan |

Gambar dari emulator Android 10, tanpa data peta.

## Pemasangan

1. Salin berkas APK ke flashdisk USB. Cara mendapatkannya ada di [Install](README.md#install) (bahasa Inggris).
2. Buka berkas itu di head unit dengan pengelola berkas, lalu pasang.
3. Saat pertama kali dibuka, pilih bahasa lalu lanjutkan dengan tanda panah.
4. Ketuk ketiga izin satu per satu: Jadikan tampilan utama, Lokasi (GPS), dan Akses notifikasi. Setelah itu ketuk Selesai.

## Sebelum berkendara

Saat mobil diparkir, pastikan semuanya masih berfungsi: kamera mundur, telepon lewat Bluetooth, suara, tombol di setir, navigasi, dan tombol Home. Jangan memakai layar saat mobil berjalan. Risiko pemakaian ditanggung sendiri.

## Privasi dan cara mengurungkan

- Setelah lokasi diizinkan, posisi dikirim ke layanan cuaca. Tidak ada sakelar khusus untuk itu.
- Sumber peta di internet juga menerima posisi, jika ada yang diatur.
- **Kembali ke launcher bawaan sebelum menghapus Broady.**
- Apa yang dikirim dan cara mengurungkan semuanya: [Privasi](docs/PRIVACY.md) (bahasa Inggris) dan [Urungkan](docs/UNDO.md) (bahasa Inggris).

## Dokumen (bahasa Inggris)

- [Yang ada di tampilan utama](docs/HOME_SCREEN.md)
- [Bahasa dan aksesibilitas](docs/LANGUAGES.md)
- [Di head unit mana saja Broady dicoba](docs/UNITS.md)
- [Izin dan mengapa izin itu diperlukan](docs/PERMISSIONS.md)
- [Data apa yang keluar dari perangkat](docs/PRIVACY.md)
- [Apa yang diubah Broady pada perangkat dan cara mengurungkan semuanya](docs/UNDO.md)
- [Membuat kartu kustom](docs/CUSTOM_CARDS.md)
- [Warna dan font sendiri](docs/THEMING.md)
- [Tata letak sendiri](docs/LAYOUTS.md)
- [Semua dokumen](README.md#documentation)

## Selengkapnya

- [Penjelasan lengkap, izin, dan privasi](README.md) (bahasa Inggris)
- [Laporkan masalah](https://github.com/Eatheun/broady/issues)
- [Perbaiki terjemahan](CONTRIBUTING.md#languages-to-download) (bahasa Inggris)
- [MIT](LICENSE)
