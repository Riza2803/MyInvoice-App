# PRD: Aplikasi Android Native "MyInvoice" (Tahu Tempe Mang Odoy)

## 1. Ringkasan Masalah & Tujuan

### Latar Belakang Masalah
UMKM "Tahu Tempe Mang Odoy" masih mengelola pencatatan transaksi, pembuatan nota atau invoice, pencatatan tanggal pemesanan serta penerimaan barang, dan penagihan secara manual (kertas atau pesan teks). Hal ini menimbulkan beberapa kendala operasional:
- Nota kertas mudah hilang, rusak, atau sulit dilacak riwayatnya.
- Tidak ada pencatatan terstruktur antara tanggal pemesanan barang dan tanggal barang diterima oleh pelanggan atau mitra.
- Pengesahan nota membutuhkan tanda tangan fisik di lokasi, sehingga memperlambat transaksi jarak jauh.
- Invoice sering terlambat dicetak atau dikirim karena tidak adanya sistem pengingat otomatis.

### Tujuan Produk
Membangun aplikasi Android native berbasis Kotlin bernama **MyInvoice** yang dirancang khusus untuk operasional harian UMKM "Tahu Tempe Mang Odoy" dengan tujuan:
1. Mempercepat pembuatan invoice digital lengkap dengan rincian produk tahu dan tempe.
2. Menyediakan pencatatan tanggal pemesanan dan tanggal penerimaan barang secara akurat.
3. Memfasilitasi tanda tangan online langsung pada invoice sebelum atau sesudah pengiriman.
4. Menghasilkan dokumen invoice siap cetak dan siap kirim dalam format PDF dan PNG.
5. Memberikan pengingat otomatis agar pemilik atau admin tidak melewatkan jadwal cetak maupun pengiriman invoice.
6. Menjamin aplikasi berjalan aman (penyimpanan lokal terenkripsi untuk data sensitif), stabil secara offline-first, dan aksesibel bagi pengguna dengan beragam kondisi penglihatan maupun motorik.

---

## 2. Target Pengguna

### Pengguna Utama: Pemilik / Pengelola UMKM (Mang Odoy)
- **Peran:** Membuat invoice, memverifikasi pesanan, menandatangani invoice, mencetak/mengirim nota ke pelanggan atau reseller.
- **Kebutuhan:** Antarmuka sederhana berbahasa Indonesia, tombol berukuran besar, alur cepat (kurang dari 1 menit per invoice), dapat digunakan tanpa koneksi internet stabil saat di pasar atau tempat produksi.

### Pengguna Sekunder: Admin / Staf Pengiriman
- **Peran:** Memperbarui status dan tanggal penerimaan barang, meminta tanda tangan penerima di tempat atau via tautan/dokumen, serta menindaklanjuti pengingat pengiriman invoice.
- **Kebutuhan:** Daftar invoice yang jelas berdasarkan status (Belum Dikirim, Menunggu Tanda Tangan, Selesai) dan notifikasi pengingat yang tepat waktu.

### Pihak Eksternal (Penerima Invoice): Pelanggan / Reseller / Mitra Warung
- **Peran:** Menerima file invoice (PDF/PNG) melalui WhatsApp atau aplikasi pesan lain, serta memberikan tanda tangan persetujuan penerimaan barang.
- **Kebutuhan:** Tampilan invoice yang rapi, terbaca jelas di layar ponsel maupun saat dicetak, serta memiliki informasi tanggal pesan, tanggal terima, dan tanda tangan yang sah.

---

## 3. Fitur Utama dengan Acceptance Criteria Terukur

### 3.1. Pembuatan & Pengelolaan Invoice UMKM
Pengguna dapat membuat, mengedit, melihat daftar, dan mencari invoice dengan daftar item produk Tahu Tempe Mang Odoy (misalnya: Tahu Putih, Tahu Kuning, Tempe Daun, Tempe Plastik, dan item kustom).

**Acceptance Criteria:**
- Pengguna dapat membuat invoice baru dengan memilih pelanggan, menambahkan minimal 1 item (nama produk, jumlah, satuan, harga satuan), dan melihat kalkulasi subtotal serta total harga secara real-time dengan akurasi 100%.
- Nomor invoice terbit otomatis dengan format unik berurutan (contoh: `INV-MO-YYYYMMDD-001`) tanpa duplikasi di database lokal.
- Waktu simpan draft atau invoice final ke penyimpanan lokal (Room Database) maksimal 300 ms untuk 100 item.
- Pengguna dapat memfilter dan mencari invoice berdasarkan nama pelanggan atau nomor invoice dengan hasil muncul dalam waktu kurang dari 200 ms.

