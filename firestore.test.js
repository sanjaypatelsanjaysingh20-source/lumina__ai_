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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated users cannot read or write any user data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 5000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      modelMode: "balanced",
      webSearchEnabled: false,
      cloudSyncEnabled: true,
      saveHistoryEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create, update, and read profile; cross-user access and shadow fields denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      bio: "Testing Lumina",
      modelMode: "balanced",
      webSearchEnabled: true,
      cloudSyncEnabled: true,
      saveHistoryEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      modelMode: "fast",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Bob", updatedAt: new Date(Date.now() - 500) }));

  // Shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner can manage sessions and messages; invalid IDs, roles, and ID fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const sessionRef = aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("session-1");

  await assertSucceeds(
    sessionRef.set({
      userId: ALICE_UID,
      title: "Hello Lumina",
      personaId: "assistant",
      preview: "Hi there!",
      messageCount: 1,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Empty/filtered subcollection list allowed only for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").get());

  // Document with forbidden `id` field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("session-2").set({
      id: "session-2",
      userId: ALICE_UID,
      title: "Bad ID",
      personaId: "assistant",
      preview: "",
      messageCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid message with grounded sources
  await assertSucceeds(
    sessionRef.collection("messages").doc("msg-1").set({
      userId: ALICE_UID,
      sessionId: "session-1",
      role: "assistant",
      text: "Hello from Lumina!",
      hasAttachment: false,
      sourceTitles: ["Example Source"],
      sourceUrls: ["https://example.com"],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Mismatched sessionId rejected
  await assertFails(
    sessionRef.collection("messages").doc("msg-2").set({
      userId: ALICE_UID,
      sessionId: "other-session",
      role: "user",
      text: "Spoof",
      hasAttachment: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Invalid role rejected
  await assertFails(
    sessionRef.collection("messages").doc("msg-3").set({
      userId: ALICE_UID,
      sessionId: "session-1",
      role: "system",
      text: "Inject",
      hasAttachment: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid video attachment with owner-scoped Storage media path
  await assertSucceeds(
    sessionRef.collection("messages").doc("msg-video").set({
      userId: ALICE_UID,
      sessionId: "session-1",
      role: "user",
      text: "Analyze this clip",
      hasAttachment: true,
      attachmentType: "video",
      mediaStoragePath: `users/${ALICE_UID}/media/session-1/msg-video.mp4`,
      mediaMimeType: "video/mp4",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid update adding mediaStoragePath after upload
  await assertSucceeds(
    sessionRef.collection("messages").doc("msg-video").update({
      mediaStoragePath: `users/${ALICE_UID}/media/session-1/msg-video.mov`,
      mediaMimeType: "video/quicktime",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Spoofing another user's Storage media path rejected
  await assertFails(
    sessionRef.collection("messages").doc("msg-spoof-media").set({
      userId: ALICE_UID,
      sessionId: "session-1",
      role: "user",
      text: "Stolen media",
      hasAttachment: true,
      attachmentType: "image",
      mediaStoragePath: `users/${BOB_UID}/media/session-1/secret.jpg`,
      mediaMimeType: "image/jpeg",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Non-media MIME type rejected
  await assertFails(
    sessionRef.collection("messages").doc("msg-bad-mime").set({
      userId: ALICE_UID,
      sessionId: "session-1",
      role: "user",
      text: "Bad mime",
      hasAttachment: true,
      attachmentType: "image",
      mediaStoragePath: `users/${ALICE_UID}/media/session-1/msg-bad-mime.apk`,
      mediaMimeType: "application/vnd.android.package-archive",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Shared chats enforce capability-token get access, deny listing, and restrict revoke to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 5000);
  const validToken = "a1b2c3d4-e5f6-4789-abcd-ef0123456789";

  // Owner creates valid shared chat
  await assertSucceeds(
    aliceDb.collection("shared_chats").doc(validToken).set({
      shareId: validToken,
      ownerUid: ALICE_UID,
      ownerName: "Alice",
      title: "Deep Research Notes",
      personaLabel: "Researcher",
      messagesJson: JSON.stringify([{ role: "user", text: "Explain quantum tunneling" }]),
      messageCount: 1,
      isActive: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Authenticated recipient with exact token can read active snapshot
  await assertSucceeds(bobDb.collection("shared_chats").doc(validToken).get());

  // Unauthenticated reads and collection listing are denied
  await assertFails(unauthDb.collection("shared_chats").doc(validToken).get());
  await assertFails(bobDb.collection("shared_chats").get());
  await assertFails(aliceDb.collection("shared_chats").get());

  // Non-owner cannot revoke or tamper with share link
  await assertFails(
    bobDb.collection("shared_chats").doc(validToken).update({
      isActive: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can revoke, after which non-owner read is denied
  await assertSucceeds(
    aliceDb.collection("shared_chats").doc(validToken).update({
      isActive: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("shared_chats").doc(validToken).get());
  await assertSucceeds(aliceDb.collection("shared_chats").doc(validToken).get());
});

