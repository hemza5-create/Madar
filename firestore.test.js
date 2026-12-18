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

function validSubmissionPayload(uid, offsetMs = 5000) {
  const ts = new Date(Date.now() - offsetMs);
  return {
    userId: uid,
    authorName: "Layla Noor",
    location: "Cairo, Egypt",
    title: "Solar Microgrids in Historic Markets",
    summary: "How local communities power evening artisan stalls with clean solar storage.",
    fullStory: "Community makers across Cairo and Marrakesh are collaborating on modular clean energy stalls that preserve heritage architecture while lowering costs.",
    culturalInsight: "Bilingual stories double international engagement.",
    contentType: "VIDEO",
    topicCategory: "INNOVATION",
    templateKey: "tech_future",
    hashtags: ["#Madar", "#CleanTech", "#GlobalUnderstanding"],
    likesCount: 0,
    sharesCount: 0,
    durationSeconds: 75,
    readMinutes: 3,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user cannot read or write submissions or sync_status", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("submissions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("submissions").doc("sub_1").set(validSubmissionPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sync_status").doc("latest").get()
  );
});

test("Authenticated owner can create, list, partially update, and delete submission", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("submissions");

  await assertSucceeds(col.doc("sub_1").set(validSubmissionPayload(ALICE_UID)));
  await assertSucceeds(col.get());

  await assertSucceeds(
    col.doc("sub_1").update({
      title: "Updated Global Story Title",
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    col.doc("sub_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost "id" field matching @DocumentId exclusion
  await assertFails(
    col.doc("sub_2").set({
      ...validSubmissionPayload(ALICE_UID),
      id: "sub_2",
    })
  );

  // Reject shadow field injection
  await assertFails(
    col.doc("sub_3").set({
      ...validSubmissionPayload(ALICE_UID),
      isAdminVerified: true,
    })
  );

  // Reject future timestamp
  const future = new Date(Date.now() + 60000);
  await assertFails(
    col.doc("sub_4").set({
      ...validSubmissionPayload(ALICE_UID),
      createdAt: future,
      updatedAt: future,
    })
  );

  await assertSucceeds(col.doc("sub_1").delete());
});

test("Authenticated user cannot read, list, write, or delete another user's submissions", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore()
      .collection("users").doc(BOB_UID)
      .collection("submissions").doc("bob_sub")
      .set(validSubmissionPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobCol = aliceDb.collection("users").doc(BOB_UID).collection("submissions");

  await assertFails(bobCol.get());
  await assertFails(bobCol.doc("bob_sub").get());
  await assertFails(bobCol.doc("bob_sub").update({ title: "Hijacked" }));
  await assertFails(bobCol.doc("bob_sub").delete());
  await assertFails(bobCol.doc("injected").set(validSubmissionPayload(ALICE_UID)));
});

test("Validation rules reject invalid enum, blank title, oversized hashtags, or invalid ID", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("submissions");

  await assertFails(
    col.doc("bad_enum").set({
      ...validSubmissionPayload(ALICE_UID),
      contentType: "AUDIO_ONLY",
    })
  );

  await assertFails(
    col.doc("short_title").set({
      ...validSubmissionPayload(ALICE_UID),
      title: "Hi",
    })
  );

  await assertFails(
    col.doc("too_many_tags").set({
      ...validSubmissionPayload(ALICE_UID),
      hashtags: Array.from({ length: 11 }, (_, i) => `#tag${i}`),
    })
  );

  await assertFails(
    col.doc("invalid.id$chars").set(validSubmissionPayload(ALICE_UID))
  );
});

test("Background sync_status rules allow owner create/update and block cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sync_status").doc("latest").set({
      userId: ALICE_UID,
      source: "periodic_worker",
      status: "SUCCESS",
      syncedCount: 1,
      autoRefreshEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sync_status").doc("latest").update({
      source: "manual_refresh",
      syncedCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sync_status").doc("latest").get()
  );
});

test("UserProfile rules allow owner create/update/delete and block cross-user access or invalid length", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("main");
  const ts = new Date(Date.now() - 4000);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Layla Noor",
      bio: "Storyteller & creator",
      location: "Cairo",
      avatarPath: "/data/user/0/com.aistudio.madar.global/files/users/alice_123/avatar/avatar_1.jpg",
      avatarMimeType: "image/jpeg",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    profileRef.update({
      displayName: "Layla N.",
      avatarPath: null,
      avatarMimeType: null,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    profileRef.update({
      displayName: "A",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("profile").doc("main").get()
  );

  await assertSucceeds(profileRef.delete());
});
