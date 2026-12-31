"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const {
  resolveTargetUids,
  filterAndDedupeTokenDocs,
  buildRemoteRingPayload,
  buildRemoteRingStopPayload,
} = require("./ringHelpers");

test("shared space ring A -> B targets both UIDs and skips sender device", () => {
  const ringData = {
    userId: "uid_a",
    sharedViewerUids: ["uid_b"],
    targetUserId: "",
    senderDeviceId: "dev_a",
  };
  assert.deepEqual(resolveTargetUids(ringData), ["uid_a", "uid_b"]);

  const docs = [
    { ref: "ref_a", token: "tok_phone_a", deviceId: "dev_a" },
    { ref: "ref_b", token: "tok_phone_b", deviceId: "dev_b" },
  ];
  const filtered = filterAndDedupeTokenDocs(docs, ringData.senderDeviceId);
  assert.deepEqual(
    filtered.map((d) => d.token),
    ["tok_phone_b"]
  );
});

test("shared space ring B -> A targets A symmetrically", () => {
  const ringData = {
    userId: "uid_b",
    sharedViewerUids: ["uid_a"],
    targetUserId: "",
    senderDeviceId: "dev_b",
  };
  const docs = [
    { ref: "ref_a", token: "tok_phone_a", deviceId: "dev_a" },
    { ref: "ref_b", token: "tok_phone_b", deviceId: "dev_b" },
  ];
  const filtered = filterAndDedupeTokenDocs(docs, ringData.senderDeviceId);
  assert.deepEqual(
    filtered.map((d) => d.token),
    ["tok_phone_a"]
  );
});

test("same-account two phones rings only the other phone", () => {
  const ringData = {
    userId: "uid_same",
    sharedViewerUids: [],
    targetUserId: "",
    senderDeviceId: "dev_phone_1",
  };
  assert.deepEqual(resolveTargetUids(ringData), ["uid_same"]);
  const docs = [
    { ref: "r1", token: "tok_1", deviceId: "dev_phone_1" },
    { ref: "r2", token: "tok_2", deviceId: "dev_phone_2" },
  ];
  assert.deepEqual(
    filterAndDedupeTokenDocs(docs, ringData.senderDeviceId).map((d) => d.deviceId),
    ["dev_phone_2"]
  );
});

test("deduplicates identical physical tokens across records", () => {
  const docs = [
    { ref: "r1", token: "tok_same", deviceId: "dev_b" },
    { ref: "r2", token: "tok_same", deviceId: "dev_b_old" },
    { ref: "r3", token: "tok_sender", deviceId: "dev_a" },
    { ref: "r4", token: "", deviceId: "dev_empty" },
  ];
  const filtered = filterAndDedupeTokenDocs(docs, "dev_a");
  assert.equal(filtered.length, 1);
  assert.equal(filtered[0].token, "tok_same");
});

test("explicit targetUserId restricts push target", () => {
  const uids = resolveTargetUids({
    userId: "uid_a",
    sharedViewerUids: ["uid_b", "uid_c"],
    targetUserId: "uid_b",
  });
  assert.deepEqual(uids, ["uid_b"]);
});

test("payload builders emit string-only FCM data maps", () => {
  const start = buildRemoteRingPayload(
    "ring_123",
    {
      authorName: "Vinod",
      senderDeviceId: "dev_a",
      targetUserId: "uid_b",
      message: "Phone uthao!",
      bypassSilent: true,
      createdAt: { seconds: 1700000100 },
    },
    1700000105
  );
  assert.equal(start.type, "REMOTE_RING");
  assert.equal(start.ringId, "ring_123");
  assert.equal(start.bypassSilent, "true");
  assert.equal(start.createdAtSec, "1700000100");
  Object.values(start).forEach((v) => assert.equal(typeof v, "string"));

  const stop = buildRemoteRingStopPayload("ring_123", {
    senderDeviceId: "dev_a",
    targetUserId: "uid_b",
  });
  assert.equal(stop.type, "REMOTE_RING_STOP");
  assert.equal(stop.ringId, "ring_123");
});
