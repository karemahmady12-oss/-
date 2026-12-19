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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any user-scoped collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("newsSources")
      .doc("src_1")
      .set({
        userId: ALICE_UID,
        name: "BBC Persian",
        feedUrl: "https://feeds.bbci.co.uk/persian/rss.xml",
        language: "fa",
        enabled: true,
        attributionPolicy: "Summary with link",
        defaultCategoryId: "politics",
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("Owner can create, update, list, and delete bookmark; rejects extra id and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const bookmarkRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("bookmarks")
    .doc("bm_123");

  await assertSucceeds(
    bookmarkRef.set({
      userId: ALICE_UID,
      articleKey: "abc123",
      title: "Sample Verified Headline",
      summaryDari: "خلاصه خبری آزمایشی",
      summaryPashto: "د خبر لنډیز",
      sourceUrl: "https://example.org/news/1",
      publisher: "Pajhwok",
      categoryId: "politics",
      publishedAtEpoch: 1700000000000,
      reliabilityTag: "VERIFIED",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );

  await assertSucceeds(
    bookmarkRef.update({
      summaryDari: "خلاصه به‌روزشده",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt rejection
  await assertFails(
    bookmarkRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field rejection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookmarks")
      .doc("bm_ghost")
      .set({
        id: "bm_ghost",
        userId: ALICE_UID,
        articleKey: "abc999",
        title: "Headline",
        summaryDari: "",
        summaryPashto: "",
        sourceUrl: "https://example.org/news/2",
        publisher: "TOLOnews",
        categoryId: "economy",
        publishedAtEpoch: 1700000000000,
        reliabilityTag: "VERIFIED",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Future timestamp rejection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookmarks")
      .doc("bm_future")
      .set({
        userId: ALICE_UID,
        articleKey: "abc888",
        title: "Headline",
        summaryDari: "",
        summaryPashto: "",
        sourceUrl: "https://example.org/news/3",
        publisher: "TOLOnews",
        categoryId: "economy",
        publishedAtEpoch: 1700000000000,
        reliabilityTag: "VERIFIED",
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Cross-user isolation
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookmarks")
      .doc("bm_123")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookmarks")
      .doc("bm_123")
      .delete()
  );

  await assertSucceeds(bookmarkRef.delete());
});

test("Owner can manage newsSources, categories, editorialOverrides, and append-only updateLogs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const srcRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("newsSources")
    .doc("src_pajhwok");
  await assertSucceeds(
    srcRef.set({
      userId: ALICE_UID,
      name: "Pajhwok Afghan News",
      feedUrl: "https://pajhwok.com/feed/",
      language: "en",
      enabled: true,
      attributionPolicy: "Summary + direct link",
      defaultCategoryId: "politics",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    srcRef.update({ enabled: false, updatedAt: new Date(Date.now() - 1000) })
  );

  const catRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("categories")
    .doc("cat_politics");
  await assertSucceeds(
    catRef.set({
      userId: ALICE_UID,
      slug: "politics",
      labelDari: "سیاست افغانستان",
      labelPashto: "د افغانستان سیاست",
      labelEnglish: "Afghanistan Politics",
      enabled: true,
      sortOrder: 1,
      createdAt: past,
      updatedAt: past,
    })
  );

  const ovRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("editorialOverrides")
    .doc("ov_1");
  await assertSucceeds(
    ovRef.set({
      userId: ALICE_UID,
      articleKey: "key_1",
      approvalStatus: "APPROVED",
      translationReviewed: true,
      imageAttributionVerified: true,
      reliabilityTag: "VERIFIED",
      editorialNote: "Checked against source URL.",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    ovRef.update({
      approvalStatus: "INVALID_STATE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const logRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("updateLogs")
    .doc("log_1");
  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      status: "SUCCESS",
      fetchedCount: 14,
      newArticlesCount: 10,
      duplicatesSkipped: 4,
      sourcesChecked: 4,
      message: "Sync completed",
      createdAt: past,
    })
  );
  // Logs are immutable (cannot update)
  await assertFails(logRef.update({ status: "FAILED" }));
});
