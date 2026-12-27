# Broady

[English](README.md) | **Bahasa Indonesia**

Broady adalah launcher yang ringan, gratis, dan open source untuk head unit Android mobil. Launcher
ini menggantikan layar home bawaan dengan satu dasbor: peta selebar layar; jam, cuaca, serta
tombol volume dan kecerahan di bagian atas; dan, melayang di atas peta, speedometer GPS, petunjuk
belokan dari aplikasi navigasi, kartu pemutar untuk aplikasi musik apa pun, serta empat pintasan
pilihan Anda. Semuanya bisa dijangkau dengan jempol tanpa membuka aplikasi lain.

Awalnya ini adalah fork dari [GoldenDash](https://github.com/agungpmbd/goldendash) karya agungpmbd.
Fork dan sejarahnya dipertahankan; proyek ini adalah bersih-bersih dan arah baru, bukan penulisan
ulang.

- Ditulis dengan Java murni. Tanpa library, tanpa Gradle, tanpa Kotlin. APK-nya 215 KB.
- Butuh Android 7.0 atau lebih baru. Home dan Pengaturan memenuhi layar landscape apa pun, tanpa
  letterbox; Semua Aplikasi dirancang untuk layar 1280x720, terskala, dan memakai seluruh lebar layar
  yang lebih lebar.
- Tanpa akun, tanpa iklan, tanpa analitik, dan tanpa server sendiri.
- Berlisensi MIT.

## Kondisi sekarang

Ini versi 0.3.0. Layar home sudah berfungsi, dan satu keluarga head unit punya penanganan khusus.
Uji unit mencakup kelas-kelas aturan murni yang didaftar di
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#what-is-tested); layarnya sendiri diperiksa dengan
tangkapan layar dari emulator Android 10 di CI. Antarmukanya default English, dan Bahasa Indonesia
adalah terjemahan pertamanya; lihat
[Bahasa dan aksesibilitas](#bahasa-dan-aksesibilitas) di bawah. Belum ada rilis yang dipublikasikan,
jadi build APK dari sumbernya.

Kode sudah dipecah menjadi `core`, `ui`, `cards`, `units`, dan `arcade`, di samping kit komponen di `kit/`, dan kode khusus head unit berada di
satu tempat, yaitu `units`; [docs/ADDING_A_UNIT.md](docs/ADDING_A_UNIT.md) menjelaskan cara menambah
head unit lain. Tema dan kartu khusus sudah dibangun: tema dan tata letak Home berasal dari berkas, dan
kartu khusus adalah HTML, CSS, dan JavaScript dalam satu folder, dengan formatnya di
[docs/CUSTOM_CARDS.md](docs/CUSTOM_CARDS.md). Visi, prinsip, dan cakupan Broady ada di
[docs/VISION.md](docs/VISION.md).

## Apa yang ada di layar home

Nama di bawah adalah label layar dalam Bahasa Indonesia; bahasa antarmuka adalah pilihan di Pengaturan,
seperti dijelaskan di [Bahasa dan aksesibilitas](#bahasa-dan-aksesibilitas).

| Kartu | Fungsinya |
|---|---|
| Bilah | Satu-satunya bilah Home, di tepi yang disebut tata letaknya, di bagian atas pada tata letak bawaan: Home, Maps, musik, Semua Aplikasi, dan Pengaturan sebagai ikon, jam dan tanggal, cuaca saat ini, tombol Volume dan Kecerahan, serta status WiFi dan Bluetooth. Tata letak juga boleh memberinya favorit, aplikasi yang sama dengan urutan yang sama seperti kartu Pintasan, serta tombol minus dan plus untuk volume, seperti pada Dock. Cuaca dari [Open-Meteo](https://open-meteo.com) (gratis, tanpa API key), diperbarui paling sering setiap 30 menit atau saat Anda bergerak lebih dari 10 km, dan tidak lagi ditampilkan setelah berumur 3 jam. |
| Volume dan kecerahan | Tombol Volume dan Kecerahan di bilah masing-masing menampilkan levelnya dan membuka slider tinggi untuk digeser. Ketukan di sampingnya menutupnya. Ketukan pada slider menggeser level selangkah ke arah ketukan, dan geseran dimulai dari level saat ini, jadi level tidak pernah melompat. Keduanya ikut berubah bila diatur dari tempat lain, dari knob, tombol setir, atau sistem. Tombol minus dan plus di bilah menggeser volume selangkah yang sama untuk setiap ketukan. Di head unit NWD, Broady meminta volume asli ke firmware, seperti slider bawaan unit, satu level demi satu level, dan tidak mengubahnya selama panggilan. Ini belum diuji di unitnya. |
| Peta | Peta memenuhi layar dan kartu-kartu melayang di atasnya; di Column peta menjadi kartu sendiri di samping kartu lain. Peta berpusat di posisi Anda, dengan penanda mobil, dan posisi terakhir disimpan, sehingga peta menampilkannya begitu unit menyala, bahkan saat GPS mati. Broady tidak membawa tile peta: tanpa sumber tile, peta berupa latar polos dengan warna peta dari tema dan penanda mobil. Dengan sumber yang Anda atur di `tiles.json` (lihat di bawah), peta menampilkan tile itu, diredam dengan warna tema. Peta hanya digambar ulang saat gambarnya berubah, jadi mobil yang parkir tidak memakan frame peta. |
| Belokan | Petunjuk belokan dari notifikasi Google Maps, Waze, Sygic, atau OsmAnd, tampil selama navigasi berjalan. Ketuk untuk membuka aplikasi navigasi. Garis rute Google Maps tidak bisa digambar: Android tidak mengizinkan launcher menampilkan layar aplikasi lain. |
| Kecepatan | Kecepatan dari GPS pada cincin 0-140 km/j, dengan angkanya dalam km/j atau mph sesuai pilihan di Pengaturan. Bila sinyal GPS hilang (terowongan, basement), yang tampil adalah tanda pisah di cincin kosong, bukan 0 atau angka lama. Di sebelahnya ada keterangan perjalanan dari aplikasi navigasi. Ketuk untuk membuka aplikasi navigasi, atau, tanpa akses notifikasi, halaman Android untuk mengizinkannya. |
| Pintasan | Empat ikon aplikasi dalam grid 2x2 selebar kartunya, dengan ruang untuk namanya. Ketuk bilah judulnya untuk melipat atau membukanya lagi. Ketuk pensil, atau tekan lama sebuah ikon, untuk menggantinya. Slot yang belum terisi jatuh ke aplikasi yang cocok di unit. Enam bisa disimpan: aplikasi yang Anda pilih ditampilkan lebih dulu dari slot yang belum terisi, sesuai urutan penyimpanannya, dan yang tidak muat tetap tersimpan. Kosongkan salah satu yang tampil untuk memunculkannya, atau lihat keenamnya lewat Tambahkan ke Pintasan di Semua Aplikasi, yang menandai pintasan yang tidak ada di kartu Pintasan. |
| Pemutar | Sampul album, judul, artis, progres, dan tombol sebelumnya/putar/berikutnya untuk aplikasi apa pun yang memuat media session (Spotify, YouTube Music, radio, dan sebagainya). Tombol suka muncul bila aplikasi pemutarnya menyediakannya. Saat tidak ada pemutar yang terbuka, tombol sebelumnya, putar, berikutnya, dan Musik masing-masing membuka aplikasi yang terakhir memutar musik, atau pemutar cadangan bila tidak ada yang tercatat. |

Semua Aplikasi, Pengaturan, dan arcade membawa bilah yang sama, di tepi yang sama dengan item yang sama, jadi
hanya ada satu cara berpindah. Pengaturan meletakkan bilah di tepi awal di kiri atau kanan.

Semua Aplikasi menampilkan paling banyak enam aplikasi yang terakhir dibuka, lalu sisanya A-Z, dalam
grid 6x2 yang bisa digeser per halaman. Ada tab Semua, Navigasi, Media, dan Sistem, mini player, dan
menu Atur yang bisa mengurutkan menurut paling sering dibuka serta mengembalikan aplikasi tersembunyi.
Tekan lama sebuah ikon untuk menambahkannya ke pintasan, membuka info aplikasi, atau menyembunyikannya.
Pencarian hanya bisa dipakai selama GPS menyatakan mobil diam: pencarian mati selama mobil bergerak
dan selama kecepatan tidak diketahui, misalnya di terowongan atau saat lokasi mati. Nama ditemukan dengan
atau tanpa aksennya.

Pengaturan memuat tema: Terang, Gelap, atau Otomatis, yang gelap dari matahari terbenam sampai
terbit di posisi GPS terakhir, dihitung di headunit tanpa jaringan, dan dari pukul 18.00 sampai
06.00 selama posisi belum ada. Otomatis juga gelap setiap kali mode malam Android menyala, yang
dinyalakan sebagian headunit bersama lampu utama; belum ada headunit yang diperiksa melakukannya. Ia
juga memuat tata letak Home, di satu halaman dengan pratinjau masing-masing dan sisi bilahnya (kiri atau
kanan) untuk tata letak dengan bilah di samping, speedometer (km/h, mph, atau mati), pilihan ukuran teks,
kontras tinggi, kurangi gerakan, dan bahasa yang dijelaskan di [Bahasa dan
aksesibilitas](#bahasa-dan-aksesibilitas), serta Izin, yang membuka halaman dengan satu baris untuk
setiap izin yang Anda berikan sendiri, statusnya, dan tombol untuk memberikan atau mencabutnya. Di layar
1280x720 tiap halaman muat tanpa digulir.

Sakelar Lanjutan, di halaman terakhir, mati secara bawaan. Halaman itu punya baris Kartu kustom,
yang bila ditekan lama mematikan semua berkas kustom, baris Arcade, baris Mode pengembang yang melewati persetujuan
kartu sampai mulai ulang berikutnya, baris Debugging USB yang memberi peringatan selama USB debugging
menyala, dan laporan unit. Selama sakelar itu mati, baris-barisnya bisa dibaca tetapi tidak bisa dipakai, kecuali
Debugging USB selama masih menyala, supaya selalu bisa dimatikan. Selama mati juga, tidak ada [kartu kustom](docs/CUSTOM_CARDS.md) yang dimuat;
berkas dan persetujuannya tetap disimpan. Unit yang sudah punya kartu yang disetujui atau folder kartu
sebelum sakelar ini ada mulai dengan sakelar menyala.

Baris Arcade menaruh tombol arcade di bilah, tepat setelah Semua Aplikasi, atau ubin di Semua Aplikasi bila
bilahnya tidak muat. Arcade berisi tiga gim kecil untuk penumpang: Tukar Permata (jajarkan tiga), Pecah Bata,
dan Tabung Cairan. Gim yang ditinggalkan menunggu dan bisa dilanjutkan nanti. Gimnya berjalan pada kecepatan
berapa pun, dengan belokan berikutnya di sampingnya selama rute menyala. Pengemudi juga melihat layar ini, jadi
periksa aturan tentang gim di dalam mobil di tempat Anda berkendara. Tidak ada bagian arcade yang dimuat sebelum
dibuka; [docs/ARCADE.md](docs/ARCADE.md) menjelaskan cara kerjanya dan cara menambah gim.

Baris Kartu kustom juga bisa dipakai, dengan Lanjutan mati, selama mode pemulihan menyala: setelah tiga kali
crash dalam sepuluh menit, Broady mematikan semua berkas kustom, termasuk tema, tata letak, dan tile
peta Anda, dan sakelar di baris itu menyalakannya lagi.

Setelah baru dipasang, sebuah kartu awal di atas Home meminta tiga hal yang dibutuhkan Home: menjadi
tampilan utama, lokasi, dan akses notifikasi. Masing-masing satu ketukan di kartu, lalu konfirmasi
dari Android sendiri, dan Selesai menutup kartu, sehingga Home siap setelah empat ketukan di Broady.
Kartu itu juga menawarkan tiga tata letak Home, masing-masing dengan pratinjau: Solid, dengan satu bilah di
atas; Dock, dengan bilah di bawah berisi aplikasi favorit Anda; dan Column, dengan semuanya di sisi
pengemudi di samping peta yang terbuka. Satu ketukan memasangnya di Home, dan Tata letak di Pengaturan
menggantinya nanti.
Bila kemudian Android mencabut salah satu dari ketiganya,
kartu itu muncul sekali lagi, dan Selesai membiarkannya.

Broady hadir dalam tujuh palet: Batu, Tanah liat, Madu, Pakis, Danau, Senja, dan Ceri, masing-masing untuk siang,
malam, dan kontras tinggi. Warna di Pengaturan menampilkan Home kecil dalam tiap palet, dan satu ketukan
memasangnya di semua layar.

Tampilan itu sendiri dikirim sebagai berkas-berkas kecil dan bukan sebagai angka di dalam kode:
`res/raw/palettes.css` untuk warna, dan sebuah berkas tata letak untuk bilah, latar,
dan kartu Home, yang diletakkan pada grid yang memenuhi layar. Setiap head unit dapat diberi warna dan huruf
sendiri dengan `theme.css` di `Android/data/io.github.eatheun.broady/files`, dan tata letak sendiri di folder
`layouts` di dalamnya, yang lalu ditawarkan Tata letak di Pengaturan di samping ketiganya. Tanpa berkas itu, atau bila
rusak, hanya paletnya yang dipakai, dan tata letak yang rusak atau tidak muat di layar kembali ke
Column, alih-alih menghentikan peluncur. [docs/THEMING.md](docs/THEMING.md) dan
[docs/LAYOUTS.md](docs/LAYOUTS.md) (dalam bahasa Inggris) memuat setiap aturan dan isian beserta contohnya,
serta cara menambahkan CSS dan skrip Anda sendiri.

Tile peta datang dari berkas ketiga di folder itu, `tiles.json`, yang menyebut penyedia tile pilihan
Anda, dengan kunci Anda sendiri bila perlu, atau tile yang Anda simpan di unit. Broady tidak membawa
sumber tile maupun kunci. Lihat [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#map-tiles) untuk isi
berkas itu.

## Bahasa dan aksesibilitas

Aplikasi ini membawa dua bahasa: English (default) dan Bahasa Indonesia. Di Pengaturan, baris
Bahasa membuka sebuah halaman: ikuti locale unit itu sendiri, atau pilih satu bahasa menurut namanya
sendiri. Tanggal dan pengurutan aplikasi mengikuti locale yang dipilih. Format waktu, 12 atau 24 jam,
mengikuti unit. Satuan kecepatan mulai dari wilayah yang diatur di unit itu sendiri - mph di Amerika
Serikat, Britania Raya, Liberia, dan Myanmar, km/j di tempat lain - dan pilihan di Pengaturan selalu
menang. Bahasa kanan-ke-kiri mencerminkan tata letak. Bilah di tepi awal
tetap di sisi yang dipilih di Pengaturan, dan peta, speedometer, serta kontrol pemutar tetap pada
arahnya.

Pengaturan juga memuat pilihan aksesibilitas: ukuran teks (normal atau lebih besar), tema kontras
tinggi untuk sinar matahari terang, dan kurangi gerakan. Setiap kontrol yang tidak punya teks yang
terbaca membawa deskripsi lisan, jalur level volume dan kecerahan dikenali sebagai kontrol
adjustable yang benar beserta nilainya, dan Broady menata layarnya sendiri dengan teks minimal 24 unit
serta target sentuh minimal 76 unit, termasuk dialog dan pesannya (pertanyaan yang terlalu panjang untuk layar memakai
teks lebih kecil, minimal 16 unit, dan baris kredit penyedia ubin peta tetap berupa tulisan kecil), satu unit adalah satu piksel pada layar 1280x720 dengan 160 dpi. Dengan tata letak format 2, seperti semua tata letak
bawaan Broady, Home dan bilahnya mempertahankan ukuran itu di layar mana pun, begitu juga Pengaturan. Semua Aplikasi
dan Home format 1 ditata untuk 1280x720 lalu diskalakan agar muat, jadi di layar dengan
unit lebih sedikit, misalnya 1024x600, keduanya tampil lebih kecil. Pemeriksaan otomatis mencakup
terjemahan, deskripsi lisan, ukuran teks serta target di Home, dan ukuran target di dua halaman Pengaturan,
yang pertama dan Lanjutan. Pemeriksaan ukuran Home mengukur
Home format 1 dalam unit panggung 1280x720, sebelum diskalakan, jadi Home format 1 yang tampil lebih
kecil di layar seperti itu tetap lolos. Pemeriksaan dengan pembaca layar
di head unit nyata masih harus dilakukan, jadi anggap aksesibilitas belum diperiksa sepenuhnya.

README ini tersedia dalam bahasa yang sama: berkas ini berbahasa Indonesia dan
[README.md](README.md) berbahasa Inggris. Menambah bahasa - untuk aplikasi maupun README - adalah
langkah salin satu berkas, terjemahkan, tambahkan satu tautan, yang dijelaskan di
[CONTRIBUTING.md](CONTRIBUTING.md#adding-a-language).

## Unit mana yang didukung

Broady butuh Android 7.0 atau lebih baru (`minSdkVersion 24`) dan menargetkan Android 10. Posisi
ditulis dalam unit, masing-masing satu piksel independen-kerapatan kecuali layar jadi lebih kecil dari
1024x600 unit, atau lebih besar dari 1600x900 di kedua arah. Tata letak Home memenuhi layar pada sebuah
grid, dan Pengaturan juga memenuhinya; Semua Aplikasi ditulis untuk 1280x720 unit dan diskalakan agar muat, selebar seluruh layar.

| Unit | Status |
|---|---|
| Emulator Android 10, 1280x720 | Diperiksa otomatis: CI mem-build aplikasi, menjalankan uji unit dan pemeriksaan string, gagal bila ada kontrol tanpa deskripsi lisan, dan mengambil tangkapan layar Home, Semua Aplikasi, Pengaturan, dan arcade dalam English, Bahasa Indonesia, bahasa uji kanan-ke-kiri, tema gelap, pada ukuran teks terbesar, dan dengan kontras tinggi di setiap pull request. CI juga membuka setiap tata letak Home pilihan pada 1280x720, 1280x672, dan 1024x600, dan gagal bila dua kontrol bertumpuk. |
| Unit dengan firmware NWD K2401 | Firmware tempat kode khusus head unit ditulis. Satu-satunya yang punya penanganan khusus saat ini. |
| Head unit Android lain | Tidak ada kode khusus unit yang berlaku, jadi ia mendapat jalur Android generik: pilihan Home app standar dan volume Android standar. Belum diuji. |

Broady sendiri sejauh ini sudah dicoba di satu head unit, yaitu baris pertama di bawah. Laporan
lainnya dibuat untuk GoldenDash, sebelum fork:

| Unit | Dicoba dengan | Laporan |
|---|---|---|
| NWD K2401, 1280x720 | Broady 0.3.0, 2026-12-25 | Home, Semua Aplikasi, dan Pengaturan terbuka, kecerahan mengubah layar, dan Home membawa kembali Broady dari aplikasi lain. Permintaan volume yang baru belum diuji di unitnya. |
| Audioteq AQ-A9 (NWD K2401) | GoldenDash | Home, pemutar, petunjuk belokan, dan kecerahan diuji. Volume belum diuji. |
| Peerless AI Box (Cello Audio) | GoldenDash | Dilaporkan berfungsi oleh pengguna. |

Penanganan NWD mencakup dua hal: memilih launcher saat boot dan mengatur volume asli unit
lewat permintaan volume milik firmware. Kode khusus head unit berada di satu paket, `units`, dan
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#units) menyebut di mana masing-masing bagian berada;
[docs/ADDING_A_UNIT.md](docs/ADDING_A_UNIT.md) adalah panduan untuk unit lain.

Laporan dari head unit lain diterima. Pengaturan, Lanjutan punya baris Laporan unit dengan tombol Salin yang menaruh
ringkasan headunit sebagai teks biasa di papan klip, tanpa lokasi, akun, atau detail jaringan di
dalamnya. [Buka issue](https://github.com/Eatheun/broady/issues) dengan laporan itu, model unit,
ukuran layar, dan versi Android, dan keluarkan apa pun yang privat - lihat
[CONTRIBUTING.md](CONTRIBUTING.md).

## Build

Anda butuh JDK (17 atau lebih baru), Android SDK dengan `build-tools` dan satu `platforms/android-*`
terpasang, perintah `zip`, `openssl`, dan `perl`, serta `adb` di PATH untuk memasang. Arahkan `ANDROID_HOME`
ke SDK.

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh          # -> build/broady.apk
./test.sh           # jalankan pemeriksaan kode sumber, unduh JUnit yang dipin, lalu jalankan uji unit
```

`build.sh` menjalankan aapt2, javac, R8, zip, zipalign, dan apksigner langsung. Tanpa Gradle dan
tanpa wrapper untuk diunduh. [CONTRIBUTING.md](CONTRIBUTING.md#test) menjelaskan uji unit.

### Penandatanganan

Build rilis mengambil keystore dan file sandi dari environment:

```bash
BROADY_KEYSTORE=/path/to/broady.jks BROADY_KEYSTORE_PASS_FILE=/path/to/pass.txt ./build.sh
```

Keduanya harus diset bersama, dan kedua berkas harus ada; menyet salah satu saja, atau menyebut
berkas yang tidak ada, menghentikan build dengan pesan yang jelas. Sandi dibaca ke environment dan
tidak pernah dicetak.

Bila kedua variabel tidak diset, `build.sh` membuat kunci pengembangan sementara di bawah `.keys/`
(diabaikan oleh git) supaya build selalu bisa jalan, dan dinyatakan dengan jelas bahwa itu bukan
kunci rilis. APK yang ditandatangani dengan kunci itu tidak bisa memperbarui aplikasi yang terpasang
dengan kunci rilis.

Cadangkan keystore rilis Anda. Tanpa kunci yang sama, APK baru tidak bisa memperbarui aplikasi yang
sudah terpasang.

Versinya ada di berkas `version`. [docs/RELEASING.md](docs/RELEASING.md) (dalam bahasa Inggris) menjelaskan cara membuat
dan memublikasikan rilis.

## Pasang

Dari USB stick, tanpa komputer:

1. Salin `build/broady.apk` ke stick.
2. Di head unit, buka APK dengan file manager, ketuk INSTALL, lalu OPEN. Izinkan pemasangan dari
   sumber tidak dikenal bila ditanya.
3. Di kartu awal, ketuk tombol di setiap baris dan konfirmasi di layar Android sendiri: Jadikan
   tampilan utama, supaya Broady tampil setiap kali unit menyala; Lokasi; dan Akses notifikasi, untuk
   kartu pemutar dan petunjuk belokan. Lalu ketuk Selesai.
4. Buka Pengaturan, Izin di Broady dan gunakan baris Ubah kecerahan layar, supaya pengatur kecerahan
   berlaku untuk seluruh sistem. Halaman itu juga punya baris untuk setiap izin yang Anda lewati di
   kartu.
5. Dengan mobil terparkir, jalankan pemeriksaan di [Sebelum menyetir](#sebelum-menyetir) di bawah.

Bila terpasang aplikasi home lain yang tidak bisa berjalan sebelum Android membuka kunci unit, Android
mungkin menanyakan aplikasi home sekali setiap kali unit dinyalakan ulang: pilih Broady dan "Always".
Bila pertanyaan itu tertutup tanpa jawaban, Android menanyakannya lagi saat tombol HOME ditekan
berikutnya; pilih keduanya lagi. Menghapus aplikasi itu menghindari pertanyaan tersebut.

Pada firmware NWD, unit memilih launcher-nya dari properti `persist.nwd.launcher.default` saat
boot, bukan dari pilihan Home Android, jadi sampai Anda menjadikan Broady tampilan utama, ia kembali
ke launcher bawaan setiap kali mobil menyala. Tombol di baris "jadikan tampilan utama" mengubah
properti itu lewat ADB unit sendiri, tanpa komputer:

1. Nyalakan USB debugging: Pengaturan Android, Tentang perangkat, ketuk Nomor build tujuh kali,
   lalu Opsi pengembang, USB debugging.
2. Ketuk tombol di baris itu di Pengaturan Broady, Izin.
3. Saat "Allow USB debugging?" muncul, centang "Always allow", lalu ketuk OK.

Bila pesan menyebut port 5555 (umum di Android 11 dan setelahnya), unit belum membuka ADB-nya untuk
aplikasi. Dari komputer yang sudah menjangkau unit lewat ADB, baik lewat kabel USB maupun wireless
debugging, jalankan `adb tcpip 5555` sekali lalu ketuk tombolnya lagi, atau jalankan
`./build.sh install` sebagai gantinya. Bila pesan muncul saat Anda kembali ke launcher bawaan,
jalankan `adb tcpip 5555` dengan cara sama, atau gunakan perintah di
[bagian pembatalan](#apa-yang-diubah-broady-di-unit-dan-cara-membatalkannya).

Sekali sudah cukup; pilihannya tersimpan. Tombol yang sama, kini tampil sebagai aktif,
mengembalikan launcher bawaan.

Dengan ADB dari komputer, yang juga memberi izin sekaligus:

```bash
adb connect <your-head-unit-ip>:5555
./build.sh install
```

Untuk memperbarui Broady, pasang APK baru di atas yang lama. Pengaturan, pintasan, dan tema tetap
tersimpan.

Application ID-nya adalah `io.github.eatheun.broady`. Nilainya tetap selamanya, jadi APK Broady
baru yang ditandatangani dengan kunci yang sama terpasang di atas Broady yang sudah Anda punya.

### Dari GoldenDash

Broady punya application ID sendiri, jadi ia tidak memperbarui GoldenDash: ia terpasang sebagai
aplikasi terpisah di sampingnya. Pengaturan, pintasan, dan izin GoldenDash tidak ikut terbawa, jadi
atur ulang di Broady, termasuk baris "jadikan tampilan utama".

## Apa yang diubah Broady di unit, dan cara membatalkannya

Broady tidak menghapus, menonaktifkan, atau mengubah aplikasi lain. Kartu kustom yang Anda izinkan
mengatur volume atau kecerahan, atau menjalankan perintah sistem, bisa mengubah lebih banyak (lihat
[docs/CUSTOM_CARDS.md](docs/CUSTOM_CARDS.md#permissions)). Ini semua yang diubah Broady sendiri:

| Perubahan | Kapan | Cara membatalkannya |
|---|---|---|
| Launcher default NWD, `persist.nwd.launcher.default=io.github.eatheun.broady` | Tombol "Jadikan utama" di baris "Jadikan tampilan utama", atau `./build.sh install` | Ketuk tombol yang sama, kini tampil sebagai aktif, dan konfirmasi dengan Kembali, atau jalankan perintah `setprop` di bawah |
| Pilihan Home app Android | Tombol yang sama, `./build.sh install`, atau pilihan Anda sendiri di Pengaturan Android | Pengaturan Android, Apps, Default apps, Home app |
| Kunci ADB Broady | Saat Anda centang "Always allow" pada "Allow USB debugging?" | Opsi pengembang, Revoke USB debugging authorizations. Ini juga menghapus komputer yang Anda izinkan. Matikan USB debugging juga bila tidak dibutuhkan |
| Izin lokasi | Saat Anda izinkan, atau `./build.sh install` | Pengaturan Android, Apps, Broady, Permissions |
| Izin ubah setelan sistem | Saat Anda izinkan, atau `./build.sh install` | Pengaturan Android, Apps, Broady, Modify system settings |
| Akses notifikasi | Saat Anda izinkan, atau `./build.sh install` | Pengaturan Android, Notification access, Broady |
| Kecerahan layar sistem | Saat Anda mengubah level kecerahan | Ubah lagi, atau atur di Pengaturan Android |
| Volume | Saat Anda mengubah level volume | Ubah lagi, di Broady atau dengan knob atau tombol setir |

**Kembalikan ke launcher bawaan sebelum Anda mencopot Broady**, dan sebelum Anda mencabut kunci ADB.
Pada firmware NWD, properti itu akan terus menyebut aplikasi yang sudah tidak ada lagi.

Dari komputer, mengembalikan dan mencopot terlihat seperti ini. Baris `setprop` hanya untuk firmware
NWD:

```bash
adb shell setprop persist.nwd.launcher.default com.android.launcher
adb shell cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME   # cari launcher bawaan
adb shell cmd package set-home-activity <package>/<activity>
adb uninstall io.github.eatheun.broady
```

## Izin, dan mengapa masing-masing diperlukan

| Izin | Mengapa |
|---|---|
| Lokasi (fine dan coarse) | Speedometer, peta, cuaca, dan tema Otomatis semuanya butuh posisi Anda, dan pencarian di Semua Aplikasi butuh kecepatan dari GPS. Posisi dibaca hanya selama Broady tampil di layar, juga saat jendela kecil menutupi sebagiannya. Speedometer, tema Otomatis, peta, dan pencarian menggunakannya di unit saja; cuaca, dan sumber tile peta di internet bila Anda mengaturnya, mengirimkannya sesuai yang dijelaskan di [Privasi](#privasi). |
| Internet | Untuk mengunduh cuaca saat ini dari Open-Meteo, dan tile peta dari sumber tile yang Anda atur, bila sumber itu ada di internet; dan bagi kartu kustom yang Anda tambahkan, untuk menjangkau situs yang tercantum di `card.json`-nya. |
| Status jaringan | Untuk menggambar ikon status WiFi di bilah, dan mengunduh tile peta hanya saat unit online. |
| Bluetooth | Untuk menggambar ikon status Bluetooth di bilah. |
| Ubah setelan sistem | Supaya pengatur kecerahan mengubah kecerahan sistem, bukan hanya jendela Broady sendiri. Tanpanya pengatur tetap berfungsi, tetapi hanya untuk jendela Broady. |
| Akses notifikasi | Untuk membaca media session (judul, artis, sampul) dan notifikasi navigasi Google Maps, Waze, Sygic, dan OsmAnd. Notifikasi aplikasi lain tidak dibaca. |

Ketiga izin ini Anda berikan sendiri: lokasi, ubah setelan sistem, dan akses notifikasi. Masing-
masing opsional: layar tetap berfungsi tanpanya, dan hanya fitur yang membutuhkannya yang terbatas
atau tidak tersedia. Pengaturan, Izin punya satu baris untuk masing-masing: Lokasi (GPS), Ubah kecerahan
layar, dan Akses notifikasi. Tombolnya bertuliskan Izinkan selama izin itu belum ada, dan Diizinkan setelah ada. Hanya
Android yang bisa memberi atau mencabut izin, jadi keduanya membawa ke pertanyaan atau halaman Android sendiri. Android memberi
Internet, status jaringan, dan Bluetooth saat Broady terpasang, jadi ketiganya tidak punya baris di
sana.

## Privasi

- Tanpa akun, tanpa iklan, tanpa analitik, dan tanpa server Broady. Tidak ada yang dikumpulkan.
- Speedometer, tema Otomatis, peta, dan pencarian di Semua Aplikasi memakai lokasi Anda di unit saja.
  Cuaca, dan sumber tile peta di internet bila Anda mengaturnya, mengirimkannya ke layanan di bawah.
  Keduanya mulai saat Anda mengizinkan lokasi, dan tidak ada sakelar terpisah untuk mereka; bila Anda
  tidak mengizinkan lokasi, tidak ada yang dikirim.
- Posisi terakhir disimpan di data pribadi Broady di unit, supaya peta dan tema Otomatis sudah
  memilikinya saat Broady dibuka lagi, bahkan saat GPS mati. Posisi itu hanya dipakai selama lokasi
  diizinkan, dan hanya di unit oleh peta dan tema Otomatis: cuaca menunggu posisi langsung yang baru.
  Bila Anda mengatur sumber tile di internet, peta bisa meminta tile di sekitar posisi tersimpan itu
  dari sumber tersebut.
- Broady tidak membawa sumber tile peta. Bila Anda mengatur sumber di internet di `tiles.json`, peta
  mengunduh tile untuk area sekitar mobil dari sumber itu, bersama kunci Anda bila berkas itu
  memberikannya, sehingga penyedia itu bisa tahu kira-kira di mana mobil berada. Tile di sekitar layar
  disimpan di memori, dan semuanya di cache disk yang dipangkas ke sekitar 40 MB; tile yang lebih tua
  dari 7 hari diminta lagi. Tile yang disimpan di unit tidak mengirim apa pun.
- Untuk cuaca, koordinat Anda dibulatkan ke 4 desimal (sekitar 11 m) dikirim ke
  [Open-Meteo](https://open-meteo.com), paling sering setiap 30 menit, atau lebih cepat saat Anda
  bergerak lebih dari 10 km.
- Nama kota datang dari Geocoder Android sendiri, yang mendapat posisi sama dan mungkin mencarinya
  lewat layanan jaringan di unit.
- Kartu kustom yang Anda tambahkan bisa menjangkau situs yang tercantum di `card.json`-nya, dan lewat
  WebRTC juga host lain; permintaan persetujuan menyebut situs itu, mengatakan bahwa situs itu dapat
  menjalankan kode dengan izin kartu dan, bagi kartu yang membaca kecepatan, musik, cuaca, atau navigasi, memperingatkan hal ini. Broady tidak
  memasang kartu kustom apa pun. Lihat
  [What a card can reach](docs/CUSTOM_CARDS.md#what-a-card-can-reach).
- Satu-satunya koneksi lain adalah koneksi USB debugging opsional ke ADB unit sendiri, yang dipakai
  tombol "jadikan tampilan utama" dan perintah sistem kartu kustom, dan yang tetap di 127.0.0.1.
- Peta menggambar atribusi yang diberikan berkas sumber tile Anda; sebagian besar penyedia
  mewajibkannya.

## Pemeriksaan otomatis

GitHub Actions mem-build aplikasi, menjalankan uji unit, gagal bila ada terjemahan yang hilang, gagal
bila ada kontrol tanpa deskripsi lisan, dan mengambil tangkapan layar emulator dalam beberapa bahasa
di setiap pull request dan di `main`.
[CONTRIBUTING.md](CONTRIBUTING.md#ci-checks) mendaftar setiap pemeriksaan.

## Sebelum menyetir

Gunakan ini dengan risiko Anda sendiri. Perangkat lunak disediakan "apa adanya", tanpa jaminan apa
pun (lihat [LICENSE](LICENSE)).

> Uji dengan mobil terparkir. Setelah memasang Broady, periksa bahwa semua ini masih berfungsi:
> kamera mundur, panggilan telepon Bluetooth, audio dan tombol setir, navigasi, dan tombol Home
> yang membawa Anda kembali ke home. Jangan memakai layar saat mobil bergerak.

## Kredit

- [GoldenDash](https://github.com/agungpmbd/goldendash) karya agungpmbd (MIT): proyek tempat Broady
  bermula sebagai fork.
- [KlikDash](https://github.com/ashafizullah/klikdash) (MIT): inspirasi untuk pendekatan launcher
  ringan tanpa Gradle di head unit NWD, metode build-nya, sertifikat root ISRG untuk Android 7.0,
  dan klien ADB lokal yang dipakai tombol "jadikan tampilan utama".
- [Material Icons](https://fonts.google.com/icons) oleh Google (Apache 2.0) untuk ikon antarmuka.
- [OpenStreetMap](https://www.openstreetmap.org/copyright) (data © OpenStreetMap contributors, ODbL)
  untuk data peta yang dipakai sebagian besar sumber tile.
- [Open-Meteo](https://open-meteo.com) (CC BY 4.0) untuk cuaca.

Broady tidak berafiliasi dengan NWD, Google, Waze, Spotify, atau merek lain yang disebut di sini.
Semua merek dagang milik pemiliknya.

## Lisensi

[MIT](LICENSE) © 2026 agungpmbd

Lihat [CONTRIBUTING.md](CONTRIBUTING.md) untuk cara build, uji, lapor, dan menambah bahasa, dan
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) untuk cara kode disusun.