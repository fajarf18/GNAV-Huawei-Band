# RIGTEXNAV 6-11
SCRIPT INI BERBASIS OPEN SOURCE DAN DIBAGIKAN OLEH https://www.threads.com/@rizka_triansah kemudian di rebuild dan dikembangkan untuk versi Huawei Smart Band 6-11

Aplikasi Android yang menampilkan petunjuk belok Google Maps di **Huawei Band 11**: panah besar, jarak, dan nama jalan.

![Pratinjau panah](docs/pratinjau-panah.png)

*Gambar di atas adalah simulasi, bukan foto Band.*

## Pilih APK sesuai Band

| Band | Layar | Panah awal |
|---|---|---|
| 6, 7, 8 | 194 × 368 | Panah Blok, tanpa emoji |
| 9, 10 | 194 × 368 | Panah Blok, gaya beremoji bisa dipilih |
| 11 | 286 × 482 | Panah Besar dengan ikon biru |

APK ada di halaman [Releases](https://github.com/fajarf18/GNAV-Huawei-Band/releases). Pasang satu saja; dua varian yang aktif bersamaan membuat notifikasi dobel. Di langkah pemasangan, ganti "11" dengan nomor Band Anda.

Varian Band 6 sampai 10 baru diuji lewat simulasi. Jika panahnya tidak rapi atau muncul kotak kosong, ganti **Gaya Panah** ke **Panah Huruf**.

## Cara kerja

```
Google Maps -> notifikasi di HP -> RIGTEXNAV 11 -> Huawei Health -> Huawei Band 11
```

Aplikasi membaca notifikasi navigasi Google Maps, lalu mengirim notifikasi baru yang ringkas. Huawei Health meneruskannya ke Band. Yang tampil adalah notifikasi, bukan peta bergerak.

## Fitur

- Arah dibaca dari teks notifikasi dan dari ikon panah Google Maps
- Lurus, kiri, kanan, serong, putar balik, bundaran, dan tujuan
- Beberapa gaya panah, disesuaikan per model Band
- Jeda anti-spam dan hapus otomatis yang bisa diatur
- Tombol tes kirim ke Band
- "Data Maps Terakhir" untuk memeriksa arah yang tidak sesuai
- Tanpa izin internet; pengaturan dan data notifikasi tetap di HP

## Kebutuhan

- HP Android 8.0 ke atas (iPhone tidak didukung)
- Google Maps dan Huawei Health (Huawei Kesehatan)
- Huawei Band 6, 7, 8, 9, 10, atau 11 yang sudah tersambung

## Pemasangan

1. Pasang APK dan buka aplikasinya.
2. Tekan **Izinkan Notif** dan **Akses Notif**, lalu aktifkan RIGTEXNAV 11. Jika sakelarnya terkunci: Info aplikasi > ⋮ > **Izinkan setelan terbatas**.
3. Buka Huawei Kesehatan > Perangkat > HUAWEI Band 11 > Notifikasi. Aktifkan RIGTEXNAV 11 dan matikan Maps agar tidak dobel.
4. Di halaman yang sama, matikan **Bisukan notifikasi ketika menggunakan ponsel**. Jika menyala, Band diam selama layar HP aktif.
5. Tekan **Tes Kirim ke Band**. Jika panahnya tidak rapi, ganti **Gaya Panah**.

## Build

Buka folder ini di Android Studio, atau jalankan:

```bash
./gradlew assembleBand11Debug   # satu model, ganti 11 dengan 6 sampai 11
./gradlew assembleDebug         # semua model
```

Butuh JDK 17 dan Android SDK 35. Hasilnya ada di `app/build/outputs/apk/`.

APK dengan kunci tanda tangan berbeda tidak bisa menimpa versi yang sudah terpasang; hapus dulu versi lamanya. Untuk memakai kunci sendiri, taruh `debug.keystore` (alias `androiddebugkey`, kata sandi `android`) di folder `app/`. File ini diabaikan oleh Git.

## Struktur kode

| File | Tugas |
|---|---|
| `MapsNotificationListener.kt` | Menerima notifikasi Google Maps dan mengatur jeda |
| `MapsNavParser.kt` | Mengambil jarak, arah, dan nama jalan |
| `ArrowIcon.kt` | Mengenali arah dari ikon panah |
| `BigArrow.kt`, `DirectionArt.kt` | Menyusun gambar panah |
| `NavigationNotificationHelper.kt` | Mengirim notifikasi untuk Band |
| `MainActivity.kt` | Layar pengaturan |
| `app/src/bandN/res/values/device.xml` | Nama dan gaya panah tiap model |

## Catatan

Dikembangkan dari source RIGTEXNAV untuk Huawei Band 11 Pro. Proyek ini tidak berafiliasi dengan Google atau Huawei.
Dikembangkan kembali untuk Huawei Band 11.
