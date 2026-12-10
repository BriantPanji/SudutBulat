# Product Requirements Document (PRD) — Fitur AI Business Assistant (SudutBulat)

> **Catatan Tim:**
> Dokumen ini adalah acuan utama (**Single Source of Truth**) pendamping [`PRD.md`](PRD.md) khusus untuk pengembangan fitur **AI Business Assistant Chatbot** di aplikasi **SudutBulat** (`com.sudutcorp.sudutbulat`). Seluruh aturan bisnis dasar, skema Firestore, dan standar kode pada [`PRD.md`](PRD.md) tetap berlaku penuh. Jangan menambahkan fitur di luar ruang lingkup yang disepakati di dokumen ini.

---

## 1. Gambaran Umum & Tujuan Fitur

- **Nama Fitur:** AI Business Assistant (Chatbot Analisis Bisnis)
- **Target Pengguna:** Eksklusif untuk **Owner (`Role.OWNER`)**. Fitur ini **tidak boleh** muncul maupun dapat diakses oleh role `Role.WAREHOUSE` dan `Role.OUTLET`.
- **Tujuan Utama:** Membantu Owner mengambil keputusan bisnis harian dan strategis langsung dari aplikasi Android dengan tiga kapabilitas utama:
  1. **Analisis Faktual:** Merangkum penjualan (Cash & QRIS), performa outlet, pengeluaran operasional, distribusi stok, dan kerugian bahan rusak pada rentang waktu tertentu.
  2. **Rekomendasi Operasional:** Mengidentifikasi produk berkinerja rendah, bahan mentah yang paling sering rusak/rugi, serta produk/stok yang layak diperbanyak di tiap outlet.
  3. **Saran & Prediksi Event:** Memberikan saran produk yang potensial diperbanyak menjelang hari ramai atau event tertentu (akhir pekan, hari libur nasional, Ramadan/Lebaran, promo, dll.) berdasarkan pola historis tiap outlet.
- **Prinsip Biaya:** Seluruh komponen fitur menggunakan layanan **gratis / Free Tier** tanpa memerlukan backend server terpisah.

---

## 2. Batasan Ruang Lingkup & Aturan Anti-Halusinasi

### 2.1. Ruang Lingkup (In-Scope vs Out-of-Scope)
- **Masuk Ruang Lingkup:**
  - Eksekusi AI langsung dari aplikasi Android menggunakan **Google Gemini Developer API (AI Studio Free Tier)** via REST (`HttpURLConnection` + `kotlinx-serialization-json`) dengan pola **Structured RAG (Function Calling)**.
  - Pembacaan data operasional bersifat **read-only** dari koleksi Firestore yang sudah ada melalui `Repository` di `AppContainer`.
  - Penyimpanan riwayat percakapan secara **persisten di lokal perangkat menggunakan penyimpanan file internal bawaan Android (`Context.filesDir` JSON, tanpa SQLite)** agar hemat kuota Spark Plan dan tetap dapat dibaca secara *offline*.
- **Di Luar Ruang Lingkup:**
  - Pembuatan backend server terpisah (Cloud Functions / Express / FastAPI) dan Vector Database eksternal.
  - Aksi tulis/ubah/hapus data operasional melalui chat (chatbot hanya menganalisis, tidak memodifikasi Firestore).
  - Pelacakan sisa stok aktual outlet maupun stok gudang (mengikuti batasan di [`PRD.md`](PRD.md) Bagian 2).

### 2.2. Aturan Ketat Anti-Halusinasi (Factual Grounding)
Karena AI digunakan untuk keputusan bisnis, **LLM tidak boleh menghitung sendiri atau mengarang angka**. Seluruh tim wajib menerapkan 5 aturan berikut:

1. **Kalkulasi Deterministik di Kode Kotlin:** Semua penjumlahan, rata-rata, persentase kerusakan, *moving average*, dan pemeringkatan produk/outlet dihitung oleh kelas `AiAnalyticsEngine` (Kotlin murni) dari data Firestore. LLM hanya menerima angka matang dalam format JSON terstruktur untuk dinarasikan.
2. **Temperature Rendah (`0.1` – `0.2`):** Konfigurasi generasi model dibuat deterministik agar jawaban fokus pada fakta data, bukan spekulasi.
3. **Kejujuran terhadap Batasan Skema Data:**
   - Di skema Firestore saat ini, `daily_report_products` mencatat **Produk (`Product`, memiliki `price`)**, sedangkan `daily_report_damaged_materials` mencatat **Bahan Mentah (`Material`, memiliki `cost`)**, dan **belum ada tabel resep/BOM** yang memetakan `Product` ke `Material`.
   - Oleh karena itu, saat Owner menanyakan *"produk paling tidak menguntungkan berdasarkan penjualan & kerusakan"*, sistem **dilarang mengarang HPP/margin fiktif**. `AiAnalyticsEngine` wajib mengembalikan omzet & volume per produk serta kerugian bahan rusak & pengeluaran operasional secara terpisah dan transparan, disertai catatan keterbatasan bila pemetaan resep belum tersedia.
4. **Ambang Batas Kecukupan Data (*Confidence Flag*):**
   - `< 7 hari` data laporan pada periode yang diminta → `confidence = LOW` (AI wajib memberi peringatan bahwa data masih terlalu sedikit untuk rekomendasi/prediksi kuat).
   - `7 – 29 hari` → `confidence = MEDIUM`.
   - `>= 30 hari` → `confidence = HIGH`.
   - Untuk pertanyaan event yang belum memiliki catatan historis event serupa, jawaban **wajib dipisah secara eksplisit** menjadi: **(a) Fakta Data Toko** (menggunakan pola hari ramai/akhir pekan terdekat) dan **(b) Saran Umum (Bukan Fakta Data)**.
5. **Bukti Data di UI (*Evidence Card*):** Setiap respons AI yang memanggil tool wajib menampilkan kartu ringkasan metrik/angka sumber secara langsung di bawah gelembung pesan AI (periode tanggal, cakupan outlet, angka kunci) agar Owner dapat memverifikasi klaim AI secara instan.

---

## 3. Arsitektur Sistem & Tech Stack

### 3.1. Alur Data (*Structured RAG via Function Calling*)

```mermaid
flowchart TD
    UI["AiChatScreen (Jetpack Compose)"] -->|"AiChatUiEvent"| VM["AiChatViewModel (MVI)"]
    VM -->|"Simpan / Muat Riwayat"| ROOM["Room Database Lokal (ai_chat_sessions, ai_chat_messages)"]
    VM -->|"Kirim Pertanyaan + Konteks"| SVC["AiBusinessAssistantService (Firebase AI Logic - Gemini 2.5 Flash)"]
    SVC -->|"Request Function Call"| REG["AiToolRegistry"]
    REG -->|"Hitung Metrik Deterministik (Dispatchers.Default)"| ENG["AiAnalyticsEngine"]
    ENG -->|"Read-Only Query"| REPO["Existing Repositories (DailyReport, Distribution, Outlet, Material, Product)"]
    REPO -->|"Firestore Spark Plan"| FS[("Cloud Firestore")]
    ENG -->|"JSON Angka Fakta + EvidenceSummary"| SVC
    SVC -->|"Narasi Analisis + Evidence Card"| VM
    VM -->|"StateFlow AiChatUiState"| UI
```

### 3.2. Tech Stack & Ketergantungan Baru
Seluruh teknologi di bawah selaras dengan konfigurasi aktual proyek (`minSdk = 29`, `compileSdk = 37`, Kotlin `2.4.21`, AGP `9.3.3`, `firebase-bom:35.0.0`, Manual DI via `AppContainer.kt`):