### 3.2. Pengaturan Tanggal Pemesanan & Penerimaan Barang
Setiap invoice mencatat dua tanggal operasional utama: Tanggal Pemesanan Barang (`orderDate`) dan Tanggal Penerimaan Barang (`receivedDate`).

**Acceptance Criteria:**
- Form invoice menyediakan pemilih tanggal (Material DatePicker) untuk **Tanggal Pemesanan** (wajib diisi, default hari ini) dan **Tanggal Terima Barang** (opsional saat pembuatan, dapat diisi saat barang diterima).
- Validasi input menolak penyimpanan jika `receivedDate` lebih awal daripada `orderDate`, dan menampilkan pesan galat yang jelas serta terbaca oleh screen reader.
- Perubahan status penerimaan barang memperbarui status invoice menjadi `RECEIVED` dan tercatat dalam riwayat perubahan invoice beserta timestamp.

### 3.3. Tanda Tangan Online (Digital Signature)
Pengguna dan penerima barang dapat membubuhkan tanda tangan digital secara langsung di layar (signature pad) atau mengimpor tanda tangan tersimpan milik Mang Odoy, serta menyimpan hash integritas dokumen.

**Acceptance Criteria:**
- Kanvas tanda tangan mendukung input sentuh (jari/stylus) dengan sampling responsif (latensi render kurang dari 16 ms / 60 fps) serta tombol **Hapus/Ulangi** dan **Simpan**.
- Tersedia opsi tanda tangan dua pihak: Tanda Tangan Penjual (Mang Odoy, dapat disimpan sebagai template terenkripsi) dan Tanda Tangan Penerima.
- File tanda tangan disimpan dalam format PNG transparan beresolusi minimal 600x300 px dan terikat pada ID invoice terkait.
- Setiap tanda tangan yang disematkan mencatat metadata waktu (`signedAt`) dan nama penanda tangan.
- Apabila tanda tangan dikirim ke penerima melalui tautan web/deep-link atau mode serah terima langsung di perangkat kurir, status invoice otomatis diperbarui menjadi `SIGNED` setelah tanda tangan tersimpan.

### 3.4. Cetak & Ekspor Invoice (PDF / PNG)
Pengguna dapat mengekspor invoice menjadi file PDF (siap cetak A4/thermal 58mm atau 80mm) atau gambar PNG (siap kirim ke WhatsApp), lalu mencetaknya via Android Print Framework atau membagikannya.

**Acceptance Criteria:**
- Ekspor PDF menghasilkan dokumen menggunakan `PdfDocument` API native Android dengan ukuran file maksimal 2 MB per invoice dan teks tetap tajam (vector text) saat diperbesar 200%.
- Ekspor PNG menghasilkan gambar beresolusi minimal 1080 px lebar (rasio proporsional) dengan latar putih solid agar terbaca jelas di mode gelap maupun terang aplikasi chat.
- Dokumen hasil ekspor wajib memuat: Logo/Nama "Tahu Tempe Mang Odoy", Nomor Invoice, Nama Pelanggan, Tanggal Pemesanan, Tanggal Terima Barang, Tabel Item & Total, serta gambar Tanda Tangan Online beserta nama dan timestamp.
- Proses rendering PDF/PNG berjalan di background thread (Kotlin Coroutines `Dispatchers.Default`/`IO`) tanpa memblokir UI thread, dengan waktu selesai maksimal 2 detik per halaman.
- Pengguna dapat langsung memicu dialog cetak sistem (`PrintManager`) atau Android Share Sheet (`Intent.ACTION_SEND`) dengan FileProvider URI yang aman.

### 3.5. Pengingat Cetak & Kirim Invoice
Sistem pengingat terjadwal agar pengguna tidak lupa mencetak atau mengirim invoice yang belum diproses.

