const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

// Matches the named Firestore database in firebase.json & strings.xml
const DATABASE_ID = "ai-studio-android-bhindla-4000c2a8-104b-4f24-a1b4-8c03d27dfdb6";

async function collectTargetTokenDocs(ringData) {
  const db = getFirestore(DATABASE_ID);
  const senderDeviceId = String(ringData.senderDeviceId || "").trim();
  const targetUserId = String(ringData.targetUserId || "").trim();
  const ownerUid = String(ringData.userId || "").trim();
  const viewers = Array.isArray(ringData.sharedViewerUids) ? ringData.sharedViewerUids : [];

  const targetUids = new Set();
  if (targetUserId) {
    targetUids.add(targetUserId);
  } else {
    if (ownerUid) targetUids.add(ownerUid);
    for (const uid of viewers) {
      if (uid) targetUids.add(String(uid));
    }
  }

  const docs = [];
  for (const uid of targetUids) {
    const snap = await db.collection("fcmTokens").where("userId", "==", uid).get();
    for (const doc of snap.docs) {
      const data = doc.data() || {};
      if (!data.token) continue;
      if (senderDeviceId && data.deviceId === senderDeviceId) continue;
      docs.push({ ref: doc.ref, token: String(data.token) });
    }
  }
  return docs;
}

async function sendHighPriorityDataPush(tokenDocs, dataPayload) {
  if (!tokenDocs.length) return;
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
    const createdAtSec =
      data.createdAt && typeof data.createdAt.seconds === "number"
        ? String(data.createdAt.seconds)
        : String(Math.floor(Date.now() / 1000));

    await sendHighPriorityDataPush(tokenDocs, {
      type: "REMOTE_RING",
      ringId: String(ringId),
      senderDeviceId: String(data.senderDeviceId || ""),
      senderName: String(data.authorName || "Connected Member"),
      targetUserId: String(data.targetUserId || ""),
      message: String(data.message || "Remote Ring from Bhindla"),
      bypassSilent: String(data.bypassSilent !== false),
      createdAtSec,
    });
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
    await sendHighPriorityDataPush(tokenDocs, {
      type: "REMOTE_RING_STOP",
      ringId: String(event.params.ringId),
      senderDeviceId: String(after.senderDeviceId || ""),
      targetUserId: String(after.targetUserId || ""),
    });
  }
);
