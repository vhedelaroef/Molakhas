const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCLOUD_PROJECT || process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    uid,
    displayName: "Alice",
    email: "alice@example.com",
    photoUrl: "https://example.com/photo.png",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSummary(ts) {
  return {
    documentTitle: "Clean Architecture Guide",
    formatLabel: "PDF",
    scopeLabel: "All Pages",
    styleName: "BULLET_POINTS",
    lengthName: "MEDIUM",
    customInstructions: "",
    providerLabel: "Built-in Gemini",
    modelName: "gemini-3.5-flash-lite",
    markdownContent: "# Summary\n- Key takeaway [1].",
    sourceWords: 1200,
    chunksProcessed: 2,
    usedMapReduce: false,
    createdAtMillis: 1734768000000,
    sourceContext: "Sample source excerpt",
    favorite: false,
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

test("Unauthenticated users cannot read or write profiles or summaries", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("summaries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("summaries").doc("s1").set(validSummary(ts)));
});

test("Owner can create, update, list, and delete their profile and summaries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const summaryRef = aliceDb.collection("users").doc(ALICE_UID).collection("summaries").doc("sum_1");
  await assertSucceeds(summaryRef.set(validSummary(created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("summaries").get());

  await assertSucceeds(
    summaryRef.update({
      favorite: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(summaryRef.delete());
});

test("Rejects cross-user access, extra @DocumentId field, immutable mutations, and invalid bounds", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(validProfile(BOB_UID, ts));
    await ctx.firestore().collection("users").doc(BOB_UID).collection("summaries").doc("bob_s1").set(validSummary(ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Cross-user isolation
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("summaries").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("summaries").doc("bob_s1").update({
      favorite: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Disallow listing top-level users collection
  await assertFails(aliceDb.collection("users").get());

  // Reject extra `id` field inside body (mirrors @DocumentId exclusion)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("summaries").doc("bad_id").set({
      ...validSummary(ts),
      id: "bad_id",
    })
  );

  // Reject empty documentTitle
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("summaries").doc("bad_title").set({
      ...validSummary(ts),
      documentTitle: "",
    })
  );

  // Reject future timestamp clock tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("summaries").doc("future_ts").set(
      validSummary(new Date(Date.now() + 120000))
    )
  );

  // Create valid summary then verify immutable createdAtMillis cannot be altered
  const validRef = aliceDb.collection("users").doc(ALICE_UID).collection("summaries").doc("good_1");
  await assertSucceeds(validRef.set(validSummary(ts)));
  await assertFails(
    validRef.update({
      createdAtMillis: 999,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Enforces string length bounds accurately for multi-byte Arabic text", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // 145 Arabic chars = 290 UTF-8 bytes (<= 300 chars and <= 300 UTF-8 bytes) -> succeeds
  const validArabicTitle = "م".repeat(145);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("summaries").doc("ar_ok").set({
      ...validSummary(ts),
      documentTitle: validArabicTitle,
    })
  );

  // 301 Arabic chars > 300 ceiling -> fails
  const oversizedArabicTitle = "م".repeat(301);
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("summaries").doc("ar_too_long").set({
      ...validSummary(ts),
      documentTitle: oversizedArabicTitle,
    })
  );
});

