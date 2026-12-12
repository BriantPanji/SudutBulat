# Product Requirements Document (PRD) — SudutBulat

> **Catatan Tim:**
> Dokumen ini adalah acuan utama (**Single Source of Truth**) untuk pengembangan aplikasi **SudutBulat**. Jika terdapat perbedaan antara dokumen ini dengan komentar lama, `README.md`, atau *mock* UI statis di dalam codebase, **selalu ikuti aturan di dalam PRD ini**. Jangan menambahkan fitur di luar ruang lingkup yang disepakati di sini.

---

## 1. Gambaran Umum Proyek (Project Overview)

- **Nama Aplikasi:** SudutBulat (`com.sudutcorp.sudutbulat`)
- **Platform:** Android Mobile (Kotlin + Jetpack Compose)
- **Konteks Proyek:** Tugas Besar Pemrograman Mobile — Aplikasi manajemen operasional internal untuk UMKM kuliner **Tahu Bulat**.
- **Model Bisnis:**
  - Skema bisnis berupa **Outlet Gerobakan Menetap (Statis)** yang tersebar di beberapa titik lokasi. Gerobak tidak berkeliling; bentuk gerobak hanya untuk identitas visual/gaya.
  - Terdapat **1 Gudang Pusat (Warehouse)** yang menyuplai bahan mentah (**Stok**) ke seluruh outlet.
  - Setiap **Outlet** dijaga oleh satu atau lebih **Staf Outlet** yang bertugas menggoreng/menjual produk dan membuat laporan harian.

---

## 2. Batasan Ruang Lingkup & Aturan Bisnis

Seluruh tim **wajib mematuhi** batasan berikut dan tidak menambahkan fitur di luar kesepakatan ini:

1. **Perbedaan Tegas antara STOK (`Material`) dan PRODUK (`Product`):**
   - **Stok (`Material`):** Barang/bahan mentah yang dikirim dari Gudang ke Outlet. Tidak dijual langsung ke konsumen dalam bentuk mentah, memiliki satuan dasar (`pcs`, `gr`, `ml`, `unit`/botol/bungkus), kategori bahan (`category_id`), dan nilai modal (`cost`).
     - *Contoh Stok:* Tahu Bulat Original (pcs), Tahu Bulat Pedas (pcs), Tahu Bulat Keju (pcs), Saus Sambal (pcs), Chilly Oil (botol), Bubuk Bumbu.
   - **Produk (`Product`):** Barang matang siap jual ke pelanggan di outlet yang memiliki **Harga Jual (`price`)**.
     - *Contoh Produk:* Tahu Bulat Original (satuan atau paket 5 pcs/bungkus), Tahu Bulat Pedas (satuan atau paket 5 pcs/bungkus), dll.
2. **Gudang TIDAK Mencatat Jumlah Stok Gudang:**
   - Gudang **tidak** memiliki fitur pencatatan stok masuk dari *supplier* dan **tidak** melacak sisa kuantitas barang di dalam gudang.
   - Gudang hanya mengurusi **katalog master jenis bahan mentah (`Material`) beserta kategorinya**, **pendistribusian stok ke setiap outlet**, dan **persetujuan (Terima/Tolak) permintaan tambahan stok dari outlet**.
3. **Pelacakan Pengantaran Fisik Bersifat Ringan:**
   - Aplikasi mencatat **pilihan metode pengantaran** (`DeliveryMethod`: kurir gudang, dijemput outlet, Gojek, Grab, Maxim, atau kurir lainnya), status distribusi (termasuk saat barang tiba `ARRIVED`), kuantitas barang, serta **foto bukti penerimaan** (`receipt_photo_url`).
   - Aplikasi **tidak** melacak ongkos kirim, lokasi GPS kurir secara *real-time*, maupun peta rute perjalanan pengiriman.
