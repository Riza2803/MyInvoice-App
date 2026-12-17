## Skenario Use Case 1: Pembuatan Invoice dan Pengaturan Tanggal Pemesanan serta Penerimaan Barang

| Komponen | Deskripsi |
| :--- | :--- |
| **Nama Use Case** | Pembuatan Invoice dan Pengaturan Tanggal Pemesanan serta Penerimaan Barang |
| **Aktor** | Pemilik / Admin UMKM Tahu Tempe Mang Odoy |
| **Tujuan** | Membuat invoice penjualan tahu dan tempe secara terstruktur dengan pencatatan tanggal pemesanan dan tanggal penerimaan barang yang valid. |
| **Kondisi Awal (Pre-Condition)** | Pengguna telah masuk ke aplikasi MyInvoice dengan autentikasi lokal aktif (PIN atau biometrik) dan berada pada halaman Beranda. |

### Skenario Utama

| Aksi Aktor | Reaksi Sistem |
| :--- | :--- |
| 1. Aktor menekan tombol "Buat Invoice Baru" yang dilengkapi label aksesibilitas TalkBack dan ukuran target sentuh minimal 48dp. | 1. Sistem membuka formulir pembuatan invoice dengan fokus otomatis pada kolom nama pelanggan serta menampilkan nomor invoice otomatis. |
| 2. Aktor mengisi nama pelanggan, memilih atau memasukkan daftar item (tahu, tempe, jumlah, harga satuan). | 2. Sistem menghitung subtotal, diskon atau ongkos kirim jika ada, serta total tagihan secara waktu nyata dengan format mata uang Rupiah. |
| 3. Aktor memilih Tanggal Pemesanan Barang melalui pemilih tanggal (Date Picker). | 3. Sistem menyimpan tanggal pemesanan sementara dan membatasi tanggal minimal pada pemilih Tanggal Terima Barang agar tidak lebih awal dari tanggal pemesanan. |
| 4. Aktor memilih Tanggal Terima Barang melalui pemilih tanggal. | 4. Sistem memvalidasi bahwa tanggal terima barang sama dengan atau setelah tanggal pemesanan, lalu menampilkannya pada ringkasan invoice. |
| 5. Aktor menekan tombol "Simpan Draf" atau "Simpan Invoice". | 5. Sistem memvalidasi seluruh kolom wajib, menyimpan data invoice ke basis data lokal terenkripsi (Room + SQLCipher), dan menampilkan konfirmasi berhasil. |

### Skenario Alternatif / Error
- **A1 (Tanggal Terima Lebih Awal dari Tanggal Pemesanan):** Jika aktor memasukkan tanggal terima sebelum tanggal pemesanan secara manual, sistem menolak input, memberi sorotan warna kontras tinggi (rasio minimal 4.5:1), dan menampilkan pesan kesalahan yang terbaca oleh pembaca layar: "Tanggal terima barang tidak boleh lebih awal dari tanggal pemesanan."
- **A2 (Kolom Wajib Kosong atau Jumlah Item Tidak Valid):** Jika nama pelanggan kosong, daftar item kosong, atau jumlah bernilai nol/negatif, sistem menahan penyimpanan dan memindahkan fokus ke kolom pertama yang bermasalah.
- **A3 (Gagal Menyimpan ke Penyimpanan Lokal):** Jika terjadi kegagalan baca/tulis basis data, sistem menjaga data tetap berada di memori formulir sementara dan menampilkan opsi "Coba Simpan Lagi".

| Komponen | Deskripsi |
| :--- | :--- |
| **Kondisi Akhir (Post-Condition)** | Data invoice beserta tanggal pemesanan dan tanggal penerimaan barang tersimpan aman di perangkat dengan status "Belum Ditandatangani" atau "Siap Cetak". |

---

## Skenario Use Case 2: Pembubuhan Tanda Tangan Online pada Invoice

| Komponen | Deskripsi |
| :--- | :--- |
| **Nama Use Case** | Pembubuhan Tanda Tangan Online pada Invoice |
| **Aktor** | Pemilik / Admin UMKM Tahu Tempe Mang Odoy |
| **Tujuan** | Membubuhkan tanda tangan digital resmi pada invoice sebagai bukti pengesahan transaksi sebelum dicetak atau dikirim ke pelanggan. |
| **Kondisi Awal (Pre-Condition)** | Invoice sudah dibuat dan tersimpan di sistem; aktor membuka halaman detail invoice tersebut. |

### Skenario Utama

