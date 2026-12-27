const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "aliceUser01";
const BOB_UID = "bobUser02";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validShortPayload(authorId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    authorId,
    authorHandle: "dhaka_creator",
    authorDisplayName: "Dhaka Creator",
    caption: "Sunset ride in Dhaka #bd6shorts",
    hashtags: ["bd6shorts", "dhaka"],
    audioTitle: "Original Audio",
    visibility: "public",
    storageMode: "DEVICE_LOCAL",
    fileSizeBytes: 15 * 1024 * 1024, // 15 MB
    durationMs: 18500,
    mimeType: "video/mp4",
    deviceId: "dev_abc123",
    localFileName: "short_001.mp4",
    likesCount: 0,
    commentsCount: 0,
    bookmarksCount: 0,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("shorts").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("shorts").doc("s1").set(validShortPayload(ALICE_UID)));
});

test("Private user account isolates PII from other users", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      handle: "alice_bd6",
      bio: "Short creator",
      deviceCount: 1,
      totalShorts: 0,
      localStorageBytes: 0,
      serverQuotaGb: 20,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or update Alice's private doc
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ bio: "Hacked", updatedAt: new Date(Date.now() - 1000) }));

  // Alice can update her LAN server URL and quota
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      lanServerUrl: "http://192.168.1.50:8080",
      serverQuotaGb: 20,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field shadow update rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authorized devices are strictly owner-scoped", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("devices").doc("dev_01").set({
      userId: ALICE_UID,
      deviceId: "dev_01",
      deviceName: "Pixel 9",
      manufacturer: "Google",
      model: "Pixel 9",
      androidVersion: "15",
      status: "AUTHORIZED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("devices").doc("dev_01").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("devices").get());
});

test("Shorts enforce 100 MB max size and DEVICE_LOCAL storageMode", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Valid 100 MB exact boundary succeeds
  await assertSucceeds(
    alice.collection("shorts").doc("short_ok").set(validShortPayload(ALICE_UID, { fileSizeBytes: 104857600 }))
  );

  // 100 MB + 1 byte rejected!
  await assertFails(
    alice.collection("shorts").doc("short_big").set(validShortPayload(ALICE_UID, { fileSizeBytes: 104857601 }))
  );

  // Non-local server storage mode rejected!
  await assertFails(
    alice.collection("shorts").doc("short_cloud").set(validShortPayload(ALICE_UID, { storageMode: "CLOUD_SERVER" }))
  );

  // @DocumentId `id` field rejected
  await assertFails(
    alice.collection("shorts").doc("short_id").set(validShortPayload(ALICE_UID, { id: "short_id" }))
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("shorts").doc("short_future").set(validShortPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );
});

test("Shorts feed queries align with rules; +/-1 social counters & comments enforced", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("shorts").doc("s1").set(validShortPayload(ALICE_UID)));

  // Public filtered query succeeds; unfiltered fails
  await assertSucceeds(bob.collection("shorts").where("visibility", "==", "public").get());
  await assertFails(bob.collection("shorts").get());

  // Bob can increment likesCount by +1, NOT by +100
  await assertSucceeds(
    bob.collection("shorts").doc("s1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bob.collection("shorts").doc("s1").update({
      likesCount: 101,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot edit Alice's caption or delete her short
  await assertFails(
    bob.collection("shorts").doc("s1").update({
      caption: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bob.collection("shorts").doc("s1").delete());

  // Bob can comment and query public comments
  await assertSucceeds(
    bob.collection("shorts").doc("s1").collection("comments").doc("c1").set({
      shortId: "s1",
      authorId: BOB_UID,
      authorHandle: "bob_bd6",
      authorDisplayName: "Bob",
      text: "Awesome short!",
      visibility: "public",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bob.collection("shorts").doc("s1").collection("comments").where("visibility", "==", "public").get()
  );
});

test("Admin RBAC: verified root admin succeeds; unverified spoofed email & regular users denied", async () => {
  const ROOT_ADMIN_UID = "rootAdmin01";
  const SPOOF_UID = "spoofUser01";
  const now = new Date(Date.now() - 2000);

  const rootAdmin = testEnv.authenticatedContext(ROOT_ADMIN_UID, {
    email: "sd0614814@gmail.com",
    email_verified: true,
  }).firestore();

  const spoofAdmin = testEnv.authenticatedContext(SPOOF_UID, {
    email: "sd0614814@gmail.com",
    email_verified: false,
  }).firestore();

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Alice creates a private short
  await assertSucceeds(alice.collection("shorts").doc("priv1").set(validShortPayload(ALICE_UID, { visibility: "private" })));

  // Spoofed email (email_verified: false) MUST fail all admin actions
  await assertFails(spoofAdmin.collection("shorts").get());
  await assertFails(spoofAdmin.collection("shorts").doc("priv1").delete());
  await assertFails(
    spoofAdmin.collection("admins").doc(SPOOF_UID).set({
      userId: SPOOF_UID,
      email: "sd0614814@gmail.com",
      role: "ADMIN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user cannot self-promote to admin
  await assertFails(
    alice.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      role: "ADMIN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verified root admin can list all shorts, delete moderation target, and grant admin role
  await assertSucceeds(rootAdmin.collection("shorts").get());
  await assertSucceeds(rootAdmin.collection("shorts").doc("priv1").delete());
  await assertSucceeds(
    rootAdmin.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      role: "ADMIN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(alice.collection("admins").doc(ALICE_UID).get());
  await assertSucceeds(rootAdmin.collection("admins").get());
});