| Komponen | Teknologi | Biaya / Paket | Catatan Integrasi |
| :--- | :--- | :--- | :--- |
| **LLM & Function Calling** | **Google Gemini Developer API** (`gemini-3.5-flash`, fallback `gemini-3.5-flash-lite`) via `HttpURLConnection` | **Gratis** (AI Studio Free Tier) | Tanpa dependensi SDK baru; key disimpan di `local.properties` (gitignored) dan diinjeksi melalui `BuildConfig.GEMINI_API_KEY`. |
| **Sumber Data Bisnis** | **Cloud Firestore** | **Gratis** (Spark Plan) | Memanfaatkan repository yang sudah ada di `data/repository/` secara *read-only* dengan *snapshot cache* TTL 5 menit. |
| **Penyimpanan Riwayat Lokal** | **Android Internal File Storage** (`Context.filesDir` + atomic JSON via `kotlinx.serialization`) | **Gratis** (Bawaan Android, tanpa SQLite) | Menyimpan sesi & pesan chat beserta ringkasan bukti data secara lokal terisolasi per akun Owner (`FileAiChatLocalStore`). |
| **Serialisasi Tool/Evidence** | `kotlinx-serialization-json:1.11.0` | **Gratis** (Sudah terpasang) | Untuk serialisasi payload Function Calling, `EvidenceCard`, dan file riwayat lokal. |
| **Dependency Injection** | Manual DI di [`AppContainer.kt`](app/src/main/java/com/sudutcorp/sudutbulat/data/AppContainer.kt) | — | **Jangan** menambahkan Hilt/Dagger/Koin. |

### 3.3. Strategi Hemat Kuota (Firestore Spark & Gemini Free Tier)
- **Snapshot Cache Per Sesi:** `AiAnalyticsEngine` menyimpan *cache* sementara di memori untuk koleksi master (`outlets`, `materials`, `products`) dan hasil query periode yang sama selama sesi chat berlangsung (dengan tombol *refresh* data jika diperlukan), sehingga tidak berulang kali membaca Firestore pada percakapan lanjutan.
- **Batas Rentang Query:** Default analisis adalah `30 hari terakhir` (maksimal `90 hari` per pemanggilan tool) agar penggunaan kuota read Firestore dan token input tetap terkendali.
- **Penanganan Rate Limit (HTTP 429 / Quota Exceeded):** Tampilkan pesan ramah dengan saran coba lagi beberapa saat, dan gunakan *in-flight guard* agar Owner tidak dapat mengirim dua pesan bersamaan saat AI masih memproses.

---

## 4. Desain Structured RAG — Kontrak Tool & Rumus Analitik

Model Gemini didaftarkan 5 *Function Declarations* di `AiToolRegistry`. Seluruh perhitungan dikerjakan di `AiAnalyticsEngine` pada `Dispatchers.Default`.

### 4.1. Daftar Tool & Sumber Data Firestore
Seluruh tool mendukung parameter rentang waktu `days_lookback` maupun rentang tanggal spesifik `start_date` / `end_date` (`YYYY-MM-DD`, maks. 180 hari) serta `outlet_query` opsional, dengan konteks tanggal hari ini yang disuntikkan dinamis ke `system_instruction`. Bila AI memanggil >1 tool dalam satu giliran, kartu `Bukti Pendukung` menggabungkan metrik dari seluruh tool tersebut (`mergeEvidences`).

