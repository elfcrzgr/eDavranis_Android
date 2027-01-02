const {onDocumentCreated, onDocumentUpdated} = require("firebase-functions/v2/firestore");
const {initializeApp} = require("firebase-admin/app");
const {getFirestore, FieldValue} = require("firebase-admin/firestore");
const {getMessaging} = require("firebase-admin/messaging");
const logger = require("firebase-functions/logger");

initializeApp();

const INVALID_TOKEN_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
  "registration-token-not-registered",
  "invalid-registration-token",
]);

function parentTokens(parent) {
  const tokens = [];
  if (Array.isArray(parent.fcmTokens)) tokens.push(...parent.fcmTokens);
  if (parent.fcmToken) tokens.push(parent.fcmToken);
  return tokens.filter(Boolean);
}

exports.notifyParentsOnBehavior = onDocumentCreated(
    "Schools/{schoolId}/Behaviors/{behaviorId}",
    async (event) => {
      const data = event.data && event.data.data();
      const studentNo = data && data.studentNo ? String(data.studentNo) : "";
      const schoolId = event.params.schoolId;
      if (!studentNo || !schoolId) return;

      const db = getFirestore();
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

      if (parentDocs.size === 0) {
        logger.info(`Bu öğrenciye bağlı veli kaydı yok: ${schoolId} / ${studentNo}`);
        return;
      }

      const tokenOwners = new Map();
      parentDocs.forEach((parentDoc) => {
        for (const token of parentTokens(parentDoc.data() || {})) {
          if (!tokenOwners.has(token)) tokenOwners.set(token, []);
          tokenOwners.get(token).push(parentDoc);
        }
      });

      const uniqueTokens = [...tokenOwners.keys()];
      if (uniqueTokens.length === 0) {
        logger.info(`Veli bulundu ama telefon bildirim adresi kaydetmemiş: ${schoolId} / ${studentNo}`);
        return;
      }

      const studentName = data.studentName || "Öğrenciniz";
      const category = data.category || "Davranış";
      const behaviors = Array.isArray(data.behaviors) ? data.behaviors.join(", ") : "";
      const teacherName = data.teacherName || "";
      let body = behaviors ? `${studentName}: ${category} - ${behaviors}` : `${studentName}: ${category}`;
      if (teacherName) body += ` (${teacherName})`;

      const result = await getMessaging().sendEachForMulticast({
        tokens: uniqueTokens,
        notification: {title: "E-Davranış", body},
        data: {schoolId, studentNo, category: String(category)},
        android: {priority: "high"},
        apns: {payload: {aps: {sound: "default"}}},
      });
      logger.info(`Bildirim: ${result.successCount} gitti, ${result.failureCount} başarısız. ${body}`);

      const cleanups = [];
      result.responses.forEach((response, index) => {
        if (response.success) return;
        const code = response.error && response.error.code;
        const token = uniqueTokens[index];
        if (!INVALID_TOKEN_CODES.has(code)) {
          logger.warn(`Bildirim gönderilemedi: ${code || "unknown"}`);
          return;
        }

        const owners = tokenOwners.get(token) || [];
        owners.forEach((parentDoc) => {
          const parent = parentDoc.data() || {};
          const update = {fcmTokens: FieldValue.arrayRemove(token)};
          if (parent.fcmToken === token) update.fcmToken = FieldValue.delete();
          cleanups.push(parentDoc.ref.update(update));
        });
      });

      if (cleanups.length > 0) {
        await Promise.all(cleanups);
        logger.info(`Geçersiz bildirim adresi silindi: ${cleanups.length}`);
      }
    },
);

async function parentsForStudent(db, schoolId, studentNo) {
  const parentDocs = new Map();
  const lookups = [String(studentNo)];
  if (/^\d+$/.test(String(studentNo))) lookups.push(Number(studentNo));
  for (const lookup of lookups) {
    const snap = await db.collection("Schools").doc(schoolId)
        .collection("Parents")
        .where("studentNos", "array-contains", lookup)
        .get();
    snap.forEach((parentDoc) => parentDocs.set(parentDoc.id, parentDoc));
  }
  return parentDocs;
}

async function sendToParents(parentDocs, body, data) {
  const tokenOwners = new Map();
  parentDocs.forEach((parentDoc) => {
    for (const token of parentTokens(parentDoc.data() || {})) {
      if (!tokenOwners.has(token)) tokenOwners.set(token, []);
      tokenOwners.get(token).push(parentDoc);
    }
  });
  const uniqueTokens = [...tokenOwners.keys()];
  if (uniqueTokens.length === 0) {
    logger.info(`Bildirim adresi yok: ${body}`);
    return;
  }
  const result = await getMessaging().sendEachForMulticast({
    tokens: uniqueTokens,
    notification: {title: "E-Davranış", body},
    data,
    android: {priority: "high"},
    apns: {payload: {aps: {sound: "default"}}},
  });
  logger.info(`Bildirim: ${result.successCount} gitti, ${result.failureCount} başarısız. ${body}`);

  const cleanups = [];
  result.responses.forEach((response, index) => {
    if (response.success) return;
    const code = response.error && response.error.code;
    const token = uniqueTokens[index];
    if (!INVALID_TOKEN_CODES.has(code)) return;
    (tokenOwners.get(token) || []).forEach((parentDoc) => {
      const parent = parentDoc.data() || {};
      const update = {fcmTokens: FieldValue.arrayRemove(token)};
      if (parent.fcmToken === token) update.fcmToken = FieldValue.delete();
      cleanups.push(parentDoc.ref.update(update));
    });
  });
  if (cleanups.length > 0) await Promise.all(cleanups);
}

exports.notifyOnParentRequestApproved = onDocumentUpdated(
    "Schools/{schoolId}/ParentRequests/{requestId}",
    async (event) => {
      const before = event.data && event.data.before && event.data.before.data();
      const after = event.data && event.data.after && event.data.after.data();
      if (!before || !after) return;
      if (before.status !== "pending" || after.status !== "approved") return;

      const schoolId = event.params.schoolId;
      const parentUid = after.parentUid ? String(after.parentUid) : "";
      const studentNo = after.studentNo ? String(after.studentNo).trim() : "";
      if (!schoolId || !parentUid || !studentNo) return;

      const db = getFirestore();
      const approvedParent = await db.collection("Schools").doc(schoolId)
          .collection("Parents").doc(parentUid).get();
      if (approvedParent.exists) {
        const approvedDocs = new Map();
        approvedDocs.set(approvedParent.id, approvedParent);
        await sendToParents(
            approvedDocs,
            "Veli başvurunuz onaylandı. Uygulamayı açarak öğrencinizin davranış kayıtlarını görebilirsiniz.",
            {schoolId, studentNo, type: "parent_request_approved"},
        );
      } else {
        logger.info(`Onaylanan veli belgesi yok: ${schoolId} / ${parentUid}`);
      }

      const linked = await parentsForStudent(db, schoolId, studentNo);
      linked.delete(parentUid);
      if (linked.size === 0) return;
      await sendToParents(
          linked,
          `Güvenlik bildirimi: ${studentNo} numaralı öğrencinize yeni bir veli hesabı bağlandı. Bilginiz dışındaysa okul yönetimiyle iletişime geçin.`,
          {schoolId, studentNo, type: "parent_link_security"},
      );
    },
);