4. **Outlet TIDAK Menghitung Sisa Stok Aktual Secara Otomatis:**
   - Sistem tidak melakukan kalkulasi otomatis `Stok Awal - Terjual - Rusak = Sisa Stok`.
   - Staf Outlet cukup melakukan konfirmasi penerimaan barang (dengan foto bukti terima), meminta tambahan stok jika kurang, dan pada akhir hari menginput angka **Laporan Harian (Closing)** secara langsung.

---

## 3. Role-Based Access Control (RBAC) & Alur Kerja

Aplikasi memiliki **3 Role Bisnis**:

### 3.1. Owner (`Role.OWNER`) — Superadmin & Monitoring
Owner adalah pemilik bisnis yang memiliki akses tertinggi, dengan fokus utama pada **pemantauan laporan** dan **manajemen master entitas (Outlet & Akun User)**.
- **Dashboard & Laporan (`HomeScreen`, `OwnerReportScreen`, `OwnerDetailReportScreen`):**
  - Melihat ringkasan omzet/pendapatan (Cash & QRIS), total produk terjual, pengeluaran operasional outlet, dan kerugian bahan rusak dari seluruh outlet dengan filter & ringkasan periode.
  - Memantau daftar laporan harian per outlet, meninjau (*review*) laporan (`PENDING`, `APPROVED`, `REJECTED` beserta catatan), dan memperhatikan laporan yang memiliki catatan tidak biasa (stok rusak tinggi / pengeluaran ekstra).
  - **Export Laporan ke CSV (`ReportCsvExportSheet`, `ReportCsvBuilder`, `ReportCsvFileSaver`):** Mengekspor 1 laporan harian maupun rekap multi-laporan (filter `Semua Outlet` atau outlet spesifik, kurun waktu `Hari Ini`, `7 Hari`, `30 Hari`, `3 Bulan`, `Semua Waktu`, atau `Rentang Custom`, serta filter status review) dalam format *Laporan Lengkap*, *Tabel Datar*, atau *Rekap Outlet* (opsi pemisah `,` atau `;`, UTF-8 BOM + proteksi *CSV formula injection*). File tersimpan otomatis via `MediaStore` tanpa izin runtime di `Documents/SudutBulat/laporan/{outlet}/{nama_file}.csv` dan dapat langsung dibuka atau dibagikan.
- **Manajemen Outlet — CRUD (`OutletScreen`, `OwnerDetailOutletScreen`, `AddOutletScreen`):**
  - Menambah, melihat detail, mengubah, dan mengaktifkan/menonaktifkan Outlet (Nama Outlet, Alamat, Koordinat statis via pemilih & pratinjau peta **MapLibre**, Foto Profil Outlet, Jam Buka/Tutup, Target Harian, Status Buka).
- **Manajemen Akun/User — CRUD (`AddUserScreen`, `OwnerDetailStaffScreen`):**
  - Membuat, mengubah, dan menonaktifkan akun untuk **Admin Gudang** dan **Staf Outlet**.
  - Menugaskan (*assign*) akun Staf Outlet ke 1 `outlet_id` tertentu. Akun baru hanya dibuat oleh Owner (tidak ada fitur *self-register*).
- **Akses Katalog (`Material` & `Product`) & Notifikasi:**
  - Berhak mengelola katalog bahan mentah, kategori bahan, dan produk, namun di operasional sehari-hari pengelolaan katalog diutamakan pada role Gudang.
  - Memantau notifikasi *in-app* (`OwnerNotificationScreen`) terkait anomali laporan, revisi laporan, dan perubahan status outlet.

