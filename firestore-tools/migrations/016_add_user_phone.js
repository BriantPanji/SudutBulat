const { COLLECTIONS } = require("../scripts/helpers");

/**
 * Migration 016: Menambahkan field opsional `phone: null` pada seluruh dokumen
 * di collection `users` yang belum memilikinya (untuk fitur Edit Profil).
 */
async function up(db) {
  const snapshot = await db.collection(COLLECTIONS.USERS).get();
  if (snapshot.empty) return;

  const batch = db.batch();
  let updated = 0;

  snapshot.docs.forEach((doc) => {
    const data = doc.data();
    if (!Object.prototype.hasOwnProperty.call(data, "phone")) {
      batch.update(doc.ref, { phone: null });
      updated++;
    }
  });

  if (updated > 0) {
    await batch.commit();
  }
}

async function down(db, admin) {
  const snapshot = await db.collection(COLLECTIONS.USERS).get();
  if (snapshot.empty) return;

  const batch = db.batch();
  let updated = 0;

  snapshot.docs.forEach((doc) => {
    const data = doc.data();
    if (Object.prototype.hasOwnProperty.call(data, "phone")) {
      batch.update(doc.ref, {
        phone: admin.firestore.FieldValue.delete(),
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
