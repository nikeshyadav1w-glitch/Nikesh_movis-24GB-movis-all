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
const ALICE_EMAIL = "alice@example.com";
const BOB_UID = "bob_uid_456";
const BOB_EMAIL = "bob@example.com";
const ADMIN_UID = "admin_uid_789";
const ADMIN_EMAIL = "hsishdjsishd@gmail.com";
const QUOTA_24GB = 25769803776;

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("movies").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("categories").where("sortOrder", ">=", 0).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: ALICE_EMAIL,
      role: "USER",
      storageQuotaBytes: QUOTA_24GB,
      usedStorageBytes: 0,
      preferredLanguage: "en",
      uploadCount: 0,
      downloadCount: 0,
      suspended: false,
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

test("User profile: owner can create 24GB profile; cannot self-assign ADMIN or inflate quota; PII isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: BOB_EMAIL, email_verified: true }).firestore();
  const created = nowPast(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: ALICE_EMAIL,
      role: "USER",
      storageQuotaBytes: QUOTA_24GB,
      usedStorageBytes: 0,
      preferredLanguage: "en",
      uploadCount: 0,
      downloadCount: 0,
      suspended: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read Alice's PII profile or list users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Bob cannot self-escalate to ADMIN or set higher quota
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: BOB_EMAIL,
      role: "ADMIN",
      storageQuotaBytes: QUOTA_24GB,
      usedStorageBytes: 0,
      preferredLanguage: "en",
      uploadCount: 0,
      downloadCount: 0,
      suspended: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice cannot inflate her own storageQuotaBytes or change role
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      storageQuotaBytes: QUOTA_24GB * 2,
      updatedAt: nowPast(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: nowPast(1000),
    })
  );

  // Alice can switch preferred language to Hindi
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "hi",
      updatedAt: nowPast(1000),
    })
  );
});

