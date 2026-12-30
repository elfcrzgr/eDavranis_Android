const fs = require("fs");
const path = require("path");
const admin = require("firebase-admin");

const keyPath = path.join(__dirname, "serviceAccountKey.json");
if (!fs.existsSync(keyPath)) {
  console.error("backend/serviceAccountKey.json bulunamadı. e-davranis Firebase servis hesabı anahtarını bu ada koyun.");
  process.exit(1);
}

admin.initializeApp({
  credential: admin.credential.cert(JSON.parse(fs.readFileSync(keyPath, "utf8"))),
});

const db = admin.firestore();
let primed = false;

db.collectionGroup("Behaviors").onSnapshot(async (snapshot) => {
  if (!primed) {
    primed = true;
    console.log("Davranış kayıtları dinleniyor.");
    return;
  }

  for (const change of snapshot.docChanges()) {
    if (change.type !== "added") continue;
    const doc = change.doc;
    const data = doc.data() || {};
    const studentNo = data.studentNo ? String(data.studentNo) : "";
    const schoolId = doc.ref.parent.parent && doc.ref.parent.parent.id;
    if (!studentNo || !schoolId) continue;

    const parentDocs = new Map();
    const lookups = [studentNo];
    if (/^\d+$/.test(studentNo)) lookups.push(Number(studentNo));
    for (const lookup of lookups) {
      const snap = await db.collection("Schools").doc(schoolId)
        .collection("Parents")
        .where("studentNos", "array-contains", lookup)
        .get();
      snap.forEach((parentDoc) => parentDocs.set(parentDoc.id, parentDoc));
    }

    const tokens = [];
    parentDocs.forEach((parentDoc) => {
      const parent = parentDoc.data() || {};
      if (Array.isArray(parent.fcmTokens)) tokens.push(...parent.fcmTokens);
      if (parent.fcmToken) tokens.push(parent.fcmToken);
    });

    const uniqueTokens = [...new Set(tokens.filter(Boolean))];
    if (parentDocs.size === 0) {
      console.log(`Bu öğrenciye bağlı veli kaydı yok: ${schoolId} / ${studentNo}`);
      continue;
    }
    if (uniqueTokens.length === 0) {
      console.log(`Veli bulundu ama telefon bildirim adresi kaydetmemiş: ${schoolId} / ${studentNo}`);
      continue;
    }

    const studentName = data.studentName || "Öğrenciniz";
    const category = data.category || "Davranış";
    const behaviors = Array.isArray(data.behaviors) ? data.behaviors.join(", ") : "";
    const teacherName = data.teacherName || "";
    let body = behaviors ? `${studentName}: ${category} - ${behaviors}` : `${studentName}: ${category}`;
    if (teacherName) body += ` (${teacherName})`;

    const result = await admin.messaging().sendEachForMulticast({
      tokens: uniqueTokens,
      notification: { title: "E-Davranış", body },
      data: { schoolId, studentNo, category: String(category) },
      android: { priority: "high" },
      apns: { payload: { aps: { sound: "default" } } },
    });
    console.log(`Bildirim: ${result.successCount} gitti, ${result.failureCount} başarısız. ${body}`);
  }
}, (error) => {
  console.error("Dinleme hatası:", error.message);
});
