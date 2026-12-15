const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const MALLORY_UID = "mallory_uid_999";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function makeUserProfile(uid, overrides = {}) {
  const now = pastDate();
  return {
    userId: uid,
    displayName: "Ananya Sharma",
    email: "ananya@example.com",
    age: 26,
    language: "en",
    themeMode: "system",
    waterTargetMl: 2500,
    proteinTargetG: 65,
    connectionMode: "separate",
    activeSpaceId: "",
    currentEmotion: "RELAXED",
    shareSchedule: true,
    shareTasks: true,
    shareFood: true,
    shareMilk: true,
    shareProtein: true,
    shareWater: true,
    shareSleep: true,
    shareEmotion: true,
    sharePeriod: false,
    notifySchedule: true,
    notifyTasks: true,
    notifyFood: true,
    notifyWater: true,
    notifyMilk: true,
    notifySleep: true,
    notifyAlarms: true,
    notifyPeriod: true,
    notifySharedUpdates: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeCommon(uid, overrides = {}) {
  const now = pastDate();
  return {
    userId: uid,
    authorName: "Ananya",
    sharedSpaceId: "space_1",
    sharingPermission: "SHARED",
    sharedViewerUids: [uid, BOB_UID],
    recordDate: "2026-12-05",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("tasks").get());
  await assertFails(unauth.collection("periodRecords").get());
  await assertFails(unauth.collection("inviteCodes").doc("BHINDLA1").get());
  await assertFails(
    unauth.collection("waterEntries").doc("w1").set({
      ...makeCommon(ALICE_UID),
      amountMl: 500,
      bottleLabel: "500 ml",
      entryTime: "09:30",
    })
  );
});

test("User profile enforces strict PII isolation and schema validation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set(makeUserProfile(ALICE_UID))
  );

  // Bob cannot read or update Alice's profile (PII isolation)
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" })
  );

  // Ghost field rejection (Shadow Update Test)
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .update({ isAdmin: true, updatedAt: pastDate(500) })
  );

  // Valid partial update preserving createdAt including heightCm & weightKg
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      gender: "FEMALE",
      heightCm: 168.5,
      weightKg: 62.0,
      waterTargetMl: 3000,
      currentEmotion: "CUSTOM_PEACEFUL",
      customEmotionsJson: "[{\"key\":\"CUSTOM_PEACEFUL\",\"emoji\":\"🌸\",\"labelEn\":\"Peaceful\",\"colorHex\":\"#0D9488\",\"isCustom\":true}]",
      showEmotionLabels: false,
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid gender enum
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      gender: "INVALID_GENDER",
      updatedAt: pastDate(450),
    })
  );

  // Reject out-of-range heightCm or weightKg
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      heightCm: 350,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      weightKg: 5,
      updatedAt: pastDate(400),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      waterTargetMl: 2800,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Two-phone SharedSpace creation, invite code join, and member removal", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();
  const now = pastDate();

  // Alice creates shared space + invite code + owner member doc
  await assertSucceeds(
    alice.collection("sharedSpaces").doc("space_1").set({
      ownerId: ALICE_UID,
      ownerName: "Ananya",
      name: "Bhindla Shared Space",
      inviteCode: "BHN482",
      memberUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("inviteCodes").doc("BHN482").set({
      code: "BHN482",
      spaceId: "space_1",
      ownerId: ALICE_UID,
      spaceName: "Bhindla Shared Space",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invite codes cannot be listed
  await assertFails(mallory.collection("inviteCodes").get());

  // Bob looks up invite code via exact get() and joins space_1
  await assertSucceeds(bob.collection("inviteCodes").doc("BHN482").get());
  await assertSucceeds(
    bob.collection("sharedSpaces").doc("space_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(500),
    })
  );

  // Bob creates his member record
  await assertSucceeds(
    bob.collection("members").doc("space_1_" + BOB_UID).set({
      spaceId: "space_1",
      userId: BOB_UID,
      ownerId: ALICE_UID,
      displayName: "Rohan",
      gender: "MALE",
      role: "member",
      sharedViewerUids: [ALICE_UID, BOB_UID],
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Both Alice and Bob can query their sharedSpaces via whereArrayContains
  await assertSucceeds(
    alice.collection("sharedSpaces").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    bob.collection("sharedSpaces").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Mallory cannot read space_1
  await assertFails(mallory.collection("sharedSpaces").doc("space_1").get());

  // Alice revokes Bob's access
  await assertSucceeds(
    alice.collection("sharedSpaces").doc("space_1").update({
      memberUids: [ALICE_UID],
      updatedAt: pastDate(200),
    })
  );
  await assertFails(bob.collection("sharedSpaces").doc("space_1").get());
});

test("Period records are strictly private by default and share only with explicit consent", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Private period record cannot include sharedViewerUids
  await assertFails(
    alice.collection("periodRecords").doc("p_invalid").set({
      ...makeCommon(ALICE_UID, {
        sharingPermission: "PRIVATE",
        sharedViewerUids: [BOB_UID],
      }),
      startDate: "2026-12-01",
      endDate: "2026-12-05",
      durationDays: 5,
      cycleLengthDays: 28,
      symptoms: ["Cramps"],
      notes: "Private note",
    })
  );

  // Valid private period record
  await assertSucceeds(
    alice.collection("periodRecords").doc("p1").set({
      ...makeCommon(ALICE_UID, {
        sharingPermission: "PRIVATE",
        sharedViewerUids: [],
      }),
      startDate: "2026-12-01",
      endDate: "2026-12-05",
      durationDays: 5,
      cycleLengthDays: 28,
      symptoms: ["Cramps"],
      notes: "Private note",
    })
  );

  // Bob cannot read private period record
  await assertFails(bob.collection("periodRecords").doc("p1").get());

  // Alice explicitly grants period sharing consent
  await assertSucceeds(
    alice.collection("periodRecords").doc("p1").update({
      sharingPermission: "SHARED",
      sharedViewerUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(500),
    })
  );

  // Now Bob can read it via sharedViewerUids query, but cannot modify or delete it
  await assertSucceeds(
    bob.collection("periodRecords").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    bob.collection("periodRecords").doc("p1").update({ notes: "Tampered", updatedAt: pastDate(100) })
  );
  await assertFails(bob.collection("periodRecords").doc("p1").delete());
});

test("All tracking collections validate Kotlin payloads, queries, and cross-user protection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();

  await assertSucceeds(
    alice.collection("dailySchedules").doc("s1").set({
      ...makeCommon(ALICE_UID),
      title: "Morning Yoga",
      description: "30 min stretch",
      startTime: "06:30",
      endTime: "07:00",
      status: "COMPLETED",
      repeatDays: [1, 2, 3, 4, 5],
      reminderEnabled: true,
    })
  );

  await assertSucceeds(
    alice.collection("tasks").doc("t1").set({
      ...makeCommon(ALICE_UID),
      title: "Prepare lunch",
      description: "Dal and paneer",
      dueTime: "12:00",
      priority: "HIGH",
      status: "PENDING",
    })
  );

  await assertSucceeds(
    alice.collection("foodEntries").doc("f1").set({
      ...makeCommon(ALICE_UID),
      category: "BREAKFAST",
      foodName: "Poha & Sprouts",
      quantity: 1.5,
      unit: "BOWLS",
      mealTime: "08:30",
      notes: "Light breakfast",
    })
  );

  await assertSucceeds(
    alice.collection("milkEntries").doc("m1").set({
      ...makeCommon(ALICE_UID),
      amountMl: 250,
      entryTime: "08:00",
      notes: "Warm turmeric milk",
    })
  );

  await assertSucceeds(
    alice.collection("proteinEntries").doc("pr1").set({
      ...makeCommon(ALICE_UID),
      foodName: "Paneer",
      foodCategory: "Dairy",
      quantity: 100,
      unit: "grams",
      proteinGrams: 18,
      manualOverride: false,
      entryTime: "13:00",
    })
  );

  await assertSucceeds(
    alice.collection("waterEntries").doc("w1").set({
      ...makeCommon(ALICE_UID),
      amountMl: 500,
      bottleLabel: "500 ml",
      entryTime: "10:15",
    })
  );

  await assertSucceeds(
    alice.collection("sleepRecords").doc("sl1").set({
      ...makeCommon(ALICE_UID),
      bedTime: "22:30",
      wakeTime: "06:00",
      durationMinutes: 450,
      qualityRating: 4,
      notes: "Restful sleep",
    })
  );

  await assertSucceeds(
    alice.collection("alarms").doc("a1").set({
      ...makeCommon(ALICE_UID),
      label: "Morning Wake Up",
      hour: 6,
      minute: 0,
      enabled: true,
      repeatDays: [1, 2, 3, 4, 5],
      soundUri: "",
      soundName: "Default Alarm",
      lastTriggeredAt: "",
      lastStatus: "SCHEDULED",
    })
  );

  await assertSucceeds(
    alice.collection("emotionRecords").doc("e1").set({
      ...makeCommon(ALICE_UID),
      emotion: "HAPPY",
      moodColorHex: "#6B7280",
      moodEmoji: "😁",
      moodLabel: "Happy",
      entryTime: "09:00",
      notes: "Feeling energetic",
    })
  );

  await assertSucceeds(
    alice.collection("notifications").doc("n1").set({
      ...makeCommon(ALICE_UID),
      category: "water",
      title: "Water logged",
      message: "Ananya logged 500 ml water",
      entryTime: "10:15",
      read: false,
    })
  );

  // Aligned Kotlin queries succeed
  await assertSucceeds(alice.collection("waterEntries").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(
    bob.collection("waterEntries").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );

  // Unfiltered query must fail
  await assertFails(alice.collection("waterEntries").get());
  await assertFails(mallory.collection("waterEntries").doc("w1").get());

  // Reject @DocumentId "id" key inside payload
  await assertFails(
    alice.collection("tasks").doc("t_bad").set({
      id: "t_bad",
      ...makeCommon(ALICE_UID),
      title: "Bad ID",
      description: "",
      dueTime: "",
      priority: "LOW",
      status: "PENDING",
    })
  );
});

test("RemoteRings allow real-time connected ringing, recipient dismiss, sender stop, and block outsiders", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();

  // Alice sends a silent-bypass remote ring to Bob in shared space
  await assertSucceeds(
    alice.collection("remoteRings").doc("ring_1").set({
      ...makeCommon(ALICE_UID),
      senderDeviceId: "device_alice_1",
      targetUserId: BOB_UID,
      message: "Phone Uthao!",
      status: "RINGING",
      bypassSilent: true,
      entryTime: "05:05",
    })
  );

  // Bob can listen via sharedViewerUids and Alice can listen via userId
  await assertSucceeds(
    bob.collection("remoteRings").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    alice.collection("remoteRings").where("userId", "==", ALICE_UID).get()
  );

  // Mallory cannot read or tamper with the ring
  await assertFails(mallory.collection("remoteRings").doc("ring_1").get());
  await assertFails(
    mallory.collection("remoteRings").doc("ring_1").update({
      status: "DISMISSED",
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot alter message or set STOPPED, only DISMISSED
  await assertFails(
    bob.collection("remoteRings").doc("ring_1").update({
      message: "Tampered",
      status: "DISMISSED",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    bob.collection("remoteRings").doc("ring_1").update({
      status: "STOPPED",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    bob.collection("remoteRings").doc("ring_1").update({
      status: "DISMISSED",
      updatedAt: pastDate(300),
    })
  );

  // Alice can also stop a ring she sent
  await assertSucceeds(
    alice.collection("remoteRings").doc("ring_2").set({
      ...makeCommon(ALICE_UID, { sharingPermission: "PRIVATE", sharedViewerUids: [] }),
      senderDeviceId: "device_alice_1",
      targetUserId: "",
      message: "Same-account second phone ring",
      status: "RINGING",
      bypassSilent: true,
      entryTime: "05:06",
    })
  );
  await assertSucceeds(
    alice.collection("remoteRings").doc("ring_2").update({
      status: "STOPPED",
      updatedAt: pastDate(200),
    })
  );
});

test("SleepStatuses enforce private-by-default protection, opt-in sharing, and owner-only writes", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();

  // Before doc exists: owner can check existence via get(), non-owners cannot
  await assertSucceeds(alice.collection("sleepStatuses").doc(ALICE_UID).get());
  await assertFails(bob.collection("sleepStatuses").doc(ALICE_UID).get());
  await assertFails(mallory.collection("sleepStatuses").doc(ALICE_UID).get());

  // Private by default: Bob cannot read Alice's sleep status
  await assertSucceeds(
    alice.collection("sleepStatuses").doc(ALICE_UID).set({
      ...makeCommon(ALICE_UID, { sharingPermission: "PRIVATE", sharedViewerUids: [] }),
      state: "SLEEPY",
      sleepStartTime: "",
      wakeTime: "",
      autoDetected: false,
      statusNote: "Feeling sleepy",
      entryTime: "23:15",
    })
  );
  await assertFails(bob.collection("sleepStatuses").doc(ALICE_UID).get());
  await assertFails(mallory.collection("sleepStatuses").doc(ALICE_UID).get());

  // Alice explicitly enables live sleep status sharing and drifts into Auto-Detected Sleep Mode
  await assertSucceeds(
    alice.collection("sleepStatuses").doc(ALICE_UID).update({
      sharingPermission: "SHARED",
      sharedViewerUids: [ALICE_UID, BOB_UID],
      state: "ASLEEP",
      sleepStartTime: "23:30",
      autoDetected: true,
      statusNote: "Auto Sleep Mode: drifted off around 23:30",
      entryTime: "23:45",
      updatedAt: pastDate(400),
    })
  );

  // Bob can now observe Alice's shared sleep status, but cannot modify or delete it
  await assertSucceeds(
    bob.collection("sleepStatuses").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    bob.collection("sleepStatuses").doc(ALICE_UID).update({
      state: "AWAKE",
      updatedAt: pastDate(200),
    })
  );
  await assertFails(bob.collection("sleepStatuses").doc(ALICE_UID).delete());
  await assertFails(mallory.collection("sleepStatuses").doc(ALICE_UID).get());

  // Alice switches to Private / Ghost mode -> Bob immediately loses access
  await assertSucceeds(
    alice.collection("sleepStatuses").doc(ALICE_UID).update({
      sharingPermission: "PRIVATE",
      sharedViewerUids: [],
      updatedAt: pastDate(100),
    })
  );
  await assertFails(bob.collection("sleepStatuses").doc(ALICE_UID).get());
});

test("WatchRooms and WatchIceCandidates allow connected WebRTC signaling, screen-share sync, and block outsiders", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();

  // Alice creates a shared Watch Together room with an SDP offer
  await assertSucceeds(
    alice.collection("watchRooms").doc("watch_space_1").set({
      ...makeCommon(ALICE_UID),
      status: "RINGING",
      hostUserId: ALICE_UID,
      hostName: "Ananya",
      guestUserId: "",
      guestName: "",
      mode: "SCREEN_SHARE",
      screenSharingByUid: ALICE_UID,
      mediaUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
      mediaTitle: "Movie Night",
      mediaPlaying: true,
      mediaPositionSec: 42,
      offerSdp: "v=0\r\no=- 12345 2 IN IP4 127.0.0.1\r\ns=-\r\n",
      answerSdp: "",
      offerVersion: 1,
      callSessionId: "sess_001",
    })
  );

  // Bob can query and answer the call + update synced playback
  await assertSucceeds(
    bob.collection("watchRooms").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bob.collection("watchRooms").doc("watch_space_1").update({
      status: "ACTIVE",
      guestUserId: BOB_UID,
      guestName: "Rohan",
      answerSdp: "v=0\r\no=- 67890 2 IN IP4 127.0.0.1\r\ns=-\r\n",
      mediaPlaying: false,
      mediaPositionSec: 55,
      updatedAt: pastDate(400),
    })
  );

  // Bob cannot hijack sharedViewerUids or inject ghost fields
  await assertFails(
    bob.collection("watchRooms").doc("watch_space_1").update({
      sharedViewerUids: [BOB_UID, MALLORY_UID],
      updatedAt: pastDate(300),
    })
  );
  await assertFails(
    bob.collection("watchRooms").doc("watch_space_1").update({
      adminOverride: true,
      updatedAt: pastDate(300),
    })
  );

  // Mallory cannot read or write WatchRooms
  await assertFails(mallory.collection("watchRooms").doc("watch_space_1").get());
  await assertFails(
    mallory.collection("watchRooms").doc("watch_space_1").update({
      status: "ENDED",
      updatedAt: pastDate(200),
    })
  );

  // ICE candidates exchange between Alice and Bob
  await assertSucceeds(
    alice.collection("watchIceCandidates").doc("ice_1").set({
      ...makeCommon(ALICE_UID),
      roomId: "watch_space_1",
      callSessionId: "sess_001",
      senderRole: "CALLER",
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.5 54321 typ host",
    })
  );
  await assertSucceeds(
    bob.collection("watchIceCandidates").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertFails(mallory.collection("watchIceCandidates").doc("ice_1").get());

  // Bob can clean up ICE candidates on hangup, Mallory cannot
  await assertFails(mallory.collection("watchIceCandidates").doc("ice_1").delete());
  await assertSucceeds(bob.collection("watchIceCandidates").doc("ice_1").delete());
});

test("GameRooms and GameChatMessages: 2-player moves and in-game chat scoped strictly to space members", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();

  // Alice creates a shared Ludo room
  await assertSucceeds(
    alice.collection("gameRooms").doc("game_space_1_LUDO").set({
      ...makeCommon(ALICE_UID),
      gameType: "LUDO",
      status: "ACTIVE",
      player1Uid: ALICE_UID,
      player1Name: "Priya",
      player2Uid: BOB_UID,
      player2Name: "Rohan",
      currentTurnUid: ALICE_UID,
      winnerUid: "",
      winnerName: "",
      boardStateJson: "{\"p1\":[-1,-1,-1,-1],\"p2\":[-1,-1,-1,-1]}",
      lastDice: 6,
      lastMoveText: "Priya rolled 6!",
      moveVersion: 1,
    })
  );

  // Bob can read and submit his move
  await assertSucceeds(
    bob.collection("gameRooms").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bob.collection("gameRooms").doc("game_space_1_LUDO").update({
      currentTurnUid: ALICE_UID,
      lastDice: 4,
      lastMoveText: "Rohan moved token 1",
      moveVersion: 2,
      updatedAt: pastDate(400),
    })
  );

  // Bob cannot hijack sharedViewerUids or inject unknown fields
  await assertFails(
    bob.collection("gameRooms").doc("game_space_1_LUDO").update({
      sharedViewerUids: [BOB_UID, MALLORY_UID],
      updatedAt: pastDate(300),
    })
  );
  await assertFails(
    bob.collection("gameRooms").doc("game_space_1_LUDO").update({
      cheatCode: true,
      updatedAt: pastDate(300),
    })
  );

  // Mallory cannot read or modify gameRooms
  await assertFails(mallory.collection("gameRooms").doc("game_space_1_LUDO").get());
  await assertFails(
    mallory.collection("gameRooms").doc("game_space_1_LUDO").update({
      winnerUid: MALLORY_UID,
      updatedAt: pastDate(200),
    })
  );

  // In-game chat messages
  await assertSucceeds(
    alice.collection("gameChatMessages").doc("gchat_1").set({
      ...makeCommon(ALICE_UID),
      roomId: "game_space_1_LUDO",
      text: "Nice move! 🎲🔥",
      entryTime: "21:15",
    })
  );
  await assertSucceeds(
    bob.collection("gameChatMessages").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertFails(mallory.collection("gameChatMessages").doc("gchat_1").get());
  await assertFails(
    alice.collection("gameChatMessages").doc("gchat_1").update({
      text: "Edited",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(bob.collection("gameChatMessages").doc("gchat_1").delete());
  await assertSucceeds(alice.collection("gameChatMessages").doc("gchat_1").delete());
});

test("MonthlyGoals, WeeklyGoals, upgraded Tasks (carry-forward), and linked DailySchedules enforce schema & isolation", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();

  // Unauthenticated denied
  await assertFails(unauth.collection("monthlyGoals").get());
  await assertFails(unauth.collection("weeklyGoals").get());

  // Valid MonthlyGoal
  await assertSucceeds(
    alice.collection("monthlyGoals").doc("mg_1").set({
      ...makeCommon(ALICE_UID),
      title: "Complete Paper 1",
      description: "Finish 4 units and revise all topics",
      category: "STUDY",
      targetYear: 2026,
      targetMonth: 12,
      startDate: "2026-12-01",
      endDate: "2026-12-31",
      targetValue: 4,
      completedValue: 0,
      unitLabel: "units",
      priority: "HIGH",
      status: "IN_PROGRESS",
      reminderEnabled: true,
    })
  );

  // Valid WeeklyGoal linked to mg_1
  await assertSucceeds(
    alice.collection("weeklyGoals").doc("wg_1").set({
      ...makeCommon(ALICE_UID),
      monthlyGoalId: "mg_1",
      title: "Complete Unit 1",
      description: "Week 1 target",
      category: "STUDY",
      targetYear: 2026,
      targetMonth: 12,
      weekIndex: 1,
      weekStartDate: "2026-12-01",
      weekEndDate: "2026-12-06",
      deadlineDate: "2026-12-06",
      targetValue: 1,
      completedValue: 0,
      priority: "HIGH",
      status: "PENDING",
      reminderEnabled: true,
    })
  );

  // Valid upgraded Task with goal links and carry-forward audit fields
  await assertSucceeds(
    alice.collection("tasks").doc("t_upgraded").set({
      ...makeCommon(ALICE_UID),
      title: "Prepare Unit 1 Notes",
      description: "Chapter 1-3 summary",
      dueTime: "18:00",
      priority: "HIGH",
      status: "PENDING",
      category: "STUDY",
      startDate: "2026-12-02",
      deadlineDate: "2026-12-05",
      reminderEnabled: true,
      monthlyGoalId: "mg_1",
      weeklyGoalId: "wg_1",
      originalRecordDate: "2026-12-02",
      carryForwardCount: 0,
      carryForwardHistory: [],
      completedDate: "",
    })
  );

  // Valid carry-forward update + SKIPPED status support
  await assertSucceeds(
    alice.collection("tasks").doc("t_upgraded").update({
      recordDate: "2026-12-06",
      originalRecordDate: "2026-12-02",
      deadlineDate: "2026-12-05",
      carryForwardCount: 1,
      carryForwardHistory: ["2026-12-02 -> 2026-12-06 (Auto)"],
      status: "PENDING",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    alice.collection("tasks").doc("t_upgraded").update({
      status: "SKIPPED",
      updatedAt: pastDate(400),
    })
  );

  // Valid DailySchedule linked to existing To-Do task
  await assertSucceeds(
    alice.collection("dailySchedules").doc("s_linked").set({
      ...makeCommon(ALICE_UID),
      title: "Study Unit 1",
      description: "Focused morning block",
      startTime: "10:00",
      endTime: "12:00",
      status: "PENDING",
      repeatDays: [],
      reminderEnabled: true,
      linkedTaskId: "t_upgraded",
      linkedTaskTitle: "Prepare Unit 1 Notes",
    })
  );

  // Shared viewer Bob can read, cannot modify or delete
  await assertSucceeds(
    bob.collection("monthlyGoals").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bob.collection("weeklyGoals").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    bob.collection("monthlyGoals").doc("mg_1").update({ title: "Tampered", updatedAt: pastDate(100) })
  );
  await assertFails(bob.collection("weeklyGoals").doc("wg_1").delete());

  // Mallory denied completely
  await assertFails(mallory.collection("monthlyGoals").doc("mg_1").get());
  await assertFails(mallory.collection("weeklyGoals").doc("wg_1").get());

  // Ghost field & invalid category rejected
  await assertFails(
    alice.collection("monthlyGoals").doc("mg_1").update({
      ghostField: "bad",
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    alice.collection("weeklyGoals").doc("wg_bad").set({
      ...makeCommon(ALICE_UID),
      monthlyGoalId: "",
      title: "Bad Week Index",
      description: "",
      category: "STUDY",
      targetYear: 2026,
      targetMonth: 12,
      weekIndex: 9,
      weekStartDate: "2026-12-01",
      weekEndDate: "2026-12-06",
      deadlineDate: "2026-12-06",
      targetValue: 1,
      completedValue: 0,
      priority: "LOW",
      status: "PENDING",
      reminderEnabled: false,
    })
  );
});

test("3-Mode Personal, Friend & Common Schedule: strict 2-user limit, privacy isolation, collaborative Common edits, and independent sharedCompletions", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();
  const now = pastDate();

  // 1. Strict 2-user connection limit: Alice creates space, Bob joins (2/2), Mallory (3rd user) is BLOCKED
  await assertSucceeds(
    alice.collection("sharedSpaces").doc("space_pair").set({
      ownerId: ALICE_UID,
      ownerName: "Ananya",
      name: "Bhindla Friend Space",
      inviteCode: "PAIR22",
      memberUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("inviteCodes").doc("PAIR22").set({
      code: "PAIR22",
      spaceId: "space_pair",
      ownerId: ALICE_UID,
      spaceName: "Bhindla Friend Space",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("sharedSpaces").doc("space_pair").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(600),
    })
  );
  // 3rd user Mallory CANNOT join a 2-user space!
  await assertFails(
    mallory.collection("sharedSpaces").doc("space_pair").update({
      memberUids: [ALICE_UID, BOB_UID, MALLORY_UID],
      updatedAt: pastDate(500),
    })
  );
  // Even owner Alice cannot add a 3rd user to the 2-user space
  await assertFails(
    alice.collection("sharedSpaces").doc("space_pair").update({
      memberUids: [ALICE_UID, BOB_UID, MALLORY_UID],
      updatedAt: pastDate(500),
    })
  );

  // 2. Private personal schedule is completely hidden from Bob
  await assertSucceeds(
    alice.collection("dailySchedules").doc("s_private").set({
      ...makeCommon(ALICE_UID, {
        sharedSpaceId: "",
        sharingPermission: "PRIVATE",
        sharedViewerUids: [],
      }),
      title: "Private Doctor Visit",
      description: "Personal confidential notes",
      startTime: "15:00",
      endTime: "16:00",
      status: "PENDING",
      repeatDays: [],
      reminderEnabled: true,
      category: "HEALTH",
      priority: "HIGH",
      planningScope: "PERSONAL",
      privateOnly: true,
    })
  );
  await assertFails(bob.collection("dailySchedules").doc("s_private").get());

  // 3. Shared personal schedule: Bob can READ, CANNOT edit or delete
  await assertSucceeds(
    alice.collection("dailySchedules").doc("s_personal_shared").set({
      ...makeCommon(ALICE_UID, { sharedSpaceId: "space_pair" }),
      title: "Alice Reading",
      description: "Personal study note",
      startTime: "08:00",
      endTime: "09:00",
      status: "PENDING",
      repeatDays: [],
      reminderEnabled: true,
      category: "STUDY",
      priority: "MEDIUM",
      planningScope: "PERSONAL",
      privateOnly: false,
    })
  );
  await assertSucceeds(bob.collection("dailySchedules").doc("s_personal_shared").get());
  await assertFails(
    bob.collection("dailySchedules").doc("s_personal_shared").update({
      title: "Bob Modified Personal",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(bob.collection("dailySchedules").doc("s_personal_shared").delete());

  // 4. Common schedule: both Alice and Bob read & edit content, creator-only delete, Mallory denied
  await assertSucceeds(
    alice.collection("dailySchedules").doc("s_common").set({
      ...makeCommon(ALICE_UID, { sharedSpaceId: "space_pair" }),
      title: "Study Together",
      description: "Paper 1 Unit 2",
      startTime: "10:00",
      endTime: "11:00",
      status: "PENDING",
      repeatDays: [],
      reminderEnabled: true,
      category: "STUDY",
      priority: "HIGH",
      planningScope: "COMMON",
      privateOnly: false,
    })
  );
  await assertSucceeds(bob.collection("dailySchedules").doc("s_common").get());
  await assertFails(mallory.collection("dailySchedules").doc("s_common").get());

  // Bob CAN edit mutable fields on a COMMON schedule
  await assertSucceeds(
    bob.collection("dailySchedules").doc("s_common").update({
      title: "Study Together (Updated)",
      startTime: "10:30",
      endTime: "11:30",
      updatedAt: pastDate(350),
    })
  );
  // Bob CANNOT hijack ownership, viewers, or scope on a COMMON schedule
  await assertFails(
    bob.collection("dailySchedules").doc("s_common").update({
      sharedViewerUids: [BOB_UID, MALLORY_UID],
      updatedAt: pastDate(300),
    })
  );
  await assertFails(
    bob.collection("dailySchedules").doc("s_common").update({
      planningScope: "PERSONAL",
      updatedAt: pastDate(300),
    })
  );
  // Bob CANNOT delete Alice's common schedule
  await assertFails(bob.collection("dailySchedules").doc("s_common").delete());

  // 5. Independent per-user SharedCompletions
  const aliceCompId = "SCHEDULE_s_common_" + ALICE_UID;
  const bobCompId = "SCHEDULE_s_common_" + BOB_UID;

  // Pre-create existence check: owner succeeds, non-owner fails
  await assertSucceeds(alice.collection("sharedCompletions").doc(aliceCompId).get());
  await assertFails(bob.collection("sharedCompletions").doc(aliceCompId).get());

  // Alice marks COMPLETED; Bob marks PENDING then COMPLETED independently
  await assertSucceeds(
    alice.collection("sharedCompletions").doc(aliceCompId).set({
      ...makeCommon(ALICE_UID, { sharedSpaceId: "space_pair" }),
      itemType: "SCHEDULE",
      itemId: "s_common",
      status: "COMPLETED",
      completedDate: "2026-12-14",
      progressValue: 1,
    })
  );
  await assertSucceeds(
    bob.collection("sharedCompletions").doc(bobCompId).set({
      ...makeCommon(BOB_UID, {
        authorName: "Rohan",
        sharedSpaceId: "space_pair",
        sharedViewerUids: [ALICE_UID, BOB_UID],
      }),
      itemType: "SCHEDULE",
      itemId: "s_common",
      status: "PENDING",
      completedDate: "",
      progressValue: 0,
    })
  );

  // Both users can read each other's independent completion statuses
  await assertSucceeds(
    alice.collection("sharedCompletions").where("sharedViewerUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    bob.collection("sharedCompletions").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );

  // Bob updates ONLY his own completion record; CANNOT modify or delete Alice's
  await assertSucceeds(
    bob.collection("sharedCompletions").doc(bobCompId).update({
      status: "COMPLETED",
      completedDate: "2026-12-14",
      progressValue: 1,
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    bob.collection("sharedCompletions").doc(aliceCompId).update({
      status: "SKIPPED",
      updatedAt: pastDate(200),
    })
  );
  await assertFails(bob.collection("sharedCompletions").doc(aliceCompId).delete());

  // Spoofing deterministic doc ID for another user fails
  await assertFails(
    bob.collection("sharedCompletions").doc("TASK_t1_" + ALICE_UID).set({
      ...makeCommon(BOB_UID, { sharedSpaceId: "space_pair", sharedViewerUids: [ALICE_UID, BOB_UID] }),
      itemType: "TASK",
      itemId: "t1",
      status: "COMPLETED",
      completedDate: "2026-12-14",
      progressValue: 1,
    })
  );

  // Mallory completely blocked from sharedCompletions
  await assertFails(mallory.collection("sharedCompletions").doc(aliceCompId).get());
  await assertFails(mallory.collection("sharedCompletions").doc(bobCompId).get());
});

test("College SyllabusSubjects enforce Personal privacy, Common 2-user editing, and per-user SYLLABUS_TOPIC completions", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();

  const unitsJson = JSON.stringify([
    {
      id: "u1",
      title: "Unit 1: Mechanics",
      subUnits: [
        { id: "u1_s1", title: "Newton's Laws", completed: false },
        { id: "u1_s2", title: "Work & Energy", completed: true },
      ],
    },
  ]);

  // Unauthenticated denied
  await assertFails(unauth.collection("syllabusSubjects").get());

  // 1. Personal private syllabus subject: hidden from Bob & Mallory
  await assertSucceeds(
    alice.collection("syllabusSubjects").doc("subj_priv").set({
      ...makeCommon(ALICE_UID, { sharedSpaceId: "", sharingPermission: "PRIVATE", sharedViewerUids: [] }),
      subjectName: "Private Elective",
      paperCode: "EL-101",
      examDate: "2027-01-15",
      unitsJson,
      totalSubUnits: 2,
      completedSubUnits: 1,
      sourceType: "MANUAL",
      planningScope: "PERSONAL",
      privateOnly: true,
    })
  );
  await assertFails(bob.collection("syllabusSubjects").doc("subj_priv").get());
  await assertFails(mallory.collection("syllabusSubjects").doc("subj_priv").get());

  // 2. Shared Personal syllabus: Bob can read, cannot edit or delete
  await assertSucceeds(
    alice.collection("syllabusSubjects").doc("subj_pers").set({
      ...makeCommon(ALICE_UID),
      subjectName: "Physics Paper 1",
      paperCode: "PHY-201",
      examDate: "2027-02-01",
      unitsJson,
      totalSubUnits: 2,
      completedSubUnits: 1,
      sourceType: "PHOTO",
      planningScope: "PERSONAL",
      privateOnly: false,
    })
  );
  await assertSucceeds(bob.collection("syllabusSubjects").where("sharedViewerUids", "array-contains", BOB_UID).get());
  await assertFails(
    bob.collection("syllabusSubjects").doc("subj_pers").update({ subjectName: "Tampered", updatedAt: pastDate(300) })
  );
  await assertFails(bob.collection("syllabusSubjects").doc("subj_pers").delete());

  // 3. Common College Syllabus: both Alice & Bob can read and edit structure; only Alice can delete; Mallory blocked
  await assertSucceeds(
    alice.collection("syllabusSubjects").doc("subj_common").set({
      ...makeCommon(ALICE_UID),
      subjectName: "Data Structures",
      paperCode: "CS-301",
      examDate: "2027-03-10",
      unitsJson,
      totalSubUnits: 2,
      completedSubUnits: 1,
      sourceType: "PDF",
      planningScope: "COMMON",
      privateOnly: false,
    })
  );
  await assertSucceeds(
    bob.collection("syllabusSubjects").doc("subj_common").update({
      examDate: "2027-03-12",
      updatedAt: pastDate(250),
    })
  );
  // Bob cannot hijack scope or viewer UIDs
  await assertFails(
    bob.collection("syllabusSubjects").doc("subj_common").update({
      planningScope: "PERSONAL",
      updatedAt: pastDate(200),
    })
  );
  await assertFails(bob.collection("syllabusSubjects").doc("subj_common").delete());
  await assertFails(mallory.collection("syllabusSubjects").doc("subj_common").get());

  // 4. Independent SYLLABUS_TOPIC completion tracking for Common subjects
  const bobTopicCompId = "SYLLABUS_TOPIC_subj_common_u1_s1_" + BOB_UID;
  await assertSucceeds(
    bob.collection("sharedCompletions").doc(bobTopicCompId).set({
      ...makeCommon(BOB_UID, { authorName: "Rohan", sharedViewerUids: [ALICE_UID, BOB_UID] }),
      itemType: "SYLLABUS_TOPIC",
      itemId: "subj_common_u1_s1",
      status: "COMPLETED",
      completedDate: "2026-12-14",
      progressValue: 1,
    })
  );
  await assertSucceeds(alice.collection("sharedCompletions").doc(bobTopicCompId).get());
  await assertFails(mallory.collection("sharedCompletions").doc(bobTopicCompId).get());
});

test("Divyadristhi MusicRooms allow both linked friends to play/pause/seek/edit queue while blocking strangers", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();

  const queueJson = JSON.stringify([
    {
      id: "audius_123",
      title: "Midnight Study Lofi",
      artist: "Lofi Beats",
      artworkUrl: "https://example.com/art.jpg",
      streamUrl: "https://api.audius.co/v1/tracks/123/stream?app_name=Bhindla",
      sourceType: "AUDIUS",
      durationSec: 210,
      bitrateKbps: 64,
      liveStream: false,
      addedByName: "Ananya",
      addedByUid: ALICE_UID,
    },
  ]);

  // Unauthenticated denied
  await assertFails(unauth.collection("musicRooms").get());

  // Alice creates a shared music room for Alice & Bob
  await assertSucceeds(
    alice.collection("musicRooms").doc("music_room_1").set({
      ...makeCommon(ALICE_UID),
      status: "ACTIVE",
      currentTrackId: "audius_123",
      currentTrackTitle: "Midnight Study Lofi",
      currentTrackArtist: "Lofi Beats",
      currentTrackArtworkUrl: "https://example.com/art.jpg",
      currentStreamUrl: "https://api.audius.co/v1/tracks/123/stream?app_name=Bhindla",
      sourceType: "AUDIUS",
      bitrateKbps: 64,
      durationSec: 210,
      liveStream: false,
      playing: true,
      positionMs: 12000,
      positionUpdatedAtEpochMs: Date.now() - 1000,
      queueJson,
      queueIndex: 0,
      repeatMode: "ALL",
      dataSaverEnabled: true,
      playbackVersion: 1,
      updatedByUid: ALICE_UID,
      updatedByName: "Ananya",
    })
  );

  // Bob (linked friend) can list, read, pause, seek, and switch songs
  await assertSucceeds(
    bob.collection("musicRooms").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bob.collection("musicRooms").doc("music_room_1").update({
      currentTrackId: "yt_dQw4w9WgXcQ",
      currentTrackTitle: "Kesariya - Brahmastra",
      currentTrackArtist: "Arijit Singh",
      currentStreamUrl: "yt://dQw4w9WgXcQ",
      sourceType: "YOUTUBE",
      playing: true,
      positionMs: 45000,
      positionUpdatedAtEpochMs: Date.now() - 500,
      playbackVersion: 2,
      updatedByUid: BOB_UID,
      updatedByName: "Rohan",
      updatedAt: pastDate(200),
    })
  );

  // Bob cannot tamper with ownership, sharedViewerUids, or invalid sourceType
  await assertFails(
    bob.collection("musicRooms").doc("music_room_1").update({
      sharedViewerUids: [BOB_UID],
      updatedAt: pastDate(150),
    })
  );
  await assertFails(
    bob.collection("musicRooms").doc("music_room_1").update({
      sourceType: "UNKNOWN_INVALID",
      updatedAt: pastDate(150),
    })
  );
  await assertFails(bob.collection("musicRooms").doc("music_room_1").delete());

  // Stranger (Mallory) is completely denied from reading or mutating
  await assertFails(mallory.collection("musicRooms").doc("music_room_1").get());
  await assertFails(
    mallory.collection("musicRooms").doc("music_room_1").update({
      playing: false,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(mallory.collection("musicRooms").doc("music_room_1").delete());

  // Owner (Alice) can delete her music room
  await assertSucceeds(alice.collection("musicRooms").doc("music_room_1").delete());
});

test("MusicPlaylists enforce private Liked Songs, shared friend custom playlists, and block outsiders", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();

  const tracksJson = JSON.stringify([
    { id: "saavn_1", title: "Kesariya", artist: "Arijit Singh", streamUrl: "https://aac.saavncdn.com/1_96.mp4", sourceType: "DIRECT_URL" }
  ]);

  // 1. Alice creates her private Liked Songs collection
  await assertSucceeds(
    alice.collection("musicPlaylists").doc(`liked_${ALICE_UID}`).set({
      ...makeCommon(ALICE_UID, { sharingPermission: "PRIVATE", sharedViewerUids: [] }),
      playlistName: "Liked Songs",
      emoji: "💚",
      isLikedPlaylist: true,
      tracksJson,
      trackCount: 1,
    })
  );

  // Neither Bob nor Mallory can read or modify Alice's private Liked Songs
  await assertFails(bob.collection("musicPlaylists").doc(`liked_${ALICE_UID}`).get());
  await assertFails(mallory.collection("musicPlaylists").doc(`liked_${ALICE_UID}`).get());

  // 2. Alice creates a SHARED custom playlist with Bob
  await assertSucceeds(
    alice.collection("musicPlaylists").doc("pl_study_vibes").set({
      ...makeCommon(ALICE_UID),
      playlistName: "Late Night Study Mix",
      emoji: "🎧",
      isLikedPlaylist: false,
      tracksJson,
      trackCount: 1,
    })
  );

  // Bob can read and add tracks to the shared custom playlist
  await assertSucceeds(
    bob.collection("musicPlaylists").where("sharedViewerUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bob.collection("musicPlaylists").doc("pl_study_vibes").update({
      tracksJson: JSON.stringify([
        { id: "saavn_1", title: "Kesariya", artist: "Arijit Singh", streamUrl: "https://aac.saavncdn.com/1_96.mp4" },
        { id: "yt_abc12345678", title: "Lofi Beats", artist: "Chill", streamUrl: "yt://abc12345678" }
      ]),
      trackCount: 2,
      updatedAt: pastDate(200),
    })
  );

  // Bob cannot rename, flip isLikedPlaylist, tamper with viewers, or delete Alice's playlist
  await assertFails(
    bob.collection("musicPlaylists").doc("pl_study_vibes").update({
      playlistName: "Hacked Name",
      updatedAt: pastDate(150),
    })
  );
  await assertFails(bob.collection("musicPlaylists").doc("pl_study_vibes").delete());

  // Mallory is completely blocked
  await assertFails(mallory.collection("musicPlaylists").doc("pl_study_vibes").get());
  await assertFails(
    mallory.collection("musicPlaylists").doc("pl_study_vibes").update({
      tracksJson: "[]",
      trackCount: 0,
      updatedAt: pastDate(100),
    })
  );

  // Owner (Alice) can delete her playlist
  await assertSucceeds(alice.collection("musicPlaylists").doc("pl_study_vibes").delete());
});