| Aksi Aktor | Reaksi Sistem |
| :--- | :--- |
| 1. Aktor menekan tombol "Tambahkan Tanda Tangan" pada halaman detail invoice. | 1. Sistem menampilkan lembar kanvas tanda tangan digital beserta opsi "Gunakan Tanda Tangan Tersimpan" untuk aksesibilitas pengguna dengan keterbatasan motorik. |
| 2. Aktor menggambar tanda tangan pada area kanvas menggunakan jari atau stylus (atau memilih tanda tangan tersimpan yang terproteksi autentikasi). | 2. Sistem merender goresan vektor secara halus dengan pratinjau langsung serta mengaktifkan tombol "Konfirmasi Tanda Tangan". |
| 3. Aktor menekan tombol "Konfirmasi Tanda Tangan". | 3. Sistem meminta verifikasi singkat (PIN atau biometrik perangkat) untuk mencegah pembubuhan tanda tangan tanpa izin. |
| 4. Aktor menyelesaikan verifikasi autentikasi. | 4. Sistem menyematkan gambar tanda tangan beresolusi tinggi beserta stempel waktu (timestamp) dan hash integritas data invoice, lalu mengunci perubahan nominal invoice. |

### Skenario Alternatif / Error
- **A1 (Kanvas Kosong):** Jika aktor menekan tombol "Konfirmasi Tanda Tangan" sebelum ada goresan pada kanvas, sistem menampilkan pesan peringatan: "Silakan bubuhkan tanda tangan terlebih dahulu atau pilih tanda tangan tersimpan."
- **A2 (Verifikasi Autentikasi Gagal atau Dibatalkan):** Jika verifikasi biometrik/PIN gagal sebanyak batas percobaan atau dibatalkan, sistem tidak menyematkan tanda tangan dan mengembalikan aktor ke layar detail invoice.
- **A3 (Aktor Mengulang Goresan):** Aktor menekan tombol "Hapus / Ulangi", sistem membersihkan kanvas tanpa menghapus data invoice yang sudah ada.

| Komponen | Deskripsi |
| :--- | :--- |
| **Kondisi Akhir (Post-Condition)** | Invoice memiliki tanda tangan digital terverifikasi, stempel waktu pengesahan, dan siap diekspor ke format PDF atau PNG. |

---

## Skenario Use Case 3: Ekspor dan Cetak Invoice ke Format PDF atau PNG

| Komponen | Deskripsi |
| :--- | :--- |
| **Nama Use Case** | Ekspor dan Cetak Invoice ke Format PDF atau PNG |
| **Aktor** | Pemilik / Admin UMKM Tahu Tempe Mang Odoy |
| **Tujuan** | Menghasilkan berkas invoice dalam format PDF atau PNG untuk dicetak ke printer maupun dikirim langsung kepada pelanggan. |
| **Kondisi Awal (Pre-Condition)** | Invoice telah tersimpan (disarankan sudah memiliki tanda tangan online) dan aktor berada pada halaman detail invoice. |

### Skenario Utama

| Aksi Aktor | Reaksi Sistem |
| :--- | :--- |
| 1. Aktor menekan tombol "Cetak / Ekspor" pada halaman detail invoice. | 1. Sistem menampilkan dialog pilihan format keluaran: "PDF (Siap Cetak)" dan "PNG (Gambar Siap Kirim)", beserta pratinjau tata letak invoice. |
| 2. Aktor memilih salah satu format (PDF atau PNG) dan menekan tombol "Proses". | 2. Sistem merender tata letak invoice "Tahu Tempe Mang Odoy" lengkap dengan rincian barang, tanggal pemesanan, tanggal terima, dan tanda tangan online menggunakan Android PdfDocument atau Canvas Bitmap. |
| 3. Aktor memilih tindakan lanjutan: "Simpan ke Perangkat", "Cetak via Printer", atau "Bagikan (WhatsApp/Email)". | 3. Sistem menyimpan berkas melalui Scoped Storage Android (MediaStore/SAF tanpa meminta izin penyimpanan luas yang tidak perlu), memicu layanan cetak Android (PrintManager), atau membuka lembar berbagi sistem (Share Sheet). |
| 4. Aktor menyelesaikan penyimpanan, pencetakan, atau pengiriman berkas. | 4. Sistem mencatat riwayat waktu cetak/kirim pada metadata invoice dan menawarkan penutupan pengingat aktif jika ada. |

