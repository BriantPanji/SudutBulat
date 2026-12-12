const { COLLECTIONS, batchUpsert } = require("../scripts/helpers");

const COLLECTION = COLLECTIONS.NOTIFICATIONS;

/**
 * Seeder notifikasi lintas role (`owner`, `warehouse`, `outlet`) yang 100% selaras
 * dengan ID dokumen, jumlah unit, alasan, dan timestamp dari:
 * - `outlets.seed.js`
 * - `users.seed.js`
 * - `distributions.seed.js`
 * - `daily_reports.seed.js`
 */
function buildNotifications(admin) {
  const Timestamp = admin.firestore.Timestamp;
  const now = new Date();
  const at = (daysAgo, hour, minute) =>
    Timestamp.fromDate(
      new Date(now.getFullYear(), now.getMonth(), now.getDate() - daysAgo, hour, minute, 0)
    );

  return [
    // ================= OWNER (Keamanan Overall & Laporan) =================
    {
      id: "notif_owner_report_anomaly_sudirman",
      title: "Laporan perlu ditinjau — Outlet Sudirman",
      description:
        "Laporan harian mencurigakan: pengeluaran Lainnya Rp235.000 (Servis kompor mawar & ganti selang regulator di bengkel Jl. Juanda).",
      type: "REPORT_ANOMALY",
      recipient_role: "owner",
      recipient_outlet_id: null,
      recipient_user_id: null,
      target_outlet_id: "outlet_sudirman",
      target_report_id: "report_sudirman_d4",
      target_distribution_id: null,
      is_read: false,
      created_at: at(4, 21, 30),
    },
    {
      id: "notif_owner_outlet_open_sudirman",
      title: "Outlet Sudirman sekarang Buka",
      description:
        "Staf Dimas Prasetyo mengubah status operasional Outlet Sudirman menjadi Buka.",
      type: "OUTLET_STATUS_CHANGED",
      recipient_role: "owner",
      recipient_outlet_id: null,
      recipient_user_id: null,
      target_outlet_id: "outlet_sudirman",
      target_report_id: null,
      target_distribution_id: null,
      is_read: true,
      created_at: at(0, 9, 0),
    },

    // ================= GUDANG (WAREHOUSE — Seluruh Aktivitas Distribusi) =================
    {
      id: "notif_wh_request_gajah_mada",
      title: "Permintaan distribusi tambahan — Outlet Gajah Mada",
      description:
        "Outlet Gajah Mada meminta tambahan 2 bahan (153 unit). Minta tambahan stok siang, pesanan area Gajah Mada & Petisah ramai.",
      type: "DISTRIBUTION_REQUESTED",
      recipient_role: "warehouse",
      recipient_outlet_id: null,
      recipient_user_id: null,
      target_outlet_id: "outlet_gajah_mada",
      target_report_id: null,
      target_distribution_id: "dist_request_gajah_mada",
      is_read: false,
      created_at: at(0, 11, 20),
    },
    {
      id: "notif_wh_confirmed_sudirman",
      title: "Distribusi diterima — Outlet Sudirman",
      description:
        "Outlet Sudirman mengonfirmasi distribusi rutin diterima lengkap (1.125 unit).",
      type: "DISTRIBUTION_CONFIRMED",
      recipient_role: "warehouse",
      recipient_outlet_id: null,
      recipient_user_id: null,
      target_outlet_id: "outlet_sudirman",
      target_report_id: null,
      target_distribution_id: "dist_morning_sudirman",
      is_read: true,
      created_at: at(0, 7, 30),
    },
    {
      id: "notif_wh_issue_mansyur",
      title: "Kendala distribusi — Outlet Dr. Mansyur",
      description:
        "Distribusi rutin di Outlet Dr. Mansyur diterima sebagian (970/980 unit). Catatan: Tahu original kurang 10 pcs karena wadah terguncang di jalan rusak Padang Bulan.",
      type: "DISTRIBUTION_ISSUE",
      recipient_role: "warehouse",
      recipient_outlet_id: null,
      recipient_user_id: null,
      target_outlet_id: "outlet_mansyur",
      target_report_id: null,
      target_distribution_id: "dist_yday_mansyur",
      is_read: false,
      created_at: at(1, 7, 50),
    },
    {
      id: "notif_wh_not_received_ringroad",
      title: "Kendala distribusi — Outlet Ringroad Setia Budi",
      description:
        "Distribusi tambahan di Outlet Ringroad Setia Budi tidak diterima (0/100 unit). Catatan: Gerobak sudah tutup karena hujan deras, barang kembali ke gudang.",
      type: "DISTRIBUTION_ISSUE",
      recipient_role: "warehouse",
      recipient_outlet_id: null,
      recipient_user_id: null,
      target_outlet_id: "outlet_ringroad",
      target_report_id: null,
      target_distribution_id: "dist_7d_ringroad_not_received",
      is_read: true,
      created_at: at(7, 19, 15),
    },

    // ================= STAF OUTLET =================
    {
      id: "notif_outlet_arrived_sudirman",
      title: "Distribusi sudah sampai di outlet",
      description:
        "Distribusi tambahan (430 unit via Gojek) sudah tiba di Outlet Sudirman. Segera cek & konfirmasi penerimaan.",
      type: "DISTRIBUTION_ARRIVED",
      recipient_role: "outlet",
      recipient_outlet_id: "outlet_sudirman",
      recipient_user_id: null,
      target_outlet_id: "outlet_sudirman",
      target_report_id: null,
      target_distribution_id: "dist_extra_sudirman_today",
      is_read: false,
      created_at: at(0, 13, 45),
    },
    {
      id: "notif_outlet_report_rejected_sudirman",
      title: "Laporan harian ditolak Owner",
      description:
        "Laporan kemarin perlu diperbaiki. Alasan: Mohon periksa kembali nota pembelian minyak goreng & plastik, nominal pengeluaran belum sesuai buku kas outlet.",
      type: "REPORT_REJECTED",
      recipient_role: "outlet",
      recipient_outlet_id: "outlet_sudirman",
      recipient_user_id: null,
      target_outlet_id: "outlet_sudirman",
      target_report_id: "report_sudirman_d1",
      target_distribution_id: null,
      is_read: false,
      created_at: at(1, 22, 0),
    },
    {
      id: "notif_outlet_staff_reassigned_sudirman",
      title: "Perubahan penugasan outlet",
      description:
        "Owner memindahkan penugasan outlet Anda: Outlet Dr. Mansyur → Outlet Sudirman.",
      type: "STAFF_OUTLET_CHANGED",
      recipient_role: "outlet",
      recipient_outlet_id: "outlet_sudirman",
      recipient_user_id: "staff",
      target_outlet_id: "outlet_sudirman",
      target_report_id: null,
      target_distribution_id: null,
      is_read: true,
      created_at: at(5, 8, 0),
    },
    {
      id: "notif_outlet_dist_sent_gajah_mada",
      title: "Distribusi rutin dikirim",
      description:
        "Gudang mengirim 3 bahan (720 unit) via Kurir Gudang ke Outlet Gajah Mada.",
      type: "DISTRIBUTION_SENT",
      recipient_role: "outlet",
      recipient_outlet_id: "outlet_gajah_mada",
      recipient_user_id: null,
      target_outlet_id: "outlet_gajah_mada",
      target_report_id: null,
      target_distribution_id: "dist_morning_gajah_mada",
      is_read: false,
      created_at: at(0, 6, 55),
    },
    {
      id: "notif_outlet_report_rejected_mansyur",
      title: "Laporan harian ditolak Owner",
      description:
        "Laporan perlu diperbaiki. Alasan: Pengeluaran ganti terpal Rp215.000 cukup besar, mohon cantumkan rincian harga terpal dan biaya pasang di catatan.",
      type: "REPORT_REJECTED",
      recipient_role: "outlet",
      recipient_outlet_id: "outlet_mansyur",
      recipient_user_id: null,
      target_outlet_id: "outlet_mansyur",
      target_report_id: "report_mansyur_d9",
      target_distribution_id: null,
      is_read: false,
      created_at: at(9, 22, 45),
    },
    {
      id: "notif_outlet_dist_rejected_ringroad",
      title: "Permintaan distribusi ditolak Gudang",
      description:
        "Permintaan stok tambahan (120 unit) ditolak. Alasan: Stok tahu keju di gudang habis, dijadwalkan besok pagi.",
      type: "DISTRIBUTION_REJECTED",
      recipient_role: "outlet",
      recipient_outlet_id: "outlet_ringroad",
      recipient_user_id: null,
      target_outlet_id: "outlet_ringroad",
      target_report_id: null,
      target_distribution_id: "dist_request_ringroad_cancelled",
      is_read: false,
      created_at: at(0, 10, 40),
    },
  ];
}

async function seed(db, admin) {
  const records = buildNotifications(admin);
  const count = await batchUpsert(db, COLLECTION, records);
  console.log(`  [OK] ${COLLECTION}: ${count} dokumen notifikasi lintas role berhasil di-seed.`);
  return count;
}

module.exports = {
  name: "notifications",
  collection: COLLECTION,
  buildNotifications,
  seed,
};
