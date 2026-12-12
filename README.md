# SudutBulat (Internal Management App)

SudutBulat adalah aplikasi Android internal untuk mengelola operasional, distribusi bahan mentah, dan pelaporan harian jaringan bisnis UMKM **Tahu Bulat** dengan konsep outlet gerobakan menetap (statis).

- Spesifikasi lengkap, batasan domain, dan kontrak skema database: [PRD.md](PRD.md)
- Panduan developer & arsitektur lengkap: [DEV_OVERALL.md](DEV_OVERALL.md)
- Pembagian peran dan job desk tim: [TEAM.md](TEAM.md)
- Tooling seeder, migrasi, dan deploy rules Firestore: [firestore-tools/README.md](firestore-tools/README.md)

## Konsep Utama Bisnis

- **Outlet Menetap:** Setiap gerobak berada di titik lokasi tetap (bukan keliling), lengkap dengan koordinat lokasi dan pratinjau peta.
- **Stok vs Produk:** **Stok (`Material`)** adalah bahan mentah yang disuplai gudang (tahu mentah `pcs`, saus sambal `pcs`, chilly oil `botol`, bubuk bumbu `gr`, dll), sedangkan **Produk (`Product`)** adalah barang matang siap jual yang memiliki harga jual (satuan atau paket/bungkus).
- **Cakupan Pencatatan:** Gudang tidak mencatat stok masuk dari *supplier* maupun sisa kuantitas stok di gudang; gudang hanya mengelola katalog bahan mentah (beserta kategorinya) dan mencatat pendistribusian ke outlet. Untuk pengiriman, aplikasi mencatat pilihan metode pengiriman, status tiba (`ARRIVED`), dan foto bukti penerimaan — tanpa pelacakan GPS kurir *real-time* maupun pencatatan ongkos kirim.

## Role-Based Access Control (RBAC)

### 1. Owner (Superadmin & Monitoring)
- Memantau dashboard performa, ringkasan & filter periode omzet (Cash & QRIS), pengeluaran outlet, dan laporan bahan rusak dari seluruh outlet.
- Meninjau (*review*) laporan harian outlet (`PENDING`, `APPROVED`, `REJECTED` beserta catatan) serta menerima notifikasi *in-app* untuk anomali laporan dan perubahan status outlet.
- Mengelola data master **Outlet** (CRUD, status buka/aktif, foto profil outlet, serta pemilihan lokasi via peta MapLibre) dan akun **User** (CRUD akun Admin Gudang dan Staf Outlet serta penugasan outlet).
- Berhak mengelola katalog bahan mentah, kategori bahan, dan produk.

### 2. Admin Gudang (1 Gudang, >= 2 Akun Pegawai)
- Melakukan distribusi rutin pagi hari ke seluruh outlet aktif (didukung preset distribusi rutin per outlet dan manajemen *draft*), dilengkapi indikator outlet mana saja yang belum menerima distribusi pagi.
- Memilih metode pengiriman (`DeliveryMethod`), menandai distribusi yang telah tiba (`ARRIVED`), serta meninjau (Terima / Tolak) permintaan tambahan stok dari Staf Outlet.
- Mengelola **Daftar Katalog Bahan Mentah (`Material`)**, **Kategori Bahan (`MaterialCategory`)**, dan **Produk (`Product`)** lengkap dengan tampilan *grid*, detail item, dan unggah foto katalog.

### 3. Staf Outlet (1 Akun = 1 Outlet Tetap)
- Mengubah status buka/tutup outlet dan memantau pengingat distribusi yang sudah tiba (`ARRIVED`).
- Mengonfirmasi penerimaan distribusi stok dari gudang (`RECEIVED`, `PARTIALLY_RECEIVED`, atau `NOT_RECEIVED`) dengan **wajib mengunggah foto bukti penerimaan**.
- Mengajukan permintaan tambahan stok ke gudang saat bahan menipis.
- Mengisi, memantau riwayat, dan merevisi **Laporan Harian (Closing)** saat outlet tutup:
  - Penjualan produk siap jual (total terjual, pendapatan Cash & QRIS).
  - Pengeluaran operasional mandiri outlet (gas LPG, plastik kantong/pembungkus, lidi tusuk, minyak goreng, saus sambal umum, dll).
  - Bahan mentah rusak/basi (`daily_report_damaged_materials`).