### Skenario Alternatif / Error
- **A1 (Invoice Belum Ditandatangani):** Jika invoice belum memiliki tanda tangan online, sistem menampilkan dialog konfirmasi: "Invoice belum ditandatangani. Tetap lanjutkan ekspor atau bubuhkan tanda tangan sekarang?"
- **A2 (Memori atau Penyimpanan Perangkat Penuh):** Jika ruang penyimpanan tidak mencukupi saat membuat PDF/PNG, sistem membatalkan proses penulisan berkas secara aman dan menampilkan pesan kesalahan yang jelas tanpa menutup aplikasi.
- **A3 (Layanan Printer Tidak Ditemukan):** Jika tidak ada printer terhubung saat memilih "Cetak via Printer", sistem menginformasikan status tersebut dan menyarankan penyimpanan sebagai PDF terlebih dahulu.

| Komponen | Deskripsi |
| :--- | :--- |
| **Kondisi Akhir (Post-Condition)** | Berkas invoice berformat PDF atau PNG berhasil dibuat, tersimpan di lokasi tujuan yang aman, atau terkirim ke pelanggan, dan status riwayat cetak/kirim tercatat di sistem. |

---

## Skenario Use Case 4: Pengaturan Pengingat Cetak dan Kirim Invoice

| Komponen | Deskripsi |
| :--- | :--- |
| **Nama Use Case** | Pengaturan Pengingat Cetak dan Kirim Invoice |
| **Aktor** | Pemilik / Admin UMKM Tahu Tempe Mang Odoy |
| **Tujuan** | Menjadwalkan notifikasi pengingat otomatis agar invoice tidak terlupa untuk dicetak atau dikirimkan kepada pelanggan sesuai jadwal pemesanan/penerimaan. |
| **Kondisi Awal (Pre-Condition)** | Invoice tersimpan dengan status belum dicetak atau belum dikirim; aktor berada di halaman detail invoice atau daftar pengingat. |

### Skenario Utama

| Aksi Aktor | Reaksi Sistem |
| :--- | :--- |
| 1. Aktor menekan tombol "Atur Pengingat" pada halaman detail invoice. | 1. Sistem menampilkan formulir pengaturan pengingat dengan pilihan jenis pengingat ("Cetak Invoice" atau "Kirim Invoice"), tanggal, dan jam pengingat. |
| 2. Aktor menentukan tanggal dan waktu pengingat (misalnya 1 hari sebelum Tanggal Terima Barang atau waktu khusus) lalu menekan "Aktifkan Pengingat". | 2. Sistem memeriksa izin notifikasi perangkat (`POST_NOTIFICATIONS` pada Android 13 ke atas). |
| 3. Aktor memberikan izin notifikasi jika diminta. | 3. Sistem menjadwalkan tugas latar belakang menggunakan WorkManager agar pengingat tetap berjalan andal meski aplikasi ditutup atau perangkat dimulai ulang, lalu menampilkan indikator pengingat aktif. |
| 4. Pada waktu yang dijadwalkan, sistem memicu notifikasi; aktor mengetuk notifikasi tersebut. | 4. Sistem menampilkan notifikasi dengan teks yang jelas dan tombol aksi cepat ("Buka Invoice" atau "Tandai Selesai"), lalu mengarahkan aktor langsung ke halaman ekspor/cetak invoice terkait saat notifikasi diketuk. |

### Skenario Alternatif / Error
- **A1 (Izin Notifikasi Ditolak):** Jika aktor menolak izin notifikasi, sistem tidak dapat menjadwalkan notifikasi sistem, menampilkan penjelasan alasan izin dibutuhkan, serta menyediakan tombol pintasan ke Pengaturan Aplikasi Android dan indikator pengingat internal di dalam daftar invoice.
- **A2 (Waktu Pengingat Sudah Terlewat):** Jika aktor memilih waktu yang sudah lewat dari waktu saat ini, sistem menolak penjadwalan dan menampilkan pesan: "Pilih tanggal dan waktu di masa mendatang."
- **A3 (Invoice Sudah Dicetak/Dikirim Sebelum Pengingat Berbunyi):** Ketika aktor menyelesaikan ekspor/kirim dan menandai invoice sebagai "Sudah Dikirim/Dicetak", sistem otomatis membatalkan jadwal pengingat terkait agar tidak mengganggu pengguna.

| Komponen | Deskripsi |
| :--- | :--- |
| **Kondisi Akhir (Post-Condition)** | Pengingat cetak atau kirim invoice terjadwal dengan andal di sistem dan akan memicu notifikasi pada waktunya hingga invoice ditandai selesai. |