| Nama Tool | Parameter | Sumber Repository / Koleksi | Output Deterministik yang Dikembalikan |
| :--- | :--- | :--- | :--- |
| `get_sales_and_revenue_summary` | `days_lookback`, `start_date?`, `end_date?`, `outlet_query?` | `DailyReportRepository` (`daily_reports`, `daily_report_expenses`), `OutletRepository` (`outlets`) | Total omzet (`cash_revenue + qris_revenue`), komposisi Cash vs QRIS, total terjual (`total_sold`), total pengeluaran beserta **rincian per `ExpenseCategory` (`GAS`, `PLASTIC_BAG`, `OTHER`) & per outlet**, perbandingan terhadap `daily_target`, laporan `REJECTED` dikecualikan, `confidence`. |
| `get_product_performance` | `days_lookback`, `start_date?`, `end_date?`, `outlet_query?` | `DailyReportRepository` (`daily_report_products`), `ProductRepository` (`products`) | Daftar produk terurut dari terlaris hingga paling rendah: total unit terjual (`quantity`), total pcs ekuivalen (`quantity * pcs_per_pack`), total omzet (`quantity * price`), kontribusi persentase omzet. |
| `get_damaged_materials_analysis` | `days_lookback`, `start_date?`, `end_date?`, `outlet_query?` | `DailyReportRepository` (`daily_report_damaged_materials`), `MaterialRepository` (`materials`) | Total kuantitas rusak per bahan (`material_id`), estimasi kerugian (`quantity * material.cost`), rasio rusak vs distribusi diterima (`null` jika pembagi 0), daftar alasan (`note`) terbanyak, dan ranking outlet dengan kerugian tertinggi. |
| `get_outlet_supply_recommendations` | `days_lookback`, `start_date?`, `end_date?`, `outlet_query?` | `DailyReportRepository`, `MaterialDistributionRepository` (`material_distributions`), `OutletRepository`, `MaterialRepository`, `ProductRepository` | Rekomendasi suplai per outlet berdasarkan tren 7 hari vs periode, frekuensi request stok tambahan (`DistributionType.ADDITIONAL`), bahan yang paling sering diminta tambahan, dan kerugian kerusakan. |
| `get_event_and_peak_day_analysis` | `event_name?`, `days_lookback`, `start_date?`, `end_date?`, `outlet_query?` | `DailyReportRepository` (`daily_reports`, `daily_report_products`), `OutletRepository` | Perbandingan rata-rata penjualan & produk terlaris pada **Akhir Pekan (Sabtu–Minggu)** vs **Hari Kerja (Senin–Jumat)** per outlet, serta flag `has_historical_event_data = false` untuk event khusus tanpa tag historis. |

### 4.2. Rumus Inti `AiAnalyticsEngine`
- **Total Omzet:** `sum(cash_revenue + qris_revenue)` (hanya menghitung laporan berstatus `APPROVED` dan `PENDING`; laporan `REJECTED` dikecualikan dan jumlahnya dicatat di metadata).
- **Estimasi Kerugian Bahan Rusak:** `sum(damaged.quantity * material.cost)`.
- **Rasio Kerusakan Bahan (`damageRate`):** `totalDamagedQty / totalReceivedDistributionQty` (jika `totalReceivedDistributionQty == 0`, kembalikan `null` agar tidak terjadi pembagian nol atau angka palsu).
- **Tren Pertumbuhan Produk (`trendPercent`):** `((avg7Days - avg30Days) / avg30Days) * 100`.
- **Sinyal Kekurangan Suplai Outlet:** Jumlah dokumen `material_distributions` dengan `type == ADDITIONAL` dan status bukan `CANCELLED` dalam `daysLookback` hari terakhir.

### 4.3. Struktur Format Jawaban AI & Guardrail Keamanan
- **Guardrail Ruang Lingkup (`AiChatGuardrail`):** Memvalidasi dan memblokir permintaan di luar konteks bisnis SudutBulat maupun percobaan *prompt injection* sebelum memanggil API Gemini, serta membungkus input pengguna dengan `<user_question>...</user_question>`.
- **Format Conclusion-First (Target 80–150 kata):**
  1. **Kesimpulan:** Langsung menjawab pertanyaan Owner di 1–2 kalimat inti + maksimal 3–4 poin rekomendasi/tindakan konkret per produk atau outlet.
  2. **Bukti Pendukung:** Maksimal 2–3 poin singkat berisi angka kunci dari tool yang menopang kesimpulan (detail metrik lengkap tersedia pada kartu `Bukti Pendukung` yang terlipat secara default di bawah bubble AI).
  3. **Catatan (opsional, maks. 1 kalimat):** Hanya tampil jika `confidence = LOW`, data kosong, belum ada resep Produk↔Bahan, atau `has_historical_event_data = false`.

