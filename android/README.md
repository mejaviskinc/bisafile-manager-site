# BisaFile Manager Android

MVP Android native menggunakan Kotlin, Jetpack Compose, dan Storage Access Framework.

## Build
1. Buka folder `android/` melalui Android Studio (Koala atau lebih baru).
2. Gunakan JDK 17 dan Android SDK 35.
3. Tunggu Gradle Sync selesai.
4. Pilih konfigurasi app lalu jalankan pada emulator/perangkat Android 8.0+.

## Fitur MVP saat ini
- Pilih folder/penyimpanan melalui Android Storage Access Framework.
- Jelajah folder dan daftar file.
- Urutkan folder sebelum file, lalu berdasarkan nama.
- Buat folder.
- Lihat ukuran/lokasi item.
- Ubah nama dan hapus item.

## Belum termasuk
Arsip ZIP/7z/RAR, copy/move lintas folder, pencarian global, antrean operasi, preview media, dan pengujian perangkat fisik. APK belum diterbitkan karena build dan pengujian belum dijalankan.

## Catatan akses
Aplikasi hanya mengakses lokasi yang dipilih dan diizinkan pengguna melalui pemilih folder Android. Ini menghindari permintaan akses seluruh penyimpanan yang tidak diperlukan untuk MVP.
