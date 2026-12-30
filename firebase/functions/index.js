const {onDocumentCreated} = require("firebase-functions/v2/firestore");
const {initializeApp} = require("firebase-admin/app");
const {getFirestore} = require("firebase-admin/firestore");
const {getMessaging} = require("firebase-admin/messaging");

initializeApp();

exports.notifyParentsOnBehavior = onDocumentCreated(
    "Schools/{schoolId}/Behaviors/{behaviorId}",
    async (event) => {
      const data = event.data && event.data.data();
      if (!data || !data.studentNo) return;

      const schoolId = event.params.schoolId;
      const studentNo = String(data.studentNo);
      const studentName = data.studentName || "Öğrenciniz";
      const category = data.category || "Davranış";
      const behaviors = Array.isArray(data.behaviors) ? data.behaviors.join(", ") : "";
      const teacherName = data.teacherName || "";

      const parents = await getFirestore()
          .collection("Schools").doc(schoolId)
          .collection("Parents")
          .where("studentNos", "array-contains", studentNo)
          .get();

      const tokens = [];
      parents.forEach((doc) => {
        const parent = doc.data() || {};
        if (Array.isArray(parent.fcmTokens)) tokens.push(...parent.fcmTokens);
        if (parent.fcmToken) tokens.push(parent.fcmToken);
      });

      const uniqueTokens = [...new Set(tokens.filter(Boolean))];
      if (uniqueTokens.length === 0) return;

      const body = behaviors
          ? `${studentName}: ${category} - ${behaviors}`
          : `${studentName}: ${category}`;

      await getMessaging().sendEachForMulticast({
        tokens: uniqueTokens,
        notification: {
          title: "E-Davranış",
          body: teacherName ? `${body} (${teacherName})` : body,
        },
        data: {
          schoolId,
          studentNo,
          category: String(category),
        },
        android: {priority: "high"},
        apns: {payload: {aps: {sound: "default"}}},
      });
    },
);
