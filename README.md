# RIGTEXNAV 11

Aplikasi Android yang menampilkan petunjuk belok Google Maps di **Huawei Band 11**: panah besar, jarak, dan nama jalan.

![Pratinjau panah](docs/pratinjau-panah.png)

*Gambar di atas adalah simulasi, bukan foto Band.*

## Cara kerja

```
Google Maps -> notifikasi di HP -> RIGTEXNAV 11 -> Huawei Health -> Huawei Band 11
```

Aplikasi membaca notifikasi navigasi Google Maps, lalu mengirim notifikasi baru yang ringkas. Huawei Health meneruskannya ke Band. Yang tampil adalah notifikasi, bukan peta bergerak.

## Fitur

- Arah dibaca dari teks notifikasi dan dari ikon panah Google Maps
- Lurus, kiri, kanan, serong, putar balik, bundaran, dan tujuan
- Lima gaya panah
- Jeda anti-spam dan hapus otomatis yang bisa diatur
- Tombol tes kirim ke Band
- "Data Maps Terakhir" untuk memeriksa arah yang tidak sesuai
- Tanpa izin internet; pengaturan dan data notifikasi tetap di HP

## Kebutuhan

- HP Android 8.0 ke atas (iPhone tidak didukung)
- Google Maps dan Huawei Health (Huawei Kesehatan)
- Huawei Band 11 yang sudah tersambung

## Pemasangan

1. Pasang APK dan buka aplikasinya.
2. Tekan **Izinkan Notif** dan **Akses Notif**, lalu aktifkan RIGTEXNAV 11. Jika sakelarnya terkunci: Info aplikasi > ⋮ > **Izinkan setelan terbatas**.
3. Buka Huawei Kesehatan > Perangkat > HUAWEI Band 11 > Notifikasi. Aktifkan RIGTEXNAV 11 dan matikan Maps agar tidak dobel.
4. Di halaman yang sama, matikan **Bisukan notifikasi ketika menggunakan ponsel**. Jika menyala, Band diam selama layar HP aktif.
5. Tekan **Tes Kirim ke Band**. Jika panahnya tidak rapi, ganti **Gaya Panah**.

## Build

Buka folder ini di Android Studio, atau jalankan:

```bash
./gradlew assembleDebug
```

Butuh JDK 17 dan Android SDK 35. Hasilnya ada di `app/build/outputs/apk/debug/`.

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

## Keterbatasan

- Baru diuji lewat simulasi, belum di HP dan Band sungguhan.
- Android 16: jarak bisa tidak muncul. Matikan **Info terbaru langsung** di pengaturan notifikasi Maps.
- Dengan pengaturan awal, Band bisa bergetar tiap 5 detik selama navigasi.
- Panah putar balik selalu digambar ke kanan, sesuai lalu lintas Indonesia.

## Catatan

Dikembangkan dari source RIGTEXNAV untuk Huawei Band 11 Pro. Proyek ini tidak berafiliasi dengan Google atau Huawei.