**Acceptance Criteria:**
- Pengguna dapat mengatur pengingat per invoice (pilih tanggal dan jam) atau mengaktifkan pengingat harian default (misalnya pukul 17:00 WIB untuk invoice berstatus `DRAFT` atau `UNSENT`).
- Penjadwalan menggunakan `WorkManager` dan `AlarmManager` (exact alarm hanya jika izin diberikan, dengan fallback ke `WorkManager`) sehingga pengingat tetap berjalan meski aplikasi ditutup atau perangkat di-restart (`BOOT_COMPLETED`).
- Notifikasi menampilkan nomor invoice, nama pelanggan, nominal total, dan dua tombol aksi cepat: **Buka & Cetak** serta **Tandai Sudah Dikirim**.
- Setelah invoice berstatus `SENT` atau `COMPLETED`, pengingat untuk invoice tersebut otomatis dibatalkan.
- Aplikasi meminta izin notifikasi (`POST_NOTIFICATIONS` pada Android 13+) secara kontekstual saat pengguna pertama kali mengaktifkan pengingat, bukan langsung saat aplikasi pertama kali dibuka.

### 3.6. Standar Rekayasa Perangkat Lunak: Keamanan, Arsitektur Bersih, & Aksesibilitas

**Keamanan & Privasi Data:**
- Arsitektur menerapkan Clean Architecture (Presentation MVVM/MVI dengan Jetpack Compose, Domain UseCases, Data Repository).
- Data sensitif (profil usaha, tanda tangan tersimpan, preferensi) dilindungi menggunakan Android Keystore / `EncryptedSharedPreferences` atau SQLCipher untuk enkripsi database lokal bila diperlukan.
- Berbagi file PDF/PNG antar aplikasi wajib menggunakan `FileProvider` dengan flag `FLAG_GRANT_READ_URI_PERMISSION` tanpa mengekspos path `file://` mentah dan tanpa memerlukan izin penyimpanan eksternal legacy (`WRITE_EXTERNAL_STORAGE`).
- Tidak ada kredensial, API key, atau data pelanggan yang dicatat ke Logcat pada build release (`BuildConfig.DEBUG` guard dan ProGuard/R8 aktif).

**Aksesibilitas (WCAG 2.1 Level AA / Android Accessibility):**
- Seluruh elemen interaktif (tombol, checkbox, item daftar, tombol hapus tanda tangan) memiliki ukuran target sentuh minimal `48dp x 48dp`.
- Rasio kontras warna teks terhadap latar belakang minimal `4.5:1` untuk teks normal dan `3:1` untuk teks besar serta ikon aktif.
- Setiap komponen UI (termasuk ikon dan kanvas tanda tangan) memiliki `contentDescription` yang deskriptif dalam bahasa Indonesia untuk dukungan penuh TalkBack.
- Mendukung penskalaan font sistem hingga 200% tanpa teks terpotong atau menumpuk antar elemen.

---

## 4. Non-Goals

Hal-hal berikut **tidak** termasuk dalam cakupan rilis versi pertama (V1) aplikasi MyInvoice:
1. **Integrasi Pembayaran Online (Payment Gateway):** Tidak ada pemrosesan transfer bank otomatis, QRIS dinamis, atau dompet digital di dalam aplikasi.
2. **Laporan Akuntansi & Perpajakan Kompleks:** Tidak mencakup pembukuan akuntansi ganda (jurnal umum, neraca, laba rugi lengkap) maupun pelaporan e-Faktur pajak.
3. **Manajemen Stok Bahan Baku & Produksi:** Tidak melacak stok kedelai, ragi, atau jadwal produksi pabrik tahu tempe.
4. **Sinkronisasi Multi-Cabang Real-Time Berbasis Cloud:** Data berfokus pada penyimpanan lokal perangkat (offline-first); tidak ada backend server sinkronisasi real-time antar banyak perangkat pada V1.
5. **Dukungan Multi-Platform (iOS / Web Dashboard Penuh):** Fokus eksklusif pada Android native menggunakan Kotlin (minimum SDK API 26 / Android 8.0, target SDK API 35).

---

## 5. Model Data Inti

Model data dirancang untuk penyimpanan lokal menggunakan Room Database dengan tipe data yang kuat dan relasi terstruktur.

### 5.1. `BusinessProfile`
Menyimpan identitas UMKM "Tahu Tempe Mang Odoy" yang ditampilkan pada header invoice.
- `id`: `Long` (Primary Key, default `1`)
- `businessName`: `String` (contoh: "Tahu Tempe Mang Odoy")
- `ownerName`: `String`
- `phoneNumber`: `String`
- `address`: `String`
- `defaultSignaturePath`: `String?` (path internal terenkripsi untuk tanda tangan penjual)
- `updatedAt`: `Long` (epoch millis)