### 3.2. Admin Gudang (`Role.WAREHOUSE`) — Distribusi & Katalog Bahan
Meskipun secara fisik hanya ada **1 Gudang**, terdapat **lebih dari 1 pegawai gudang (minimal 2 akun)**.
- **Distribusi Rutin Pagi Hari (`WarehouseHomeScreen`, `DistributionScreen`, `CreateDistributionScreen`):**
  - Setiap pagi, gudang mendistribusikan stok ke seluruh outlet aktif tanpa perlu diminta oleh outlet, didukung **preset distribusi rutin per outlet** (`RoutinePresetSheet`) dan manajemen *draft*.
  - UI menampilkan indikator jelas **daftar outlet mana saja yang BELUM diberikan distribusi rutin pagi hari ini**, sehingga Admin Gudang dapat langsung membuat/mengirim distribusi pagi ke outlet-outlet tersebut.
  - Mendukung pemilihan metode pengiriman (`DeliveryMethod`), filter kategori/outlet, serta pembaruan status saat barang sudah tiba di outlet (`ARRIVED`).
- **Penanganan Request Tambahan Stok dari Outlet:**
  - Melihat permintaan (*request*) tambahan stok yang diajukan oleh Staf Outlet.
  - **Menerima (Approve/Kirim)** atau **Menolak (Reject)** request tambahan stok tersebut.
- **Katalog Bahan Mentah & Produk (`GudangStockScreen`):**
  - Tab **"Stok"** pada akun Gudang berfungsi sebagai **Daftar Katalog Bahan Mentah (`materials`) beserta pengelolaan kategori (`material_categories`) dan katalog produk (`products`)** dalam tampilan *grid* dengan detail item dan unggah foto (Cloudinary), **bukan** jumlah sisa stok di gudang.

### 3.3. Staf Outlet (`Role.OUTLET`) — Operasional & Laporan Harian
Setiap akun Staf Outlet hanya bertugas pada **1 Outlet tetap (`outlet_id`)**, namun **1 Outlet bisa memiliki beberapa akun Staf**.
- **Penerimaan & Permintaan Stok (`OutletHomeScreen`, `OutletStockScreen`):**
  - Mengubah status buka/tutup outlet dan memantau ringkasan operasional harian.
  - Melihat daftar pengiriman stok dari Gudang, menerima pengingat untuk distribusi berstatus `ARRIVED` (`OutletArrivedReminderPopup`), serta mengonfirmasi penerimaan barang (`RECEIVED`, `PARTIALLY_RECEIVED`, atau `NOT_RECEIVED`) dengan **wajib mengunggah foto bukti penerimaan** dan catatan jika jumlah berbeda.
  - Mengajukan **Request Tambahan Stok** ke Gudang apabila stok di gerobak menipis di tengah hari.
- **Laporan Harian / Closing Tutup Toko (`OutletReportScreen`):**
  - Melihat ringkasan dan riwayat laporan harian outlet, merevisi laporan apabila ditolak oleh Owner, serta mengekspor laporan outlet tugasnya ke CSV (`Documents/SudutBulat/laporan/{outlet}/{nama_file}.csv`, baik per periode maupun per 1 laporan harian).
  - Setiap akhir hari (saat outlet tutup), staf mengirimkan 1 laporan harian untuk outletnya (`(outlet_id, date)` unik) yang mencakup:
    1. **Penjualan Produk (`daily_report_products` & `daily_reports`):** Rincian produk siap jual yang laku (satuan/bungkus), total item terjual (`total_sold`), pendapatan tunai (`cash_revenue`), dan pendapatan non-tunai (`qris_revenue`).
    2. **Pengeluaran Operasional Outlet (`daily_report_expenses`):** Pencatatan biaya yang dibeli mandiri oleh outlet (seperti lidi tusuk, plastik pembungkus, plastik kantong, gas LPG, minyak goreng, atau saus sambal umum non-resep khusus) beserta nominal (`amount`) dan catatan.
    3. **Kerugian / Bahan Rusak (`daily_report_damaged_materials`):** Pencatatan bahan mentah (`material_id`) yang rusak, basi, atau gagal produksi beserta jumlah (`quantity`) dan alasannya.

