const { COLLECTIONS, batchUpsert } = require("../scripts/helpers");

const COLLECTION = COLLECTIONS.USERS;

/**
 * Sesuai PRD.md & AuthRepository.kt:
 * - ID dokumen adalah loginCode (owner, gudang, gudang2, staff, staff2, dst.)
 * - Role disimpan lowercase ("owner", "warehouse", "outlet") sesuai @PropertyName di Role.kt
 * - Gudang hanya ada 1 secara fisik, tetapi memiliki >= 2 pegawai (gudang & gudang2)
 * - Setiap staf outlet hanya bertugas di 1 outlet_id, namun 1 outlet bisa memiliki beberapa staf (staff & staff2 di outlet_sudirman)
 */
const data = [
  {
    id: "owner",
    name: "Hendra Wijaya (Owner)",
    email: "sudutlain.dev@gmail.com",
    phone: "081260001001",
    role: "owner",
    outlet_id: null,
    is_active: true,
  },
  {
    id: "gudang",
    name: "Budi Santoso (Admin Gudang 1)",
    email: "sdb.gudang@gmail.com",
    phone: "081260001002",
    role: "warehouse",
    outlet_id: null,
    is_active: true,
  },
  {
    id: "gudang2",
    name: "Riko Pratama (Admin Gudang 2)",
    email: "sdb.gudang2@gmail.com",
    phone: "081260001003",
    role: "warehouse",
    outlet_id: null,
    is_active: true,
  },
  {
    id: "staff",
    name: "Dimas Prasetyo",
    email: "sdb.staff@gmail.com",
    phone: "081260001004",
    role: "outlet",
    outlet_id: "outlet_sudirman",
    is_active: true,
  },
  {
    id: "staff2",
    name: "Andi Saputra",
    email: "sdb.staff2@gmail.com",
    phone: "081260001005",
    role: "outlet",
    outlet_id: "outlet_sudirman",
    is_active: true,
  },
  {
    id: "staff_gajah_mada",
    name: "Siti Rahma",
    email: "sdb.staff.gajahmada@gmail.com",
    phone: "081260001006",
    role: "outlet",
    outlet_id: "outlet_gajah_mada",
    is_active: true,
  },
  {
    id: "staff_mansyur",
    name: "Fajar Nugroho",
    email: "sdb.staff.mansyur@gmail.com",
    phone: "081260001007",
    role: "outlet",
    outlet_id: "outlet_mansyur",
    is_active: true,
  },
  {
    id: "staff_ringroad",
    name: "Reza Mahendra",
    email: "sdb.staff.ringroad@gmail.com",
    phone: "081260001008",
    role: "outlet",
    outlet_id: "outlet_ringroad",
    is_active: true,
  },
];

async function syncFirebaseAuthUsers(auth) {
  const shouldSync = String(process.env.SYNC_FIREBASE_AUTH || "true").toLowerCase() === "true";
  const uidMap = new Map();
  if (!shouldSync || !auth) {
    data.forEach((u) => uidMap.set(u.id, u.id));
    return uidMap;
  }

  const defaultPassword = process.env.DEFAULT_USER_PASSWORD || "password";
  let synced = 0;

  for (const user of data) {
    try {
      const existing = await auth.getUserByEmail(user.email);
      uidMap.set(user.id, existing.uid);
      synced++;
    } catch (err) {
      if (err && err.code === "auth/user-not-found") {
        try {
          // Jika uid sudah ada (misal email akun diubah di seeder), perbarui email & profilnya.
          const existingByUid = await auth.getUser(user.id);
          await auth.updateUser(existingByUid.uid, {
            email: user.email,
            displayName: user.name,
            disabled: !user.is_active,
          });
          uidMap.set(user.id, existingByUid.uid);
          synced++;
        } catch (uidErr) {
          if (uidErr && uidErr.code === "auth/user-not-found") {
            try {
              const created = await auth.createUser({
                uid: user.id,
                email: user.email,
                password: defaultPassword,
                displayName: user.name,
                disabled: !user.is_active,
              });
              uidMap.set(user.id, created.uid);
              synced++;
            } catch (createErr) {
              uidMap.set(user.id, user.id);
              console.warn(`  [WARN] Gagal membuat user Firebase Auth (${user.email}): ${createErr.message}`);
            }
          } else {
            uidMap.set(user.id, user.id);
            console.warn(`  [WARN] Gagal memperbarui user Firebase Auth (${user.id} -> ${user.email}): ${uidErr.message}`);
          }
        }
      } else {
        uidMap.set(user.id, user.id);
      }
    }
  }

  console.log(`  [OK] Firebase Auth: ${synced}/${data.length} akun login disinkronkan (default password: "${defaultPassword}").`);
  return uidMap;
}

async function seed(db, admin, auth) {
  const uidMap = await syncFirebaseAuthUsers(auth);

  const usersWithUid = data.map((user) => ({
    ...user,
    uid: uidMap.get(user.id) || user.id,
  }));
  const loginCodes = data.map((user) => ({
    id: user.id.toLowerCase(),
    email: user.email.trim().toLowerCase(),
  }));
  const userRoles = usersWithUid.map((user) => ({
    id: user.uid,
    role: user.role,
    is_active: user.is_active,
    outlet_id: user.outlet_id ?? null,
    user_id: user.id,
  }));

  const count = await batchUpsert(db, COLLECTION, usersWithUid);
  const codeCount = await batchUpsert(db, COLLECTIONS.LOGIN_CODES, loginCodes, { merge: false });
  const roleCount = await batchUpsert(db, COLLECTIONS.USER_ROLES, userRoles, { merge: false });
  console.log(`  [OK] ${COLLECTION}: ${count} akun user berhasil di-seed.`);
  console.log(`  [OK] ${COLLECTIONS.LOGIN_CODES}: ${codeCount} mapping login_code -> email berhasil di-seed.`);
  console.log(`  [OK] ${COLLECTIONS.USER_ROLES}: ${roleCount} role RBAC berhasil di-seed.`);
  return count;
}

module.exports = {
  name: "users",
  collection: COLLECTION,
  data,
  seed,
};
