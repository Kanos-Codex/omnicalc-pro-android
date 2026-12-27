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

test("Unauthenticated user: cannot read user profile or calculations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("calculations").get()
  );
});

test("Authenticated user: can create and read own profile with valid schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Math",
      totalCalculations: 10,
      scientificCount: 4,
      conversionCount: 3,
      voiceCommandCount: 3,
      streakDays: 2,
      isProSubscriber: false,
      subscriptionTier: "free",
      languageCode: "en",
      darkMode: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
});

test("Authenticated user: cannot read or write another user's profile", async () => {
  const now = new Date();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      totalCalculations: 1,
      scientificCount: 0,
      conversionCount: 0,
      voiceCommandCount: 0,
      streakDays: 1,
      isProSubscriber: false,
      subscriptionTier: "free",
      languageCode: "en",
      darkMode: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
});

test("Authenticated user: rejects shadow update with ghost field on profile", async () => {
  const now = new Date();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      totalCalculations: 1,
      scientificCount: 0,
      conversionCount: 0,
      voiceCommandCount: 0,
      streakDays: 1,
      isProSubscriber: false,
      subscriptionTier: "free",
      languageCode: "en",
      darkMode: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(),
    })
  );
});

test("Authenticated user: can create, query, and update own calculations", async () => {
  const now = new Date();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const calcRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("calculations")
    .doc("calc_1");

  await assertSucceeds(
    calcRef.set({
      userId: ALICE_UID,
      expression: "sin(45) + 10",
      result: "10.70710678",
      category: "scientific",
      isFavorite: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("calculations")
      .where("userId", "==", ALICE_UID)
      .get()
  );

  await assertSucceeds(
    calcRef.update({
      isFavorite: true,
      updatedAt: new Date(),
    })
  );
});

test("Authenticated user: cannot read or query another user's calculations", async () => {
  const now = new Date();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("calculations")
      .doc("bob_calc")
      .set({
        userId: BOB_UID,
        expression: "2 + 2",
        result: "4",
        category: "standard",
        isFavorite: false,
        createdAt: now,
        updatedAt: now,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("calculations")
      .doc("bob_calc")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("calculations")
      .where("userId", "==", BOB_UID)
      .get()
  );
});