### 3.4. Fitur Lintas Peran (Autentikasi, Profil & Notifikasi)
- **Autentikasi (`LoginScreen`, `AuthViewModel`):** Verifikasi sesi otomatis saat aplikasi dibuka, login menggunakan email atau kode login (`login_codes`), serta alur lupa kata sandi.
- **Profil & Keamanan Akun (`ProfileScreen`, `ProfileViewModel`):** Menu profil berbasis peran, edit profil mandiri lintas peran (`EditProfileBottomSheet` — nama lengkap, nomor HP, dan foto profil dapat diubah; kode login, email, peran, outlet penugasan, dan status aktif terkunci), ubah kata sandi (`ChangePasswordBottomSheet`), serta unggah dan *crop* foto profil interaktif (*pan & zoom*) melalui Cloudinary.
- **Notifikasi In-App & System Push Selektif (`NotificationViewModel`, `CriticalPushPolicy`, `CriticalNotificationSyncWorker`):** Notifikasi lintas peran (`notifications`) disertai *toast notification* (persisten via Jetpack DataStore) serta **Android System Push Notification selektif** khusus kejadian krusial/warning:
  - *Direct Push* (≤ 24 jam, deduplikasi DataStore): `DISTRIBUTION_ARRIVED` (Staf Outlet), `DISTRIBUTION_REQUESTED` & `DISTRIBUTION_ISSUE` (Admin Gudang), `REPORT_REJECTED` & `DISTRIBUTION_REJECTED` (Staf Outlet).
  - *Threshold Push*: `REPORT_ANOMALY` untuk Owner hanya di-push sebagai 1 ringkasan peringatan apabila jumlah laporan mencurigakan *unread* mencapai **> 5** (otomatis *re-arm* saat dibaca hingga ≤ 5).
  - Pengiriman berjalan *realtime* saat aplikasi aktif/background dan berkala setiap ±15 menit via **WorkManager** saat aplikasi ditutup (100% gratis di Firebase Spark Plan), lengkap dengan *tap deep-link* ke layar terkait.

---

## 4. Kontrak Skema Database (Firestore Schema Contract)

Sumber acuan: [`basedb.dbdiagram`](app/src/main/java/com/sudutcorp/sudutbulat/core/util/basedb.dbdiagram) dan [`FirestoreCollections.kt`](app/src/main/java/com/sudutcorp/sudutbulat/data/remote/FirestoreCollections.kt).