### 4. Fitur Lintas Peran
- **Autentikasi & Sesi:** Verifikasi sesi otomatis saat aplikasi dibuka, login via email/kode login, serta alur lupa & ubah kata sandi.
- **Profil:** Halaman profil berbasis peran dengan unggah dan *crop* foto profil interaktif (*pan & zoom*).
- **Notifikasi In-App:** Notifikasi lintas peran beserta *toast notification* persisten berbasis DataStore.

## Alur Kerja Operasional

1. **Setup Master Data:** Owner menyiapkan data outlet (termasuk lokasi peta) dan akun pegawai; Gudang/Owner menyiapkan kategori, katalog bahan mentah, produk, serta preset distribusi rutin tiap outlet.
2. **Distribusi Pagi:** Admin Gudang mengirim distribusi rutin pagi (beserta metode pengantaran) ke seluruh outlet yang belum terdistribusi hari itu, lalu menandai saat barang tiba (`ARRIVED`).
3. **Operasional & Request Tambahan:** Staf Outlet mengonfirmasi penerimaan stok disertai foto bukti penerimaan, dan dapat mengirim request tambahan stok jika dibutuhkan (untuk disetujui/ditolak oleh Gudang).
4. **Closing Harian:** Saat tutup toko, Staf Outlet mengirimkan laporan harian (penjualan, pengeluaran mandiri, dan bahan rusak) tanpa perlu menghitung sisa stok aktual secara otomatis.
5. **Monitoring & Review:** Owner meninjau ringkasan performa dan me-*review* laporan tiap outlet secara *real-time*.

## Tech Stack & Architecture

- **Platform:** Android (`minSdk = 29`, `targetSdk = 37`, `compileSdk = 37`)
- **Language:** Kotlin (`2.4.21`)
- **UI Toolkit:** Jetpack Compose (`compose-bom:2026.02.01`), Material 3, SplashScreen (`1.0.0`)
- **Architecture:** MVI / Unidirectional Data Flow (UDF) + Repository Pattern
- **Navigation:** Type-safe Navigation Compose (`2.10.0`)
- **Async:** Kotlin Coroutines & Flow
- **Dependency Injection:** Manual DI melalui `AppContainer` (`DefaultAppContainer`)
- **Backend / BaaS:** Firebase Authentication & Cloud Firestore (`firebase-bom:35.0.0`)
- **Media & Maps:** Coil 3 (`3.1.0`), Cloudinary Android (`3.1.2`), MapLibre Android SDK (`13.7.1`)
- **Local Storage:** Jetpack DataStore Preferences (`1.1.7`)

## Build & Menjalankan Aplikasi (Presentasi / Demo)

Aplikasi memiliki 3 *build variant* di `app/build.gradle.kts`:

| Variant | R8 / Minify | Debuggable | Kegunaan |
|---|---|---|---|
| `debug` | Mati | Ya | Pengembangan harian & debugging (Compose lebih berat / terasa patah-patah saat *scrolling* atau transisi) |
| `demo` | **Aktif** (`proguard-rules.pro`) | **Tidak** | **Disarankan untuk presentasi / demo** — performa penuh setara *release*, ditandatangani dengan `debug` keystore sehingga tetap bisa langsung dijalankan 1 klik dari tombol **Run (▶)** Android Studio |
| `release` | **Aktif** (`proguard-rules.pro`) | **Tidak** | Distribusi produksi (membutuhkan release signing keystore) |

**Cara menjalankan mode mulus untuk presentasi di Android Studio:**
1. Buka panel **Build Variants** (`View -> Tool Windows -> Build Variants`).
2. Ubah Active Build Variant modul `app` dari `debug` ke **`demo`**.
3. Hubungkan **HP fisik** (disarankan dibanding Emulator) lalu klik tombol **Run (▶)**.
4. Atau via terminal: `.\gradlew.bat assembleDemo` (APK output di `app/build/outputs/apk/demo/app-demo.apk`).
