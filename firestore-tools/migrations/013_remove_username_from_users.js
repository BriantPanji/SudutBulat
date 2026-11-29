/**
 * Migration: 013_remove_username_from_users.js
 * 1. Menghapus field `username` yang redundan di koleksi `users`.
 * 2. Memisahkan mapping minimal `login_codes/{loginCode} -> { email }` dan `user_roles/{uid}` untuk RBAC.
 */

const { COLLECTIONS } = require("../scripts/helpers");

async function up(db, admin) {
  const snapshot = await db.collection(COLLECTIONS.USERS).get();
  if (snapshot.empty) return;

  const CHUNK_SIZE = 150; // max 3 writes per user => <= 450 ops per batch
  for (let i = 0; i < snapshot.docs.length; i += CHUNK_SIZE) {
    const batch = db.batch();
    snapshot.docs.slice(i, i + CHUNK_SIZE).forEach((doc) => {
      const data = doc.data() || {};
      if (Object.prototype.hasOwnProperty.call(data, "username")) {
        batch.update(doc.ref, {
          username: admin.firestore.FieldValue.delete(),
        });
      }

      const email = typeof data.email === "string" ? data.email.trim().toLowerCase() : "";
      if (email) {
        batch.set(db.collection(COLLECTIONS.LOGIN_CODES).doc(doc.id.toLowerCase()), {
          email,
        });
      }

      const authUid = typeof data.uid === "string" && data.uid.trim() ? data.uid.trim() : doc.id;
      batch.set(db.collection(COLLECTIONS.USER_ROLES).doc(authUid), {
        role: data.role || "outlet",
        is_active: data.is_active !== false,
        outlet_id: data.outlet_id ?? null,
        user_id: doc.id,
      });
    });
    await batch.commit();
  }
}

async function down(db) {
  const snapshot = await db.collection(COLLECTIONS.USERS).get();
  if (snapshot.empty) return;

  const CHUNK_SIZE = 150;
  for (let i = 0; i < snapshot.docs.length; i += CHUNK_SIZE) {
    const batch = db.batch();
    snapshot.docs.slice(i, i + CHUNK_SIZE).forEach((doc) => {
      const data = doc.data() || {};
      const authUid = typeof data.uid === "string" && data.uid.trim() ? data.uid.trim() : doc.id;
      batch.update(doc.ref, { username: doc.id });
      batch.delete(db.collection(COLLECTIONS.LOGIN_CODES).doc(doc.id.toLowerCase()));
      batch.delete(db.collection(COLLECTIONS.USER_ROLES).doc(authUid));
    });
    await batch.commit();
  }
}

module.exports = {
  up,
  down,
};
