const { COLLECTIONS } = require("../scripts/helpers");

/**
 * Migration 014: Menambahkan field opsional `photo_url: null` pada seluruh dokumen
 * di collection `materials` dan `products` yang belum memilikinya (Cloudinary folder `catalog`).
 */
async function backfillCollection(db, collectionName) {
  const snapshot = await db.collection(collectionName).get();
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

async function removeFromCollection(db, admin, collectionName) {
  const snapshot = await db.collection(collectionName).get();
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

async function up(db) {
  await backfillCollection(db, COLLECTIONS.MATERIALS);
  await backfillCollection(db, COLLECTIONS.PRODUCTS);
}

async function down(db, admin) {
  await removeFromCollection(db, admin, COLLECTIONS.MATERIALS);
  await removeFromCollection(db, admin, COLLECTIONS.PRODUCTS);
}

module.exports = {
  up,
  down,
};
