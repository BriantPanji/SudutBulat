const { COLLECTIONS } = require("../scripts/helpers");

/**
 * Migration 015: Menambahkan field opsional `photo_url: null` pada seluruh dokumen
 * di collection `outlets` yang belum memilikinya (Cloudinary folder `outlet`).
 */
async function up(db) {
  const snapshot = await db.collection(COLLECTIONS.OUTLETS).get();
  if (snapshot.empty) return;

  const batch = db.batch();
  let updated = 0;

  snapshot.docs.forEach((doc) => {
    const data = doc.data();
    if (!Object.prototype.hasOwnProperty.call(data, "photo_url")) {
      batch.update(doc.ref, { photo_url: null });
      updated++;
    }
  });

  if (updated > 0) {
    await batch.commit();
  }
}

async function down(db, admin) {
  const snapshot = await db.collection(COLLECTIONS.OUTLETS).get();
  if (snapshot.empty) return;

  const batch = db.batch();
  let updated = 0;

  snapshot.docs.forEach((doc) => {
    const data = doc.data();
    if (Object.prototype.hasOwnProperty.call(data, "photo_url")) {
      batch.update(doc.ref, {
        photo_url: admin.firestore.FieldValue.delete(),
      });
      updated++;
    }
  });

  if (updated > 0) {
    await batch.commit();
  }
}

module.exports = {
  up,
  down,
};
