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

test("Unauthenticated users cannot read or write any user collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(db.doc(`users/${ALICE_UID}/profile/settings`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/measurements`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}/completedDays/w1_d0`).set({
      userId: ALICE_UID,
      weekNumber: 1,
      dayIndex: 0,
      completedAt: now,
    })
  );
});

test("Owner can create, update, and read profile settings while cross-user and invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/profile/settings`).set({
      userId: ALICE_UID,
      language: "KY",
      themeMode: "SYSTEM",
      soundEnabled: true,
      vibrationEnabled: true,
      readerFontSizeSp: 16,
      readerTheme: "LIGHT",
      readerUseSerif: true,
      readerLineSpacing: "COMFORT",
      lastReadChapterId: "intro",
      disclaimerAccepted: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/profile/settings`).update({
      language: "RU",
      updatedAt: updated,
    })
  );

  // Invalid language enum rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profile/settings`).update({
      language: "EN",
      updatedAt: updated,
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profile/settings`).update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Extra ghost field rejected on create
  await assertFails(
    aliceDb.doc(`users/${BOB_UID}/profile/settings`).set({
      userId: BOB_UID,
      language: "UZ",
      themeMode: "DARK",
      soundEnabled: true,
      vibrationEnabled: false,
      readerFontSizeSp: 16,
      readerTheme: "DARK",
      readerUseSerif: true,
      readerLineSpacing: "WIDE",
      lastReadChapterId: "intro",
      disclaimerAccepted: true,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read/write rejected
  await assertFails(bobDb.doc(`users/${ALICE_UID}/profile/settings`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/profile/settings`).update({ language: "UZ", updatedAt: updated })
  );
});

