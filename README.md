# MyInvoice

Aplikasi Android native berbasis Kotlin dan Jetpack Compose untuk mencatat pesanan, mengelola katalog barang, membubuhkan tanda tangan digital, serta mencetak atau membagikan invoice secara offline-first. Data invoice disimpan di perangkat menggunakan Room, sedangkan isi invoice dan gambar tanda tangan dienkripsi dengan kunci dari Android Keystore (AES-GCM).

## Fitur Utama

- **Profil Usaha Fleksibel:** Pengguna baru dapat langsung memasukkan nama usaha saat pertama kali membuka aplikasi, dan mengubahnya kapan saja dari halaman utama.
- **Manajemen Invoice & Tanggal:** Buat draf atau invoice final, catat tanggal pemesanan serta tanggal penerimaan barang (`DD/MM/YYYY`), mendukung jumlah pecahan (misalnya `1,5 kg`), diskon, dan riwayat perubahan.
- **Katalog Barang:** Simpan daftar barang, satuan, dan harga satuan untuk pengisian cepat pada invoice berikutnya.
- **Tanda Tangan Digital Dua Pihak:** Penjual dan penerima dapat menandatangani invoice langsung di layar atau memakai templat tanda tangan penjual tersimpan. Pengesahan dilindungi kunci layar perangkat dan mengunci rincian nominal setelah tanda tangan pertama.
- **Cetak & Ekspor PDF / PNG:** Pratinjau dokumen langsung di aplikasi, lalu simpan, bagikan, atau cetak dalam ukuran A4, 58 mm, dan 80 mm melalui dialog cetak Android atau ekspor PDF/PNG.
- **Pengingat Otomatis:** Jadwalkan pengingat per invoice atau aktifkan pengingat harian (WIB) untuk invoice yang belum dikirim menggunakan `AlarmManager` dan `WorkManager`.
- **Keamanan & Privasi:** Enkripsi AES/GCM via Android Keystore, opsi kunci aplikasi saat dibuka (`AppLock`), dan pembersihan invoice (per item, selesai, draf, atau semua).

## Menjalankan Aplikasi

Buka folder proyek ini di Android Studio. Gunakan JDK 17, Android SDK Platform 37, dan Build Tools 36.0.0. Versi Android minimum perangkat adalah Android 8.0 (API 26).

```sh
./gradlew assembleDebug
./gradlew installDebug
```

APK debug tersedia di `app/build/outputs/apk/debug/app-debug.apk`.

## Pemeriksaan

```sh
./gradlew testDebugUnitTest lintDebug
```

Spesifikasi proyek tersedia di [PRD](docs/prd.md), [skenario](docs/scenario.md), dan [diagram](diagrams/).