---

## 5. Penyimpanan Lokal Persisten (Jetpack Room)

Riwayat chat disimpan lokal di perangkat menggunakan **Room Database** (`SudutBulatAiDatabase`) agar tidak membebani kuota Firestore.

### 5.1. Skema Tabel Room (`data/local/ai/`)

| Nama Tabel | Entity Kotlin | Kolom Utama |
| :--- | :--- | :--- |
| `ai_chat_sessions` | `AiChatSessionEntity` | `id` (PK, UUID String), `ownerUserId` (String — isolasi per akun Owner), `title` (String, ringkasan dari pesan pertama), `createdAt` (Long), `updatedAt` (Long). |
| `ai_chat_messages` | `AiChatMessageEntity` | `id` (PK, UUID String), `sessionId` (FK ke `ai_chat_sessions.id`, `ON DELETE CASCADE`, terindeks), `sender` (`USER` / `ASSISTANT`), `content` (String), `evidenceJson` (String?, JSON serialisasi daftar metrik bukti), `confidence` (`LOW` / `MEDIUM` / `HIGH` / `null`), `createdAt` (Long). |

### 5.2. Aturan Penyimpanan & Privasi Lokal
- Entity beranotasi `@Entity` hanya hidup di paket `data/local/ai/` dan dimapping ke model UI/domain di `AiChatRepository` (tidak diekspos langsung ke Composable).
- Seluruh query Room memakai `ownerUserId` dari sesi aktif agar jika akun berganti di perangkat yang sama, riwayat chat tidak bercampur.
- Menyediakan aksi **Sesi Baru** dan **Hapus Riwayat** (beserta pembersihan otomatis sesi lokal saat Owner memilih hapus).

---

## 6. Desain UX, Navigasi & Standar Performa Jetpack Compose

### 6.1. Titik Masuk & Navigasi
- **Entry Point:** Mengaktifkan komponen [`AIFab.kt`](app/src/main/java/com/sudutcorp/sudutbulat/core/components/AIFab.kt) yang sudah tersedia di `core/components/` (menambahkan `.clickable(onClick = onClick)` setelah `.clip(...)` dan `contentDescription` dari `stringResource`). `AIFab` hanya dirender pada layar utama saat `currentUser.role == Role.OWNER`.
- **Route Baru:** Menambahkan `@Serializable data object AiChat : OwnerSubRoutes` pada [`AppRoutes.kt`](app/src/main/java/com/sudutcorp/sudutbulat/navigation/AppRoutes.kt), dinavigasikan menggunakan `navigateSingle(OwnerSubRoutes.AiChat)` dan kembali dengan `popBackStackSafe()`.

### 6.2. Komponen Layar (`AiChatScreen`)
1. **Top App Bar:** Tombol kembali, judul *"Asisten Bisnis AI"*, tombol **Segarkan Data** (invalidasi cache snapshot Firestore), tombol **Riwayat Sesi** (membuka *ModalBottomSheet* daftar sesi lokal), dan tombol **Chat Baru**.
2. **Empty State & Quick-Prompt Chips:** Saat sesi kosong, tampilkan 3–4 pertanyaan pemantik siap klik (menggunakan `Column` biasa karena jumlah statis dan kecil), contohnya:
   - *"Produk apa yang paling tidak menguntungkan 30 hari terakhir?"*
   - *"Produk apa yang sebaiknya diperbanyak di tiap outlet?"*
   - *"Saran produk untuk persiapan akhir pekan/event di tiap outlet"*
   - *"Outlet mana yang kerugian bahan rusaknya paling tinggi minggu ini?"*