### 5.2. `Customer`
Menyimpan data pelanggan atau mitra warung agar pengisian invoice berikutnya lebih cepat.
- `id`: `Long` (Primary Key, auto-generate)
- `name`: `String` (wajib)
- `phoneNumber`: `String?`
- `address`: `String?`
- `notes`: `String?`
- `createdAt`: `Long`

### 5.3. `ProductCatalog`
Katalog produk standar milik UMKM untuk pemilihan cepat saat membuat invoice.
- `id`: `Long` (Primary Key, auto-generate)
- `name`: `String` (contoh: "Tempe Daun", "Tahu Kuning")
- `unit`: `String` (contoh: "pcs", "papan", "bungkus", "kg")
- `defaultPrice`: `Long` (dalam satuan Rupiah integer untuk menghindari kesalahan floating-point)
- `isActive`: `Boolean`

### 5.4. `Invoice`
Entitas utama transaksi invoice.
- `id`: `Long` (Primary Key, auto-generate)
- `invoiceNumber`: `String` (Unique Index, format: `INV-MO-YYYYMMDD-XXX`)
- `customerId`: `Long` (Foreign Key -> `Customer.id`, `ON DELETE RESTRICT`)
- `customerNameSnapshot`: `String` (salinan nama saat transaksi agar histori tetap akurat jika data pelanggan diubah)
- `orderDate`: `Long` (epoch millis, tanggal pemesanan barang)
- `receivedDate`: `Long?` (epoch millis, tanggal barang diterima, nullable)
- `status`: `InvoiceStatus` (`DRAFT`, `UNSENT`, `SENT`, `SIGNED`, `RECEIVED`, `COMPLETED`)
- `subtotal`: `Long` (Rupiah)
- `discount`: `Long` (Rupiah, default `0`)
- `totalAmount`: `Long` (Rupiah)
- `notes`: `String?`
- `createdAt`: `Long`
- `updatedAt`: `Long`

### 5.5. `InvoiceItem`
Detail baris barang pada setiap invoice.
- `id`: `Long` (Primary Key, auto-generate)
- `invoiceId`: `Long` (Foreign Key -> `Invoice.id`, `ON DELETE CASCADE`)
- `productName`: `String`
- `quantity`: `Double` (mendukung satuan pecahan seperti 1.5 kg)
- `unit`: `String`
- `unitPrice`: `Long` (Rupiah)
- `lineTotal`: `Long` (Rupiah, hasil pembulatan standar dari `quantity * unitPrice`)

### 5.6. `SignatureRecord`
Menyimpan bukti tanda tangan online yang terikat pada invoice.
- `id`: `Long` (Primary Key, auto-generate)
- `invoiceId`: `Long` (Foreign Key -> `Invoice.id`, `ON DELETE CASCADE`)
- `signerRole`: `SignerRole` (`SELLER`, `RECEIVER`)
- `signerName`: `String`
- `imagePath`: `String` (path file PNG di internal app storage)
- `signedAt`: `Long` (epoch millis)

### 5.7. `InvoiceReminder`
Menyimpan jadwal pengingat cetak dan kirim invoice.
- `id`: `Long` (Primary Key, auto-generate)
- `invoiceId`: `Long` (Foreign Key -> `Invoice.id`, `ON DELETE CASCADE`)
- `reminderType`: `ReminderType` (`PRINT`, `SEND`, `PRINT_AND_SEND`)
- `scheduledAt`: `Long` (epoch millis)
- `workRequestId`: `String?` (UUID dari `WorkManager` untuk pembatalan/pembaruan jadwal)
- `isTriggered`: `Boolean` (default `false`)
- `isDismissed`: `Boolean` (default `false`)

### Relasi Antar Entitas
- Satu `Customer` memiliki banyak `Invoice` (1:N).
- Satu `Invoice` memiliki minimal satu `InvoiceItem` (1:N).
- Satu `Invoice` memiliki maksimal dua `SignatureRecord` (`SELLER` dan `RECEIVER`) (1:N).
- Satu `Invoice` dapat memiliki satu atau lebih `InvoiceReminder` aktif (1:N).