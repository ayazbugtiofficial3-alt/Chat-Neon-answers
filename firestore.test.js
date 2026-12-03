const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = "demo-no-project";
const ALICE_UID = "alice_neon_123";
const BOB_UID = "bob_neon_456";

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

test("Unauthenticated user: cannot read or write user data or conversations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Hacked",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: can create user profile, conversation, and messages", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // 1. User profile create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Neon",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Conversation create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Explaining Quantum Computing",
      messageCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Message create (user message)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      conversationId: "conv_1",
      sender: "user",
      text: "Can you explain qubits?",
      messageType: "text",
      createdAt: now,
    })
  );

  // 4. Message create (model response)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").doc("msg_2").set({
      conversationId: "conv_1",
      sender: "model",
      text: "A qubit is the basic unit of quantum information...",
      messageType: "text",
      isLiked: false,
      isDisliked: false,
      createdAt: now,
    })
  );

  // 5. Music generation message create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").doc("msg_3").set({
      conversationId: "conv_1",
      sender: "model",
      text: "Generated music: Synthwave neon beat",
      messageType: "music_generation",
      imageUrl: "file:///data/user/0/music.wav",
      createdAt: now,
    })
  );
});

test("Authenticated user: cannot access another user's conversations or messages", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("conversations").doc("bob_conv").set({
      userId: BOB_UID,
      title: "Bob Secret Chat",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("conversations").doc("bob_conv").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("conversations").doc("bob_conv").update({
      title: "Alice Tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Partial update: conversation title update succeeds, immutable field change fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Draft Chat",
      messageCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update title & updatedAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").update({
      title: "Finalized Chat",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Tampering with createdAt fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Voice preferences: owner can save/update valid voice; cross-user and invalid voice fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Create valid voice preference for Alice
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("voice").set({
      userId: ALICE_UID,
      selectedVoiceId: "deep_male_voice",
      autoSpeakResponses: true,
      voiceIdentityConsent: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update voice preference for Alice
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("voice").update({
      selectedVoiceId: "casual_voice",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read or overwrite Alice's voice preference
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("voice").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("voice").update({
      selectedVoiceId: "male_voice",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid voice ID rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("voice").update({
      selectedVoiceId: "robot_voice_invalid",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Profile editing and Theme Color preferences: owner CRUD succeeds; cross-user and invalid colors fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 5000);

  // Create & update Alice's profile with Firebase Storage photo URL
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Neon",
      email: "alice@example.com",
      photoUrl: "https://firebasestorage.googleapis.com/v0/b/bucket/o/avatar.jpg",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      photoUrl: "https://firebasestorage.googleapis.com/v0/b/bucket/o/avatar2.jpg",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Bob cannot overwrite Alice's profile
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Create theme preference for Alice
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("theme").set({
      userId: ALICE_UID,
      sendButtonColor: "blue",
      plusButtonColor: "purple",
      googleSignInButtonColor: "green",
      signOutButtonColor: "black",
      playAudioButtonColor: "pink",
      mainActionButtonsColor: "white",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update on theme preference succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("theme").update({
      sendButtonColor: "pink",
      signOutButtonColor: "blue",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unauthenticated or Bob access fails
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("preferences").doc("theme").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("theme").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("theme").update({
      sendButtonColor: "green",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Partial update including new colors and chatBubbleColor succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("theme").update({
      sendButtonColor: "orange",
      chatBubbleColor: "crimson",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid color choice rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("theme").update({
      sendButtonColor: "invalid_neon_color",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});


