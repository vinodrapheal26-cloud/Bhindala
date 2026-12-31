const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const {
  resolveTargetUids,
  filterAndDedupeTokenDocs,
  buildRemoteRingPayload,
  buildRemoteRingStopPayload,
} = require("./ringHelpers");

initializeApp();

// Matches the named Firestore database in firebase.json & strings.xml
const DATABASE_ID = "ai-studio-android-bhindla-4000c2a8-104b-4f24-a1b4-8c03d27dfdb6";

async function collectTargetTokenDocs(ringData) {
  const db = getFirestore(DATABASE_ID);
  const targetUids = resolveTargetUids(ringData);
  const rawDocs = [];

  for (const uid of targetUids) {
    const snap = await db.collection("fcmTokens").where("userId", "==", uid).get();
    for (const doc of snap.docs) {
      const data = doc.data() || {};
      rawDocs.push({
        ref: doc.ref,
        token: data.token,
        deviceId: data.deviceId,
      });
    }
  }
  return filterAndDedupeTokenDocs(rawDocs, ringData.senderDeviceId);
}

async function sendHighPriorityDataPush(tokenDocs, dataPayload) {
  if (!tokenDocs.length) {
    console.log("No target FCM tokens found for", dataPayload.type, dataPayload.ringId);
    return { sent: 0, failed: 0, cleanedUp: 0 };
  }
  const messaging = getMessaging();
  const tokens = tokenDocs.map((d) => d.token);

  const response = await messaging.sendEachForMulticast({
    tokens,
    data: dataPayload,
    android: {
      priority: "high",
      ttl: 60 * 1000,
    },
  });

  // Clean up expired/uninstalled tokens automatically
  const cleanupPromises = [];
  response.responses.forEach((res, idx) => {
    if (!res.success && res.error) {
      const code = res.error.code || "";
      if (
        code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token"
      ) {
        cleanupPromises.push(tokenDocs[idx].ref.delete().catch(() => {}));
      }
    }
  });
  await Promise.all(cleanupPromises);
  const stats = {
    sent: response.successCount,
    failed: response.failureCount,
    cleanedUp: cleanupPromises.length,
  };
  console.log("FCM push result:", dataPayload.type, dataPayload.ringId, stats);
  return stats;
}

exports.onRemoteRingCreated = onDocumentCreated(
  {
    database: DATABASE_ID,
    document: "remoteRings/{ringId}",
    region: "asia-south1",
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const data = snap.data() || {};
    if (data.status !== "RINGING") return;

    const ringId = event.params.ringId;
    const tokenDocs = await collectTargetTokenDocs(data);
    const payload = buildRemoteRingPayload(ringId, data, Date.now() / 1000);
    await sendHighPriorityDataPush(tokenDocs, payload);
  }
);

exports.onRemoteRingUpdated = onDocumentUpdated(
  {
    database: DATABASE_ID,
    document: "remoteRings/{ringId}",
    region: "asia-south1",
  },
  async (event) => {
    const before = event.data?.before?.data() || {};
    const after = event.data?.after?.data() || {};
    if (before.status === after.status) return;
    if (after.status !== "STOPPED" && after.status !== "DISMISSED") return;

    const tokenDocs = await collectTargetTokenDocs(after);
    const payload = buildRemoteRingStopPayload(event.params.ringId, after);
    await sendHighPriorityDataPush(tokenDocs, payload);
  }
);
