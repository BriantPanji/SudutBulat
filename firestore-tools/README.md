# SudutBulat — Firestore Tools (Seeder, Migration & Rules CLI)

Tools berbasis Node.js (`firebase-admin`) untuk menjalankan **Seeder**, **Migration**, dan **Deploy Security Rules** pada database Cloud Firestore aplikasi **SudutBulat**.

## 1. Persiapan & Konfigurasi (`.env`)

1. Masuk ke folder `firestore-tools` dan install dependencies:
   ```bash
   cd firestore-tools
   npm install
   ```
2. Salin `.env.example` menjadi `.env` di **root project** (`SudutBulat/.env`):
   ```bash
   cp ../.env.example ../.env
   ```
3. Isi kredensial Service Account Firebase di file `.env` root project (pilih salah satu):
   - **Cara 1 (File JSON):** Unduh file JSON Service Account dari *Firebase Console -> Project Settings -> Service accounts -> Generate new private key*, simpan sebagai `serviceAccountKey.json` di root project (`SudutBulat/serviceAccountKey.json`).
   - **Cara 2 (Inline `.env`):** Isi variabel `FIREBASE_PROJECT_ID`, `FIREBASE_CLIENT_EMAIL`, dan `FIREBASE_PRIVATE_KEY` di `.env`.

---

## 2. Daftar Command CLI

Jalankan seluruh command di bawah ini dari dalam folder `firestore-tools/`:

### Generator (Membuat File Baru)
- **Buat Seeder Baru:**
  ```bash
  npm run make:seed <nama_seeder>
  # Contoh: npm run make:seed promos -> membuat seed/promos.seed.js
  ```
- **Buat Migration Baru:**
  ```bash
  npm run make:migration <nama_migrasi>
  # Alias: npm run make:migrations <nama_migrasi>
  # Contoh: npm run make:migration add_note_to_products -> membuat migrations/016_add_note_to_products.js
  ```

### Seeder (Mengisi Data Awal Sesuai `PRD.md`)
- **Jalankan Semua Default Seeder:**
  ```bash
  npm run seed
  ```
- **Jalankan 1 Seeder Spesifik:**
  ```bash
  npm run seed materials
  npm run seed users
  ```

### Migration (Menjalankan Perubahan Skema)
- **Jalankan Migrasi Baru (Pending):**
  ```bash
  npm run migrate
  ```
- **Lihat Status Migrasi:**
  ```bash
  npm run migrate:status
  ```
- **Rollback Batch Migrasi Terakhir:**
  ```bash
  npm run migrate:rollback
  ```
- **Reset Seluruh Koleksi + Migrate (+ Seed):**
  ```bash
  npm run migrate:fresh
  npm run migrate:fresh -- --seed
  ```

### Security Rules
- **Deploy `firestore.rules` ke Cloud Firestore:**
  ```bash
  npm run deploy:rules
  ```

### Generator Data Harian Acak (Otomatis Tanggal Hari Ini)
Menghasilkan data operasional harian acak (**distribusi rutin**, **request tambahan stok**, dan **laporan harian**) berdasarkan master data aktif yang sudah ada di Firestore — **tidak pernah** membuat akun, outlet, material, atau produk baru.
```bash
npm run generate:daily                         # Semua fitur harian (hari ini)
npm run generate:daily -- routine              # Distribusi rutin hari ini saja
npm run generate:daily -- requests --count=3   # 3 request tambahan stok hari ini
npm run generate:daily -- distributions        # Rutin + request tambahan hari ini
npm run generate:daily -- reports --overwrite  # Laporan harian hari ini (timpa jika sudah ada)
```

---

## 3. Data Default Seeder (Sesuai `PRD.md`)

Urutan eksekusi default di `seed/index.js`:

1. **`outlets.seed.js`**: 4 Outlet Gerobakan Menetap di Kota Medan (`Sudirman` [`outlet_sudirman`], `Gajah Mada` [`outlet_gajah_mada`], `Dr. Mansyur` [`outlet_mansyur`], dan `Ringroad Setia Budi` [`outlet_ringroad`]) lengkap dengan koordinat, jam buka/tutup, target harian, dan `routine_preset`.
2. **`users.seed.js`**:
   - `owner` (`sudutlain.dev@gmail.com`) — Role Owner
   - `gudang` & `gudang2` (`sdb.gudang@gmail.com`, `sdb.gudang2@gmail.com`) — 2 Pegawai untuk 1 Gudang
   - `staff` & `staff2` — 2 Staf di Outlet Sudirman
   - `staff_gajah_mada`, `staff_mansyur`, `staff_ringroad` — Staf di masing-masing outlet lainnya
   *(Password default Firebase Auth: `password`)*
3. **`material_categories.seed.js`**: 3 kategori master bahan mentah (`Bumbu`, `Saus`, `Tahu`).
4. **`materials.seed.js`**: Katalog bahan mentah/stok (`Tahu Bulat Original pcs`, `Tahu Bulat Pedas pcs`, `Tahu Bulat Keju pcs`, `Saus Sambal pcs`, `Chilly Oil botol/unit`, `Bubuk Bumbu gr`) terhubung ke `category_id`.
5. **`products.seed.js`**: Katalog produk matang siap jual (Satuan & Bungkus 5 pcs).
6. **`distributions.seed.js`**: Distribusi rutin pagi hari ini ke Sudirman (`RECEIVED`) dan Gajah Mada (`SENT`) lengkap dengan `delivery_method` & `arrived_at`, request tambahan stok dari Gajah Mada (`DRAFT`), serta riwayat distribusi 1, 3, dan 7 hari lalu lintas status. Outlet Dr. Mansyur (`outlet_mansyur`) & Ringroad Setia Budi (`outlet_ringroad`) sengaja belum diberi distribusi pagi untuk menampilkan indikator outlet belum terdistribusi di UI Gudang.
7. **`daily_reports.seed.js`**: Contoh laporan tutup toko harian lengkap dengan rincian produk terjual (Cash & QRIS), pengeluaran mandiri outlet (Gas LPG, plastik, minyak goreng, lidi tusuk, saus umum), bahan rusak, serta status *review*.
8. **`notifications.seed.js`**: Data awal notifikasi *in-app* lintas role (`owner`, `warehouse`, `outlet`) yang terhubung ke ID outlet, distribusi, dan laporan di atas.

---

## 4. Daftar Migrasi Tersedia (`migrations/`)

Migrasi `001` s.d. `016` mencakup penyesuaian bertahap skema Firestore sesuai perkembangan aplikasi:
- `001`–`005`: Standarisasi satuan bahan, flag aktif/buka, jadwal & target outlet, serta tipe penjualan produk (`sale_type`, `pcs_per_pack`).
- `006`–`010`: Koleksi `material_categories`, tipe distribusi (`type`), `routine_preset` outlet, status *review* laporan harian, serta `delivery_method` & `arrived_at` distribusi.
- `011`–`016`: Kelengkapan koordinat outlet, koleksi `notifications`, penghapusan field `username` pada `users`, penambahan `photo_url` pada katalog (`materials`, `products`) & `outlets`, serta penambahan field opsional `phone` pada `users`.
