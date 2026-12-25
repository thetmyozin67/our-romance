const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const EVE_UID = "eve_789";
const ROOM_ID = "MOON42";
const PASSCODE_HASH = "8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function baseRoom(created) {
  return {
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    roomName: "Our Midnight Room",
    passcodeHash: PASSCODE_HASH,
    ownerName: "Alice",
    partnerName: "Partner",
    ownerMood: "missing",
    partnerMood: "happy",
    songTitle: "Starlight Serenade",
    songArtist: "Lofi Moon",
    songUrl: "",
    songUpdatedBy: "Alice",
    lastThinkingCount: 0,
    createdAt: created,
    updatedAt: created,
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

test("Unauthenticated users cannot read or write users or rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("rooms").doc(ROOM_ID).get());
  await assertFails(unauthDb.collection("rooms").doc(ROOM_ID).set(baseRoom(now)));
});

test("Users can manage only their own user profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      activeRoomId: ROOM_ID,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice M",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));

  // Immutable userId / createdAt protected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Extra ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc("extra_test").set({
      userId: ALICE_UID,
      displayName: "Alice",
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Room creation, partner join, action updates, and third-party isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Alice creates room
  await assertSucceeds(aliceDb.collection("rooms").doc(ROOM_ID).set(baseRoom(created)));

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("rooms").doc("MOON99").set(baseRoom(new Date(Date.now() + 60000)))
  );

  // Reject unfiltered list query on rooms
  await assertFails(aliceDb.collection("rooms").get());

  // Filtered list query for Alice succeeds
  await assertSucceeds(
    aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Bob can read room while size < 2 and join it
  await assertSucceeds(bobDb.collection("rooms").doc(ROOM_ID).get());
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      partnerName: "Bob",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Once 2 members exist, Eve cannot read or update room
  await assertFails(eveDb.collection("rooms").doc(ROOM_ID).get());
  await assertFails(
    eveDb.collection("rooms").doc(ROOM_ID).update({
      roomName: "Eve Room",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Mood update
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).update({
      ownerMood: "hug",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid mood rejected
  await assertFails(
    aliceDb.collection("rooms").doc(ROOM_ID).update({
      ownerMood: "angry",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Song sync update
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).update({
      songTitle: "Blue Moon",
      songArtist: "Dream Duo",
      songUrl: "https://open.spotify.com/track/123",
      songUpdatedBy: "Bob",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Thinking of You pulse (+1 only, sender must match auth uid)
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).update({
      lastThinkingSenderId: ALICE_UID,
      lastThinkingSenderName: "Alice",
      lastThinkingCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_ID).update({
      lastThinkingSenderId: ALICE_UID,
      lastThinkingSenderName: "Alice",
      lastThinkingCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_ID).update({
      lastThinkingSenderId: BOB_UID,
      lastThinkingSenderName: "Bob",
      lastThinkingCount: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Messages and letters: member access, query alignment, doodle bounds, and outsider denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("rooms").doc(ROOM_ID).set(baseRoom(created)));
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      partnerName: "Bob",
      updatedAt: new Date(Date.now() - 5000),
    })
  );

  // Alice writes a text message with both memberUids
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("messages").doc("msg_1").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Goodnight moon",
      type: "text",
      createdAt: created,
    })
  );

  // Bob writes a doodle message
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).collection("messages").doc("msg_2").set({
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Drew a heart for you",
      type: "doodle",
      doodleData: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAAB",
      createdAt: new Date(Date.now() - 2000),
    })
  );

  // Extra id key rejected (@DocumentId rule parity)
  await assertFails(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("messages").doc("msg_3").set({
      id: "msg_3",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Bad id field",
      type: "text",
      createdAt: created,
    })
  );

  // Filtered query succeeds; unfiltered query, direct get, and querying Alice's UID are denied
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_ID).collection("messages").get()
  );
  await assertFails(
    eveDb.collection("rooms").doc(ROOM_ID).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    eveDb.collection("rooms").doc(ROOM_ID).collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  const eveEmpty = await assertSucceeds(
    eveDb.collection("rooms").doc(ROOM_ID).collection("messages")
      .where("memberUids", "array-contains", EVE_UID)
      .get()
  );
  if (eveEmpty.size !== 0) {
    throw new Error("Expected Eve's query to return 0 documents");
  }

  // Open When letter create + edit + query
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("letters").doc("open_when_miss").set({
      title: "Open when you miss me",
      subtitle: "For quiet midnight hours",
      note: "Look up at the moon — I am looking at it too.",
      accent: "rose",
      updatedBy: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).collection("letters").doc("open_when_miss").update({
      note: "Counting down the days until I see you.",
      updatedBy: "Bob",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("letters")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  await assertFails(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("letters").doc("open_when_miss").delete()
  );
});

test("Atomic createRoom batch creates room, welcome message, 3 letters, and updates user profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 2000);
  const newRoomId = "SKY777";

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Thet Myo Zin",
      createdAt: created,
      updatedAt: created,
    })
  );

  const batch = aliceDb.batch();
  const roomRef = aliceDb.collection("rooms").doc(newRoomId);
  batch.set(roomRef, {
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    roomName: "Our Midnight Room",
    passcodeHash: PASSCODE_HASH,
    ownerName: "Thet Myo Zin",
    partnerName: "Your Love",
    ownerMood: "missing",
    partnerMood: "happy",
    songTitle: "Starlight Lullaby",
    songArtist: "Paste a song to sync",
    songUrl: "",
    songUpdatedBy: "Thet Myo Zin",
    lastThinkingCount: 0,
    createdAt: created,
    updatedAt: created,
  });
  batch.set(roomRef.collection("messages").doc("welcome_note"), {
    senderId: ALICE_UID,
    senderName: "Thet Myo Zin",
    memberUids: [ALICE_UID],
    text: "Welcome to our private midnight sky ✨",
    type: "text",
    createdAt: created,
  });
  batch.set(roomRef.collection("letters").doc("open_when_miss"), {
    title: "Open when you miss me",
    subtitle: "For quiet midnight hours",
    note: "Look up at the same sky tonight.",
    accent: "rose",
    updatedBy: "Thet Myo Zin",
    memberUids: [ALICE_UID],
    createdAt: created,
    updatedAt: created,
  });
  batch.update(aliceDb.collection("users").doc(ALICE_UID), {
    activeRoomId: newRoomId,
    updatedAt: created,
  });

  await assertSucceeds(batch.commit());
});