| Nama Koleksi | Model Kotlin | Deskripsi & Aturan Penting |
| :--- | :--- | :--- |
| `users` | `User` | `id` (PK/loginCode), `authUid` (opsional, Firebase Auth UID), `name`, `email`, `phone` (opsional/nullable), `role` (`owner`, `warehouse`, `outlet`), `outlet_id` (nullable, wajib terisi untuk `OUTLET`), `is_active`, `photo_url` (opsional). |
| `login_codes` | — | Pemetaan kode login ke email akun untuk mendukung proses autentikasi. |
| `user_roles` | — | Dokumen peran berbasis Firebase Auth UID untuk evaluasi *Firestore Security Rules*. |
| `outlets` | `Outlet` | `id`, `name`, `address`, `coordinate` (`GeoPoint`), `is_active`, `is_open`, `open_time`, `close_time`, `daily_target`, `photo_url` (opsional), `routine_preset` (array `{ material_id, quantity }` untuk auto-fill distribusi rutin per outlet, diatur oleh Owner/Gudang), serta cache ringkasan harian (`total_revenue`, `total_pieces_sold`, `target_percentage`). |
| `material_categories` | `MaterialCategory` | Kategori master bahan mentah: `id`, `name`, `name_lower` (untuk validasi keunikan *case-insensitive*). |
| `materials` | `Material` | Katalog bahan mentah/stok: `id`, `name` (unik), `cost` (Long >= 0), `unit` (`PCS`, `GR`, `ML`, `UNIT`), `category_id`, `is_active`, `photo_url` (opsional). **Tidak menyimpan stok gudang.** |
| `products` | `Product` | Katalog barang siap jual: `id`, `name` (unik), `price` (Long >= 0), `sale_type` (`satuan`, `bungkus`), `pcs_per_pack` (Int >= 1), `is_active`, `photo_url` (opsional). |
| `material_distributions` | `MaterialDistribution` | Dokumen distribusi/request stok ke outlet: `id`, `outlet_id`, `created_by`, `confirmed_by`, `status` (`DistributionStatus`), `type` (`DistributionType`: `ROUTINE`, `ADDITIONAL`), `delivery_method` (`DeliveryMethod`), `note`, `confirmation_note`, `receipt_photo_url`, `created_at`, `sent_at`, `arrived_at`, `confirmed_at`, serta `items` (array of map: `{ material_id, quantity_sent, quantity_received, note }`). |
| `daily_reports` | `DailyReport` | Header laporan tutup toko harian: `id`, `outlet_id`, `date` (`Timestamp`), `cash_revenue`, `qris_revenue`, `total_sold`, `created_by`, `review_status` (`ReportReviewStatus`: `PENDING`, `APPROVED`, `REJECTED`), `review_note`, `reviewed_by`, `reviewed_at`. Unik per `(outlet_id, date)` per tanggal kalender; pembuatan laporan ganda di tanggal sama ditolak otomatis dan diarahkan ke konfirmasi edit/update. |
| `daily_report_products` | `DailyReportProduct` | 1 dokumen per `daily_report_id` (doc ID = `daily_report_id`) yang menyimpan array `items`: `[{ product_id, quantity, price }]`. |
| `daily_report_expenses` | `DailyReportExpense` | 1 dokumen per `daily_report_id` (doc ID = `daily_report_id`) yang menyimpan array `items`: `[{ category, amount, note }]`. |
| `daily_report_damaged_materials` | `DailyReportDamagedMaterial` | 1 dokumen per `daily_report_id` (doc ID = `daily_report_id`) yang menyimpan array `items`: `[{ material_id, quantity, note }]`. |
| `notifications` | `AppNotification` | Notifikasi *in-app* lintas peran: `id`, `title`, `description`, `type` (`NotificationType`), `recipient_role`, `recipient_outlet_id`, `recipient_user_id`, `target_outlet_id`, `target_report_id`, `target_distribution_id`, `is_read`, `created_at`. |

### Siklus Status Distribusi & Request Stok (`DistributionStatus`)
- **Distribusi Rutin Pagi (Inisiatif Gudang):**
  - `DRAFT` (opsional/dijadwalkan) -> `SENT` (dikirim oleh Gudang beserta `delivery_method`) -> `ARRIVED` (ditandai tiba di outlet, `arrived_at` diisi) -> dikonfirmasi oleh Staf Outlet (wajib foto `receipt_photo_url`) menjadi `RECEIVED`, `PARTIALLY_RECEIVED`, atau `NOT_RECEIVED` (atau `CANCELLED` jika dibatalkan).
- **Request Tambahan Stok (Inisiatif Staf Outlet):**
  - Staf Outlet membuat permintaan stok (`DRAFT` dengan `type = ADDITIONAL` dan `created_by` adalah user Outlet) -> Gudang meninjau:
    - Jika **Diterima (Approved)**: status diubah menjadi `SENT` (`sent_at` & `delivery_method` diisi) -> `ARRIVED` -> dikonfirmasi oleh Staf Outlet.
    - Jika **Ditolak (Rejected)**: status diubah menjadi `CANCELLED` (dengan alasan di `confirmation_note` / `note`).

---

## 5. Arsitektur Teknis & Standar Kode

Bagian ini menjadi standar penulisan dan modifikasi kode di repositori:

