# Pembagian Role & Job Desk Kelompok — SudutBulat

## Daftar Anggota

| No | Nama Lengkap | NIM | Akun GitHub | Role |
| :-: | :--- | :--- | :--- | :--- |
| 1 | Panji Briant Depari | 241402034 | `PencariKode`, `BriantPanji` | Project Manager & Backend/Database Lead |
| 2 | Feri Gunawan | 241402013 | `feri-gnwn` | UI/UX Designer & Mobile Developer |
| 3 | Sutanto | 241402037 | `Sutanto-cell` | Mobile Developer (Outlet & Catalog) |
| 4 | Andreas Lim | 241402130 | `Andreas-Lim` | Mobile Developer (Architecture & Notifications) |
| 5 | Delrico Lie | 2410402077 | `Ocirled` | Mobile Developer (Reporting, Outlet & Media) |

---

## Ringkasan Job Desk

### 1. Panji Briant Depari — Project Manager & Backend/Database Lead
- Memimpin perencanaan proyek, penyusunan dokumentasi teknis (`PRD.md`, `README.md`), serta koordinasi arsitektur dan pembagian tugas tim.
- Merancang skema database Cloud Firestore (`basedb.dbdiagram`), model data, *repository layer*, serta *tooling* *seeding* dan migrasi database (`firestore-tools`).
- Mengimplementasikan fondasi autentikasi, sistem *multirole* (RBAC), dan navigasi utama aplikasi.
- Mengintegrasikan modul Owner (manajemen staf, daftar laporan, detail outlet) serta fondasi distribusi gudang dengan Firestore berbasis MVI.

### 2. Feri Gunawan — UI/UX Designer & Mobile Developer
- Merancang antarmuka pengguna (UI/UX), konsistensi visual, dan pembaruan desain pada layar Login, Profil, serta Dashboard Gudang.
- Mengimplementasikan alur distribusi stok gudang, mencakup preset distribusi rutin per outlet, filter kategori/outlet, dan manajemen *draft*.
- Mengembangkan halaman profil berbasis peran (*role-based menu*) serta pengelolaan kategori pada katalog bahan mentah.
- Mengoptimalkan pengalaman pengguna melalui verifikasi sesi otomatis saat aplikasi dibuka dan migrasi pemuatan gambar menggunakan Coil.

### 3. Sutanto — Mobile Developer (Outlet & Catalog)
- Mengimplementasikan fitur operasional Staf Outlet meliputi dashboard metrik, konfirmasi penerimaan stok, serta ringkasan dan riwayat laporan harian.
- Mengembangkan modul katalog bahan mentah dan produk, termasuk tampilan *grid*, detail item, dan integrasi unggah foto via Cloudinary.
- Membangun fitur manajemen akun pengguna seperti alur lupa/ubah kata sandi serta fitur *crop* foto profil interaktif (*pan & zoom*).
- Mengekstrak komponen UI bersama (*photo preview* dan *filter sheet*) agar konsisten dan mudah digunakan ulang lintas fitur.

### 4. Andreas Lim — Mobile Developer (Architecture & Notifications)
- Mengimplementasikan antarmuka awal layar Dashboard Outlet dan Dashboard Gudang sebagai fondasi pemantauan operasional.
- Membangun sistem notifikasi *in-app* (*toast notification*) lengkap dengan penyimpanan status notifikasi secara persisten menggunakan DataStore.
- Melakukan *refactoring* dan modularisasi layar monolitik serta mengekstrak komponen UI inti agar struktur kode lebih rapi dan mudah dipelihara.
- Menangani pembersihan konfigurasi *role* pengembangan (*production readiness*) dan menjaga kestabilan integrasi antar modul.

### 5. Delrico Lie — Mobile Developer (Reporting, Outlet & Media)
- Mengembangkan modul laporan dan monitoring Owner, termasuk perhitungan ringkasan periode, filter waktu, serta alur tinjauan (*review*) laporan harian.
- Mengimplementasikan manajemen data outlet (detail, edit, status aktif/nonaktif) beserta integrasi peta MapLibre untuk pemilihan dan pratinjau lokasi.
- Membangun fitur pelacakan metode/status pengiriman distribusi serta kewajiban unggah foto bukti penerimaan stok.
- Mengintegrasikan fitur unggah dan pratinjau media (kamera/galeri) untuk foto profil pengguna dan foto profil outlet.
