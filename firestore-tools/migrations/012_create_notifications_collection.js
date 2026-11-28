const { COLLECTIONS, batchUpsert, clearCollection } = require("../scripts/helpers");

/**
 * Migration 012: Inisialisasi koleksi `notifications` dengan atribut `is_read` (boolean).
 * - Memastikan dokumen notifikasi eksisting (jika ada) memiliki field `is_read: false` jika belum terset.
 * - Melakukan backfill notifikasi aktif dari data Firestore eksisting:
 *   1. Laporan harian `REJECTED` -> notifikasi untuk Staf Outlet terkait.
 *   2. Distribusi `ADDITIONAL` + `DRAFT` -> notifikasi permintaan stok untuk Admin Gudang.
 *   3. Distribusi `ARRIVED` -> notifikasi pengiriman sudah tiba untuk Staf Outlet terkait.
 *   4. Distribusi `PARTIALLY_RECEIVED` / `NOT_RECEIVED` -> notifikasi kendala untuk Admin Gudang.
 */
async function up(db, admin) {
  const Timestamp = admin.firestore.Timestamp;
  const chunkSize = 450;

  // 1. Pastikan dokumen notifications yang sudah ada memiliki field is_read boolean
  const existingSnap = await db.collection(COLLECTIONS.NOTIFICATIONS).get();
  if (!existingSnap.empty) {
    const docs = existingSnap.docs;
    for (let i = 0; i < docs.length; i += chunkSize) {
      const chunk = docs.slice(i, i + chunkSize);
      const batch = db.batch();
      let updated = 0;
      chunk.forEach((doc) => {
        const data = doc.data();
        if (typeof data.is_read !== "boolean") {
          batch.update(doc.ref, { is_read: false });
          updated++;
        }
      });
      if (updated > 0) await batch.commit();
    }
  }

  // 2. Backfill notifikasi deterministik dari data operasional eksisting
  const [outletsSnap, reportsSnap, distsSnap] = await Promise.all([
    db.collection(COLLECTIONS.OUTLETS).get(),
    db.collection(COLLECTIONS.DAILY_REPORTS).get(),
    db.collection(COLLECTIONS.MATERIAL_DISTRIBUTIONS).get(),
  ]);

  const outletNameById = new Map();
  outletsSnap.docs.forEach((doc) => {
    const raw = String(doc.data().name || doc.id).trim();
    const display = /^outlet\b/i.test(raw) ? raw : `Outlet ${raw}`;
    outletNameById.set(doc.id, display);
  });

  const existingIds = new Set(existingSnap.docs.map((d) => d.id));
  const backfill = [];

  reportsSnap.docs.forEach((doc) => {
    const rep = doc.data();
    if (String(rep.review_status || "").toUpperCase() === "REJECTED") {
      const notifId = `mig_notif_report_rejected_${doc.id}`;
      if (!existingIds.has(notifId)) {
        const reason = rep.review_note || "Perlu diperbaiki oleh staf outlet.";
        backfill.push({
          id: notifId,
          title: "Laporan harian ditolak Owner",
          description: `Laporan perlu diperbaiki. Alasan: ${reason}`,
          type: "REPORT_REJECTED",
          recipient_role: "outlet",
          recipient_outlet_id: rep.outlet_id || null,
          recipient_user_id: null,
          target_outlet_id: rep.outlet_id || null,
          target_report_id: doc.id,
          target_distribution_id: null,
          is_read: false,
          created_at: rep.reviewed_at || rep.date || Timestamp.now(),
        });
      }
    }
  });

  distsSnap.docs.forEach((doc) => {
    const dist = doc.data();
    const status = String(dist.status || "").toUpperCase();
    const type = String(dist.type || "").toUpperCase();
    const outletId = dist.outlet_id || null;
    const outletName = outletNameById.get(outletId) || outletId || "Outlet";
    const items = Array.isArray(dist.items) ? dist.items : [];
    const totalUnit = items.reduce((acc, it) => acc + (Number(it.quantity_sent) || 0), 0);

    if (type === "ADDITIONAL" && status === "DRAFT") {
      const notifId = `mig_notif_wh_req_${doc.id}`;
      if (!existingIds.has(notifId)) {
        backfill.push({
          id: notifId,
          title: `Permintaan distribusi tambahan — ${outletName}`,
          description: `${outletName} meminta tambahan ${items.length} bahan (${totalUnit} unit).`,
          type: "DISTRIBUTION_REQUESTED",
          recipient_role: "warehouse",
          recipient_outlet_id: null,
          recipient_user_id: null,
          target_outlet_id: outletId,
          target_report_id: null,
          target_distribution_id: doc.id,
          is_read: false,
          created_at: dist.created_at || Timestamp.now(),
        });
      }
    } else if (status === "ARRIVED") {
      const notifId = `mig_notif_outlet_arrived_${doc.id}`;
      if (!existingIds.has(notifId)) {
        backfill.push({
          id: notifId,
          title: "Distribusi sudah sampai di outlet",
          description: `Distribusi (${totalUnit} unit) sudah tiba di ${outletName}. Segera cek & konfirmasi penerimaan.`,
          type: "DISTRIBUTION_ARRIVED",
          recipient_role: "outlet",
          recipient_outlet_id: outletId,
          recipient_user_id: null,
          target_outlet_id: outletId,
          target_report_id: null,
          target_distribution_id: doc.id,
          is_read: false,
          created_at: dist.arrived_at || dist.created_at || Timestamp.now(),
        });
      }
    } else if (status === "PARTIALLY_RECEIVED" || status === "NOT_RECEIVED") {
      const label = status === "NOT_RECEIVED" ? "tidak diterima" : "diterima sebagian";
      const desc = `Distribusi di ${outletName} ${label}. ${dist.confirmation_note || ""}`.trim();
      const notifId = `mig_notif_wh_issue_${doc.id}`;
      if (!existingIds.has(notifId)) {
        backfill.push({
          id: notifId,
          title: `Kendala distribusi — ${outletName}`,
          description: desc,
          type: "DISTRIBUTION_ISSUE",
          recipient_role: "warehouse",
          recipient_outlet_id: null,
          recipient_user_id: null,
          target_outlet_id: outletId,
          target_report_id: null,
          target_distribution_id: doc.id,
          is_read: false,
          created_at: dist.confirmed_at || dist.created_at || Timestamp.now(),
        });
      }
    }
  });

  if (backfill.length > 0) {
    await batchUpsert(db, COLLECTIONS.NOTIFICATIONS, backfill);
  }
}

async function down(db) {
  await clearCollection(db, COLLECTIONS.NOTIFICATIONS);
}

module.exports = {
  up,
  down,
};