### 5.1. Tech Stack Aktual
- **Konfigurasi SDK:** `minSdk = 29`, `targetSdk = 37`, `compileSdk = 37`, Java 11, Kotlin `2.4.21`, AGP `9.3.3`.
- **UI & Navigasi:** Jetpack Compose (`compose-bom:2026.02.01`), Material 3, Type-safe Navigation Compose (`2.10.0`), `androidx.core:core-splashscreen` (`1.0.0`) + `HorizontalPager` per role di `MainScreen`.
- **Backend & Async:** Firebase Auth, Cloud Firestore (`firebase-bom:35.0.0`), Kotlin Coroutines & Flow (`kotlinx-coroutines-play-services`).
- **Media, Peta, Background Sync & Penyimpanan Lokal:** Coil 3 (`3.1.0` + OkHttp), Cloudinary Android (`3.1.2`), MapLibre Android SDK (`13.7.1`), WorkManager (`2.10.1`), dan Jetpack DataStore Preferences (`1.1.7`).
- **Dependency Injection:** Manual DI melalui [`AppContainer.kt`](app/src/main/java/com/sudutcorp/sudutbulat/data/AppContainer.kt) (`DefaultAppContainer`) yang dipegang oleh `SudutBulatApplication`. **Jangan** menambahkan library Hilt/Dagger/Koin kecuali diminta secara eksplisit.

### 5.2. Prinsip Keringkasan Kode (Minimal Change)
- **Perubahan Minimal & Tepat Sasaran:** Tulis kode sesedikit dan sejelas mungkin yang menyelesaikan seluruh kebutuhan fitur.
- Gunakan komponen tema (`SBColor`, `SudutBulatTheme`, `PlusJakartaSans`), `AppContainer`, `RemoteDataSource`, komponen inti bersama, dan `Repository` yang sudah ada di codebase.
- Jangan membuat *wrapper*, *abstraction layer*, atau konfigurasi spekulatif yang tidak dibutuhkan.

### 5.3. Arsitektur & State Management
- Gunakan pola **MVI / Unidirectional Data Flow (UDF)** saat menghubungkan layar ke ViewModel:
  - `UiState` (`data class` dengan properti `val` immutable), `UiEvent` (`sealed interface`), dan `UiEffect` (`sealed interface` via `Channel` jika perlu navigasi/snackbar).
  - Mutasi state di dalam `ViewModel` **wajib** menggunakan `_state.update { it.copy(...) }`.
  - Composable menerima state dan lambda `onEvent: (UiEvent) -> Unit`, bukan instance `ViewModel` yang dioper ke sub-komponen.

### 5.4. Jetpack Compose, Performa, Navigasi & Adaptive
- **State Preservation:** Gunakan `rememberSaveable` untuk semua input form/filter/tab dan gunakan `rememberScrollState()` / `rememberLazyListState()` agar state aman saat rotasi layar atau perubahan konfigurasi. Jangan mengunci orientasi layar di `AndroidManifest.xml`.
- **Lazy Layouts:** Untuk daftar yang dinamis dan panjang, gunakan `LazyColumn` dengan parameter `key = { it.id }` dan `contentType`. Untuk daftar kecil dan terbatas (misal 2–5 kartu statis di dalam halaman yang sudah `verticalScroll`), gunakan `Column` biasa (hindari nested `LazyColumn` di dalam `verticalScroll`).
- **Stability & Flow Collection:** Gunakan `collectAsStateWithLifecycle()` saat mengamati `StateFlow` dari ViewModel (scoped sedekat mungkin dengan layar yang membutuhkan, misalnya `AiChatUiState` di rute `AiChat`). Jangan menempelkan `@Immutable` atau `@Stable` pada model yang berisi `List`/`Set`/`Map` di bawah *Strong Skipping Mode*.
- **Phase Deferral & Background Mapping:** Tunda pembacaan animasi transisi/indikator ke fase Draw/Layout (`graphicsLayer`, `drawBehind`, `offset {}`) seperti di `PredictiveBackScreenContainer`, `BottomNavigationBar`, dan `SBSegmentedTabs` (hindari `BoxWithConstraints` di dalam lazy header). Offload pemetaan stream Firestore di ViewModel ke `Dispatchers.Default`, dan gunakan build variant `demo` (R8 aktif, `isDebuggable = false`) untuk presentasi/uji performa.
- **Back Navigation (`compileSdk = 37`):** Gunakan dispatcher bawaan `ComponentActivity` / `NavigationBackHandler` (hindari membuat custom `NavigationEventDispatcher` yang tidak terhubung).

