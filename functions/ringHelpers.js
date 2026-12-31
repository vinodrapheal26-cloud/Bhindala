"use strict";

function resolveTargetUids(ringData) {
  const targetUserId = String(ringData.targetUserId || "").trim();
  const ownerUid = String(ringData.userId || "").trim();
  const viewers = Array.isArray(ringData.sharedViewerUids)
    ? ringData.sharedViewerUids
    : [];

  const targetUids = new Set();
  if (targetUserId) {
    targetUids.add(targetUserId);
  } else {
    if (ownerUid) targetUids.add(ownerUid);
    for (const uid of viewers) {
      const clean = String(uid || "").trim();
      if (clean) targetUids.add(clean);
    }
  }
  return Array.from(targetUids);
}

function filterAndDedupeTokenDocs(tokenDocs, senderDeviceId) {
  const cleanSender = String(senderDeviceId || "").trim();
  const seenTokens = new Set();
  const result = [];
  for (const item of tokenDocs) {
    const token = String(item.token || "").trim();
    const deviceId = String(item.deviceId || "").trim();
    if (!token) continue;
    if (cleanSender && deviceId === cleanSender) continue;
    if (seenTokens.has(token)) continue;
    seenTokens.add(token);
    result.push({ ref: item.ref, token, deviceId });
  }
  return result;
}

function buildRemoteRingPayload(ringId, data, nowSec) {
  const createdAtSec =
    data.createdAt && typeof data.createdAt.seconds === "number"
      ? String(data.createdAt.seconds)
      : String(Math.floor(nowSec));

  return {
    type: "REMOTE_RING",
    ringId: String(ringId),
    senderDeviceId: String(data.senderDeviceId || ""),
    senderName: String(data.authorName || "Connected Member"),
    targetUserId: String(data.targetUserId || ""),
    message: String(data.message || "Remote Ring from Bhindla"),
    bypassSilent: String(data.bypassSilent !== false),
    createdAtSec,
  };
}

function buildRemoteRingStopPayload(ringId, data) {
  return {
    type: "REMOTE_RING_STOP",
    ringId: String(ringId),
    senderDeviceId: String(data.senderDeviceId || ""),
    targetUserId: String(data.targetUserId || ""),
  };
}

module.exports = {
  resolveTargetUids,
  filterAndDedupeTokenDocs,
  buildRemoteRingPayload,
  buildRemoteRingStopPayload,
};
