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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauth.collection("users").get());
  await assertFails(unauth.collection("trip").doc("main").get());
  await assertFails(unauth.collection("messages").get());
  await assertFails(unauth.collection("reels").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      avatar: "🦊",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Users collection: owner create/update works; cross-user write and ghost fields fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      avatar: "🦊",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      name: "Alice Snow",
      avatar: "🐼",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Squad member can list profiles
  await assertSucceeds(bob.collection("users").get());

  // Cross-user update/delete must fail
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      name: "Hijacked",
      avatar: "🐸",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).delete());

  // Reject ghost field / @DocumentId 'id' / future timestamp / immutable createdAt change
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      name: "Bob",
      avatar: "🐶",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      name: "Bob",
      avatar: "🐶",
      email: "bob@example.com",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      name: "Bob",
      avatar: "🐶",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );
});

test("Trip config: only /trip/main can be read/updated with valid YYYY-MM-DD date", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("trip").doc("main").set({
      date: "2027-01-15",
      updatedBy: ALICE_UID,
      updatedAt: past,
    })
  );
  await assertSucceeds(bob.collection("trip").doc("main").get());
  await assertSucceeds(
    bob.collection("trip").doc("main").update({
      date: "2027-02-01",
      updatedBy: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List query, other doc IDs, delete, and invalid date must fail
  await assertFails(alice.collection("trip").get());
  await assertFails(
    alice.collection("trip").doc("other").set({
      date: "2027-02-01",
      updatedBy: ALICE_UID,
      updatedAt: past,
    })
  );
  await assertFails(
    alice.collection("trip").doc("main").update({
      date: "not-a-date",
      updatedBy: ALICE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(alice.collection("trip").doc("main").delete());
});

test("Messages: author creates/deletes; any squad member reacts; text tamper fails", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("messages").doc("msg_1").set({
      uid: ALICE_UID,
      name: "Alice",
      avatar: "🦊",
      text: "Who is packing cocoa?",
      reacts: {},
      createdAt: past,
    })
  );

  // Query matching repository orderBy('createdAt', 'asc')
  await assertSucceeds(bob.collection("messages").orderBy("createdAt", "asc").get());

  // Bob can add emoji reactions
  await assertSucceeds(
    bob.collection("messages").doc("msg_1").update({
      reacts: { "🔥": 1 },
    })
  );

  // Bob cannot edit text or delete Alice's message
  await assertFails(
    bob.collection("messages").doc("msg_1").update({
      text: "Tampered!",
    })
  );
  await assertFails(bob.collection("messages").doc("msg_1").delete());

  // Alice can delete her own message
  await assertSucceeds(alice.collection("messages").doc("msg_1").delete());
});

test("Reels: valid HTTPS create, list ordered desc, immutable update, owner-only delete", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("reels").doc("reel_1").set({
      uid: ALICE_UID,
      title: "Snow cabin vibes",
      link: "https://www.instagram.com/reel/abc123",
      by: "Alice",
      avatar: "🦊",
      createdAt: past,
    })
  );

  await assertSucceeds(bob.collection("reels").orderBy("createdAt", "desc").get());

  // Invalid URL scheme fails
  await assertFails(
    alice.collection("reels").doc("reel_2").set({
      uid: ALICE_UID,
      title: "Bad link",
      link: "javascript:alert(1)",
      by: "Alice",
      avatar: "🦊",
      createdAt: past,
    })
  );

  // Updates are disabled; Bob cannot delete Alice's reel
  await assertFails(alice.collection("reels").doc("reel_1").update({ title: "New" }));
  await assertFails(bob.collection("reels").doc("reel_1").delete());
  await assertSucceeds(alice.collection("reels").doc("reel_1").delete());
});