3. **Daftar Pesan (`LazyColumn`):**
   - Wajib menggunakan `key = { it.id }` (String primitif) dan `contentType = { it.contentType }` (`USER_BUBBLE`, `AI_BUBBLE`, `LOADING_INDICATOR`).
   - Bubble jawaban AI dilengkapi tombol **Salin** (clipboard di-hoist di screen) serta kartu **Bukti Pendukung** *collapsible* (terlipat secara default) di bawahnya.
   - Jika permintaan gagal atau dihentikan, tampilkan banner inline **Coba Lagi** tanpa menduplikasi pesan user.
4. **Input Bar (Edge-to-Edge):** Menggunakan `Modifier.navigationBarsPadding().imePadding()` agar input tetap rapi di atas keyboard pada SDK 35–37; tombol kirim berubah menjadi tombol **Stop** saat AI sedang memproses.

### 6.3. Standar Performa Compose & Arsitektur MVI
- **Kontrak MVI (`feature/aichat/`):**
  - `AiChatUiState` (`data class` immutable, **tanpa** `@Immutable`/`@Stable` karena berisi `List<AiChatMessageUi>` — sesuai *Strong Skipping Mode* di [`PRD.md`](PRD.md) Bagian 5.4).
  - `AiChatUiEvent` (`sealed interface`: `InputChanged`, `SendMessage`, `QuickPromptClicked`, `NewSessionClicked`, `SelectSession`, `DeleteSession`, `RetryLastMessage`).
  - `AiChatUiEffect` (`sealed interface` via `Channel<AiChatUiEffect>(Channel.BUFFERED)` untuk *snackbar* error & *auto-scroll* ke pesan terbaru).
  - Mutasi state di `AiChatViewModel` wajib menggunakan `_state.update { it.copy(...) }`.
- **Observasi & State Preservation:**
  - Composable menerima `state: AiChatUiState` dan `onEvent: (AiChatUiEvent) -> Unit` (bukan instance `ViewModel` ke sub-komponen).
  - Mengamati `StateFlow` dengan `collectAsStateWithLifecycle()`.
  - Menggunakan `rememberSaveable` untuk teks draft input dan `rememberLazyListState()` untuk posisi scroll agar aman saat rotasi layar.
  - Tidak ada I/O, query DB, atau pemanggilan jaringan di body Composable; semua pekerjaan analitik/DB dijalankan di `viewModelScope` dengan `Dispatchers.Default` / `Dispatchers.IO`.
  - Semua teks statis UI disimpan di `res/values/strings.xml` (`stringResource`) dan menggunakan tipografi/warna tema (`SudutBulatTheme`, `SBColor`, `MaterialTheme.typography`).

---

## 7. Struktur File & Integrasi Codebase

Penambahan file dibuat seminimal mungkin mengikuti struktur modul yang sudah ada di proyek:

```text
app/src/main/java/com/sudutcorp/sudutbulat/
├── core/components/
│   └── AIFab.kt                         # [MODIFY] Tambah clickable & stringResource
├── navigation/
│   ├── AppRoutes.kt                     # [MODIFY] Tambah OwnerSubRoutes.AiChat
│   └── AppNavigation.kt / MainScreen.kt # [MODIFY] Tampilkan AIFab khusus OWNER & daftarkan rute
├── data/
│   ├── AppContainer.kt                  # [MODIFY] Registrasi Room DB, AiChatRepository, AiChatViewModel
│   ├── local/ai/
│   │   ├── AiChatDatabase.kt            # [NEW] RoomDatabase (ai_chat_sessions, ai_chat_messages)
│   │   ├── AiChatEntities.kt            # [NEW] AiChatSessionEntity, AiChatMessageEntity
│   │   └── AiChatDao.kt                 # [NEW] Query Flow sesi & pesan per ownerUserId
│   └── repository/
│       └── AiChatRepository.kt          # [NEW] Abstraksi penyimpanan Room + mapping model
└── feature/aichat/
    ├── AiAnalyticsEngine.kt             # [NEW] Kalkulasi deterministik dari Firestore repositories
    ├── AiToolRegistry.kt                # [NEW] Deklarasi & eksekutor Function Calling Gemini
    ├── AiBusinessAssistantService.kt    # [NEW] Klien Firebase AI Logic (Gemini) + System Prompt
    ├── AiChatUiModels.kt                # [NEW] AiChatUiState, AiChatUiEvent, AiChatUiEffect, EvidenceCardUi
    ├── AiChatViewModel.kt               # [NEW] Orkestrasi MVI, sesi Room, & panggilan AI
    ├── AiChatScreen.kt                  # [NEW] Layar utama chat + bottom sheet riwayat sesi
    └── AiChatComponents.kt              # [NEW] Bubble chat, EvidenceCard, QuickPromptSection
```