test("Email spoofing with unverified admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(
    spoofDb.collection("categories").doc("cat_action").set({
      nameEn: "Action",
      nameHi: "एक्शन",
      sortOrder: 1,
      createdBy: "spoof_uid",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

test("Movies & Sharing: owner creates, shares privately/publicly, disables link, and queries align", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: BOB_EMAIL, email_verified: true }).firestore();
  const created = nowPast(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: ALICE_EMAIL,
      role: "USER",
      storageQuotaBytes: QUOTA_24GB,
      usedStorageBytes: 0,
      preferredLanguage: "en",
      uploadCount: 0,
      downloadCount: 0,
      suspended: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  const moviePayload = {
    ownerId: ALICE_UID,
    ownerName: "Alice",
    title: "Alpine Horizon",
    description: "4K nature documentary stored in 24GB vault.",
    category: "Documentary",
    videoUrl: "https://cdn.24gb.cloud/movies/alpine.mp4",
    storagePath: `users/${ALICE_UID}/movies/movie_1/alpine.mp4`,
    fileName: "alpine.mp4",
    mimeType: "video/mp4",
    resolutionLabel: "1080p Full HD",
    fileSizeBytes: 524288000,
    durationMs: 120000,
    shareToken: "tok_alpine_01",
    shareVisibility: "PRIVATE",
    authorizedViewerEmails: [BOB_EMAIL],
    viewCount: 0,
    downloadCount: 0,
    lastPositionMs: 0,
    status: "READY",
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(aliceDb.collection("movies").doc("movie_1").set(moviePayload));

  // Unfiltered query on movies fails
  await assertFails(bobDb.collection("movies").get());

  // Owner query succeeds
  await assertSucceeds(aliceDb.collection("movies").where("ownerId", "==", ALICE_UID).get());

  // Bob is in authorizedViewerEmails -> PRIVATE get and aligned query succeed
  await assertSucceeds(bobDb.collection("movies").doc("movie_1").get());
  await assertSucceeds(
    bobDb.collection("movies")
      .where("shareVisibility", "==", "PRIVATE")
      .where("status", "==", "READY")
      .where("authorizedViewerEmails", "array-contains", BOB_EMAIL)
      .get()
  );

  // Bob cannot edit Alice's movie title or inject ghost fields
  await assertFails(
    bobDb.collection("movies").doc("movie_1").update({
      title: "Hijacked",
      updatedAt: nowPast(1000),
    })
  );

  // Alice disables sharing link -> Bob loses read access immediately
  await assertSucceeds(
    aliceDb.collection("movies").doc("movie_1").update({
      shareVisibility: "DISABLED",
      updatedAt: nowPast(1000),
    })
  );
  await assertFails(bobDb.collection("movies").doc("movie_1").get());

  // Alice switches to PUBLIC -> Bob can watch and increment viewCount
  await assertSucceeds(
    aliceDb.collection("movies").doc("movie_1").update({
      shareVisibility: "PUBLIC",
      updatedAt: nowPast(500),
    })
  );
  await assertSucceeds(
    bobDb.collection("movies").doc("movie_1").update({
      viewCount: 1,
      updatedAt: nowPast(200),
    })
  );
});

test("Upload sessions: owner tracks resumable multipart progress; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: BOB_EMAIL, email_verified: true }).firestore();
  const created = nowPast(8000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("upload_sessions").doc("sess_1").set({
      userId: ALICE_UID,
      movieId: "movie_1",
      fileName: "big_film.mkv",
      title: "Big Film",
      category: "Cinema",
      mimeType: "video/x-matroska",
      totalBytes: 10485760,
      uploadedBytes: 2097152,
      chunkSizeBytes: 2097152,
      completedParts: 1,
      totalParts: 5,
      uploadState: "PAUSED",
      storagePath: `users/${ALICE_UID}/movies/movie_1/big_film.mkv`,
      deviceName: "Pixel 9",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("upload_sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("upload_sessions").get());
});

test("Admin can manage categories, increase user storage quota, and moderate copyright reports", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: BOB_EMAIL, email_verified: true }).firestore();
  const created = nowPast(10000);

  // Admin creates category
  await assertSucceeds(
    adminDb.collection("categories").doc("cat_scifi").set({
      nameEn: "Sci-Fi",
      nameHi: "विज्ञान कथा",
      sortOrder: 1,
      createdBy: ADMIN_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Regular user cannot create category
  await assertFails(
    aliceDb.collection("categories").doc("cat_hack").set({
      nameEn: "Hack",
      nameHi: "हैक",
      sortOrder: 2,
      createdBy: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice registers and uploads movie
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: ALICE_EMAIL,
      role: "USER",
      storageQuotaBytes: QUOTA_24GB,
      usedStorageBytes: 0,
      preferredLanguage: "en",
      uploadCount: 0,
      downloadCount: 0,
      suspended: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("movies").doc("movie_report_target").set({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      title: "Sample Film",
      description: "Test film",
      category: "Sci-Fi",
      videoUrl: "https://cdn.24gb.cloud/sample.mp4",
      storagePath: `users/${ALICE_UID}/movies/movie_report_target/sample.mp4`,
      fileName: "sample.mp4",
      mimeType: "video/mp4",
      resolutionLabel: "1080p Full HD",
      fileSizeBytes: 1000000,
      durationMs: 60000,
      shareToken: "tok_rep_01",
      shareVisibility: "PUBLIC",
      authorizedViewerEmails: [],
      viewCount: 0,
      downloadCount: 0,
      lastPositionMs: 0,
      status: "READY",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin increases Alice's storage quota to 48GB
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      storageQuotaBytes: QUOTA_24GB * 2,
      updatedAt: nowPast(1000),
    })
  );

  // Bob files copyright report
  await assertSucceeds(
    bobDb.collection("copyright_reports").doc("rep_1").set({
      movieId: "movie_report_target",
      movieTitle: "Sample Film",
      movieOwnerId: ALICE_UID,
      reporterId: BOB_UID,
      reporterEmail: BOB_EMAIL,
      reason: "COPYRIGHT_INFRINGEMENT",
      details: "I own the original copyright to this short film footage.",
      rightsHolderName: "Bob Studios",
      status: "OPEN",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin resolves report & marks movie REMOVED
  await assertSucceeds(
    adminDb.collection("copyright_reports").doc("rep_1").update({
      status: "REMOVED",
      resolutionNote: "Verified DMCA claim and removed video.",
      updatedAt: nowPast(500),
    })
  );
  await assertSucceeds(
    adminDb.collection("movies").doc("movie_report_target").update({
      status: "REMOVED",
      updatedAt: nowPast(500),
    })
  );
});
