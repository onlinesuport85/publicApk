const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user: cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("favorites").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("favorites").doc("nasa_tv_hd").set({
      channelId: "nasa_tv_hd",
      channelName: "NASA+ Live",
      channelNumber: 101,
      category: "SCIENCE",
      streamUrl: "https://ntv1.akamaized.net/hls/live/2014075/NASA-NTV1-HLS/master.m3u8",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("User profile: owner create, partial update, and ghost/immutable field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Viewer",
      email: "alice@example.com",
      autoPlayOnSelect: true,
      muteOnStart: false,
      scaleMode: "FIT",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update of preferences
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      scaleMode: "ZOOM",
      muteOnStart: true,
      lastChannelId: "nasa_tv_hd",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field (shadow update)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      scaleMode: "FILL",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation: Bob cannot read or mutate Alice's profile, favorites, or custom streams", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("nasa_tv_hd").set({
      channelId: "nasa_tv_hd",
      channelName: "NASA+ Live",
      channelNumber: 101,
      category: "SCIENCE",
      streamUrl: "https://ntv1.akamaized.net/hls/live/2014075/NASA-NTV1-HLS/master.m3u8",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("favorites").doc("nasa_tv_hd").delete()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("custom_streams").doc("stream_1").set({
      name: "Hijack",
      streamUrl: "https://example.com/live.m3u8",
      category: "CUSTOM",
      channelNumber: 901,
      country: "CUSTOM",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Custom streams & recents: valid Kotlin-aligned payloads succeed, invalid URL/ID/@DocumentId id key fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Valid custom stream (without @DocumentId "id" field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_streams").doc("custom_feed_1").set({
      name: "My News Feed",
      streamUrl: "https://example.com/live/master.m3u8",
      category: "CUSTOM",
      channelNumber: 901,
      country: "CUSTOM",
      createdAt: past,
      updatedAt: past,
    })
  );

  // List subcollection succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_streams").get()
  );

  // Reject extra @DocumentId "id" key in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_streams").doc("custom_feed_2").set({
      id: "custom_feed_2",
      name: "Bad Key Feed",
      streamUrl: "https://example.com/live/master.m3u8",
      category: "CUSTOM",
      channelNumber: 902,
      country: "CUSTOM",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject non-HTTP URL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_streams").doc("custom_feed_3").set({
      name: "Bad Scheme",
      streamUrl: "ftp://example.com/live.m3u8",
      category: "CUSTOM",
      channelNumber: 903,
      country: "CUSTOM",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid recent watch create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("recents").doc("nasa_tv_hd").set({
      channelId: "nasa_tv_hd",
      channelName: "NASA+ Live",
      channelNumber: 101,
      streamUrl: "https://ntv1.akamaized.net/hls/live/2014075/NASA-NTV1-HLS/master.m3u8",
      watchedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("recents").doc("nasa_tv_hd").update({
      watchedAt: new Date(Date.now() - 1000),
    })
  );
});