---

## 6. Status Implementasi Saat Ini

Status implementasi aktual di repositori:

1. **Lapisan Data & Keamanan (`data/model`, `data/remote`, `data/repository`, `firestore-tools`):**
   - Sudah diimplementasikan lengkap dengan validasi `require(...)`, mapper eksplisit (`FirestoreMappers.kt`), skema array tersemat (`items`), *Firestore Security Rules* (`firestore.rules`), migrasi (`001`–`016`) & seeder CLI, serta unit test di `RepositoryTest.kt` & `BackendPersistenceTest.kt`.
2. **Autentikasi, Profil & Notifikasi (`feature/auth`, `feature/profile`, `feature/notification`, `core/notification`):**
   - Verifikasi sesi otomatis saat aplikasi dibuka, layar login, lupa/ubah kata sandi, profil berbasis peran, edit profil mandiri lintas peran (`EditProfileBottomSheet`), unggah & *crop* foto profil interaktif via Cloudinary + Coil 3, sistem notifikasi *in-app* (*toast* persisten via DataStore), serta **System Push Notification selektif** (*realtime* + WorkManager 15 menit, ikon status bar monokrom, izin `POST_NOTIFICATIONS`, dan *tap deep-link*).
3. **Layar Owner (`HomeScreen.kt`, `OutletScreen.kt`, `OwnerReportScreen.kt`, `OwnerDetailOutletScreen.kt`, `OwnerDetailReportScreen.kt`, `OwnerDetailStaffScreen.kt`, `AddOutletScreen.kt`, `AddUserScreen.kt`, `OwnerNotificationScreen.kt`):**
   - Terhubung ke Firestore melalui `OwnerViewModel` (MVI), mencakup CRUD Outlet (lengkap dengan pemilih/pratinjau peta MapLibre dan foto profil outlet), CRUD Akun User/Staf, ringkasan & filter periode laporan, alur *review* laporan harian, serta **Export Laporan ke CSV** (`core/export`, `ReportCsvExportSheet.kt`) untuk semua/outlet spesifik & berbagai kurun waktu.
4. **Layar Gudang (`WarehouseHomeScreen.kt`, `DistributionScreen.kt`, `CreateDistributionScreen.kt`) & Katalog (`GudangStockScreen.kt`):**
   - `WarehouseViewModel` menangani progres distribusi pagi hari ini, preset distribusi rutin per outlet, manajemen *draft*, pilihan metode pengiriman (`DeliveryMethod`), penandaan status tiba (`ARRIVED`), serta Approve/Reject request stok dari outlet.
   - `GudangStockScreen` (Katalog `Material`, `MaterialCategory`, & `Product`) ditangani oleh `CatalogViewModel` tersendiri dengan tampilan *grid*, detail item, dan unggah foto Cloudinary sehingga dapat dipakai bersama oleh Gudang maupun Owner.
5. **Layar Staf Outlet (`OutletHomeScreen.kt`, `OutletStockScreen.kt`, `OutletReportScreen.kt`):**
   - Terhubung ke Firestore melalui `OutletViewModel` (toggle status buka/tutup outlet, pengingat distribusi `ARRIVED`, konfirmasi penerimaan stok dengan foto bukti terima wajib, pengajuan request tambahan stok, serta ringkasan, riwayat, export CSV laporan outlet, dan form input/revisi Laporan Harian dengan penolakan otomatis duplikasi per tanggal).