---

## 8. Keamanan, RBAC & Rencana Pengujian

### 8.1. Keamanan & RBAC
- **Guard Berlapis:** Tombol `AIFab` hanya muncul untuk `Role.OWNER`, rute `OwnerSubRoutes.AiChat` memverifikasi peran aktif sebelum dibuka, dan `AiChatViewModel` memeriksa `authRepository` + `userRepository` sebelum mengeksekusi tool.
- **Read-Only Enforcement:** `AiAnalyticsEngine` hanya memanggil fungsi baca (`get*`) dari repository yang ada dan tidak pernah menerima referensi fungsi tulis.
- **Proteksi API Key:** Tidak menaruh API key mentah di source code atau repositori Git; gunakan konfigurasi resmi Firebase AI Logic + Firebase App Check.

### 8.2. Strategi Pengujian
1. **Unit Test Analitik (`AiAnalyticsEngineTest`):**
   - Verifikasi perhitungan omzet, pengecualian laporan `REJECTED`, estimasi kerugian bahan rusak, pembagian nol (`damageRate == null`), skor rekomendasi outlet, dan klasifikasi `confidence` (`LOW`/`MEDIUM`/`HIGH`).
2. **Unit Test ViewModel (`AiChatViewModelTest`):**
   - Menggunakan fake `AiBusinessAssistantService` dan fake `AiChatRepository` dengan `kotlinx-coroutines-test` untuk memastikan alur kirim pesan, penyimpanan sesi, *in-flight guard*, serta penanganan error kuota/jaringan.
3. **Verifikasi Manual (QA Checklist):**
   - Pastikan akun `WAREHOUSE` dan `OUTLET` tidak melihat `AIFab` dan tidak bisa membuka layar AI.
   - Uji 3 kategori pertanyaan utama Owner dan cocokkan angka pada **Evidence Card** dengan layar `OwnerReportScreen` secara langsung.
   - Uji pertanyaan di luar data (misal event yang belum ada di database) untuk memastikan AI memisahkan *Fakta Data* vs *Saran Umum* dan tidak mengarang angka.
   - Uji tutup-buka aplikasi dan rotasi layar untuk memastikan riwayat chat tersimpan utuh di Room.

---

## 9. Roadmap Implementasi

- **Fase 1 (MVP — Fokus Saat Ini):**
  - Setup dependensi `firebase-ai` + Room (KSP) + `AppContainer.kt`.
  - Implementasi `AiAnalyticsEngine` + 5 tool Function Calling + unit test.
  - Implementasi Room lokal (`AiChatDatabase`, `AiChatDao`, `AiChatRepository`).
  - Implementasi `AiChatViewModel`, `AiChatScreen`, Evidence Card, dan integrasi `AIFab` khusus Owner.
- **Fase 2 (Pengembangan Lanjutan — Opsional):**
  - Penambahan field opsional `event_tag` pada `daily_reports` atau koleksi `calendar_events` agar analisis event historis otomatis terukur.
  - Pemetaan opsional resep (`Product` ↔ `Material`) jika bisnis mulai membutuhkan kalkulasi HPP/margin bersih per produk.
