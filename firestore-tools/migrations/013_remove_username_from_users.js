/**
 * Migration: 013_remove_username_from_users.js
 * Menghapus field `username` yang redundan di koleksi `users` karena ID dokumen adalah loginCode/username.
 */

const COLLECTION = "users";

async function up(db, admin) {
  const snapshot = await db.collection(COLLECTION).get();
  if (snapshot.empty) return;

  const docsWithUsername = snapshot.docs.filter((doc) =>
    Object.prototype.hasOwnProperty.call(doc.data(), "username")
  );
  if (docsWithUsername.length === 0) return;

  const CHUNK_SIZE = 450;
  for (let i = 0; i < docsWithUsername.length; i += CHUNK_SIZE) {
    const batch = db.batch();
    docsWithUsername.slice(i, i + CHUNK_SIZE).forEach((doc) => {
      batch.update(doc.ref, {
        username: admin.firestore.FieldValue.delete(),
      });
    });
    await batch.commit();
  }
}

async function down(db) {
  const snapshot = await db.collection(COLLECTION).get();
  if (snapshot.empty) return;

  const CHUNK_SIZE = 450;
  for (let i = 0; i < snapshot.docs.length; i += CHUNK_SIZE) {
    const batch = db.batch();
    snapshot.docs.slice(i, i + CHUNK_SIZE).forEach((doc) => {
      batch.update(doc.ref, { username: doc.id });
    });
    await batch.commit();
  }
}

module.exports = {
  up,
  down,
};