test("Owner can manage completedDays, measurements, bookmarks, and readingProgress", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const future = new Date(Date.now() + 60000);

  // Completed days
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/completedDays/w1_d0`).set({
      userId: ALICE_UID,
      weekNumber: 1,
      dayIndex: 0,
      completedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/completedDays`).get());
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/completedDays/w9_d0`).set({
      userId: ALICE_UID,
      weekNumber: 9,
      dayIndex: 0,
      completedAt: now,
    })
  );

  // Measurements (without @DocumentId 'id' field)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/measurements/m_1`).set({
      userId: ALICE_UID,
      lengthCm: 15.2,
      girthCm: 12.1,
      note: "Morning check",
      createdAt: now,
    })
  );
  // Optional note omitted
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/measurements/m_2`).set({
      userId: ALICE_UID,
      lengthCm: 15.4,
      girthCm: 12.2,
      createdAt: now,
    })
  );
  // Future timestamp rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/measurements/m_bad`).set({
      userId: ALICE_UID,
      lengthCm: 15.4,
      girthCm: 12.2,
      createdAt: future,
    })
  );
  // Cross-user access denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/measurements`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/measurements/m_1`).delete());

  // Bookmarks
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/bookmarks/ch1`).set({
      userId: ALICE_UID,
      savedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/bookmarks`).get());

  // Reading progress
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/readingProgress/ch1`).set({
      userId: ALICE_UID,
      lastBlockIndex: 14,
      totalBlocks: 80,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/readingProgress/ch1`).update({
      lastBlockIndex: 25,
      totalBlocks: 80,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/readingProgress/ch1`).get());
});

test("Only verified admin abdullaisaevv123@gmail.com can manage sharedBooks while signed-in users can read public entries", async () => {
  const adminUid = "admin_uid_1";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "abdullaisaevv123@gmail.com",
    email_verified: true,
  }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: "abdullaisaevv123@gmail.com",
    email_verified: false,
  }).firestore();
  const userDb = testEnv.authenticatedContext(BOB_UID, {
    email: "user@example.com",
    email_verified: true,
  }).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  // Admin can create a valid shared PDF entry
  await assertSucceeds(
    adminDb.doc("sharedBooks/book_1").set({
      ownerId: adminUid,
      title: "Main Guide PDF",
      pdfUrl: "https://example.com/guide.pdf",
      description: "Official guide",
      publicBook: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unverified spoofed admin email cannot write
  await assertFails(
    spoofAdminDb.doc("sharedBooks/book_spoof").set({
      ownerId: "spoof_uid",
      title: "Spoof",
      pdfUrl: "https://example.com/spoof.pdf",
      publicBook: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular signed-in user can read/list public books, cannot write or delete
  await assertSucceeds(userDb.collection("sharedBooks").where("publicBook", "==", true).get());
  await assertSucceeds(userDb.doc("sharedBooks/book_1").get());
  await assertFails(userDb.doc("sharedBooks/book_1").delete());
  await assertFails(
    userDb.doc("sharedBooks/book_user").set({
      ownerId: BOB_UID,
      title: "Unauthorized",
      pdfUrl: "https://example.com/no.pdf",
      publicBook: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unauthenticated cannot read or list
  await assertFails(anonDb.collection("sharedBooks").where("publicBook", "==", true).get());

  // Non-HTTPS URL rejected even for admin
  await assertFails(
    adminDb.doc("sharedBooks/book_http").set({
      ownerId: adminUid,
      title: "Insecure Link",
      pdfUrl: "http://example.com/insecure.pdf",
      publicBook: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can update and delete
  await assertSucceeds(
    adminDb.doc("sharedBooks/book_1").update({
      title: "Updated Guide PDF",
      updatedAt: now,
    })
  );
  await assertSucceeds(adminDb.doc("sharedBooks/book_1").delete());
});

test("Paid trainings protect content behind admin-granted enrollments and valid order flow", async () => {
  const adminUid = "admin_uid_1";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "abdullaisaevv123@gmail.com",
    email_verified: true,
  }).firestore();
  const userDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Admin creates training catalog entry and protected content
  await assertSucceeds(
    adminDb.doc("trainings/tr_1").set({
      ownerId: adminUid,
      title: "Premium Course",
      subtitle: "4 weeks",
      description: "Full step-by-step course",
      priceSom: 1500,
      lessonCount: 8,
      durationText: "4 weeks",
      paymentInfo: "MBank +996...",
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.doc("trainingContents/tr_1").set({
      trainingId: "tr_1",
      ownerId: adminUid,
      lessonText: "Secret paid lesson content",
      contentUrl: "https://example.com/lesson",
      updatedAt: now,
    })
  );

  // Regular user can list published trainings, CANNOT read protected content yet
  await assertSucceeds(userDb.collection("trainings").where("published", "==", true).get());
  await assertFails(userDb.doc("trainingContents/tr_1").get());
  await assertFails(
    userDb.doc(`enrollments/tr_1_${BOB_UID}`).set({
      trainingId: "tr_1",
      userId: BOB_UID,
      grantedBy: BOB_UID,
      grantedAt: now,
    })
  );

  // User submits PENDING purchase request
  await assertSucceeds(
    userDb.doc(`trainingOrders/tr_1_${BOB_UID}`).set({
      trainingId: "tr_1",
      trainingTitle: "Premium Course",
      userId: BOB_UID,
      userEmail: "bob@example.com",
      priceSom: 1500,
      paymentNote: "Paid from *1234",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  // User cannot self-approve
  await assertFails(
    userDb.doc(`trainingOrders/tr_1_${BOB_UID}`).update({
      status: "APPROVED",
      updatedAt: now,
    })
  );

  // Admin approves order and grants enrollment -> user can now read protected content
  await assertSucceeds(
    adminDb.doc(`trainingOrders/tr_1_${BOB_UID}`).update({
      status: "APPROVED",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.doc(`enrollments/tr_1_${BOB_UID}`).set({
      trainingId: "tr_1",
      userId: BOB_UID,
      userEmail: "bob@example.com",
      grantedBy: adminUid,
      grantedAt: now,
    })
  );
  await assertSucceeds(userDb.doc("trainingContents/tr_1").get());
});

