const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_donor_123";
const BOB_UID = "bob_company_456";
const ADMIN_UID = "rohith_admin_789";
const ADMIN_EMAIL = "rohithchand1509@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("donations").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("expenses").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("plantations").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("donations").doc("don_unauth").set({
      donorId: ALICE_UID,
      donorDisplayName: "Anon",
      donorType: "INDIVIDUAL",
      amountRupees: 500,
      treesFunded: 3,
      paymentMethod: "UPI",
      transactionId: "TXN_UNAUTH_01",
      campaignTitle: "General Fund",
      visibility: "PUBLIC",
      createdAt: pastDate(),
    })
  );
});

test("User profile: owner create & update succeed; cross-user PII access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Green",
      accountType: "INDIVIDUAL",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner updates to COMPANY profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountType: "COMPANY",
      companyName: "Alice Eco Works",
      csrRegNumber: "CSR-9921",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write denied (PII isolation)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Admin security: verified admin email succeeds; spoofed unverified email & regular user denied", async () => {
  const regularDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Regular user and spoofed unverified email cannot write admins or plantations
  await assertFails(
    regularDb.collection("admins").doc(ALICE_UID).set({
      uid: ALICE_UID,
      label: "Self Admin",
      grantedBy: ALICE_UID,
      createdAt: pastDate(),
    })
  );
  await assertFails(
    spoofedAdminDb.collection("plantations").doc("drive_spoof").set({
      adminId: "spoof_uid",
      adminName: "Spoofer",
      driveTitle: "Spoof Drive",
      speciesName: "Neem",
      siteLocation: "Plot A",
      saplingsCount: 100,
      treesPlantedCount: 0,
      status: "SAPLINGS_PURCHASED",
      saplingPhotoData: "drawable:img_sapling_nursery",
      totalAllocatedRupees: 0,
      verificationCount: 0,
      visibility: "PUBLIC",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Real verified admin succeeds
  await assertSucceeds(
    realAdminDb.collection("admins").doc("field_officer_1").set({
      uid: "field_officer_1",
      label: "Lead Forester",
      grantedBy: ADMIN_UID,
      createdAt: pastDate(),
    })
  );
});

test("Donations: individual and company donations succeed, shadow/future/mutation fail, queries align", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Individual donation
  await assertSucceeds(
    aliceDb.collection("donations").doc("don_alice_1").set({
      donorId: ALICE_UID,
      donorDisplayName: "Alice Green",
      donorType: "INDIVIDUAL",
      amountRupees: 1500,
      treesFunded: 10,
      paymentMethod: "UPI",
      transactionId: "UPI-2026-88412",
      campaignTitle: "Western Ghats Watershed",
      note: "For cleaner air",
      visibility: "PUBLIC",
      createdAt: pastDate(),
    })
  );

  // Company CSR donation
  await assertSucceeds(
    bobDb.collection("donations").doc("don_bob_csr").set({
      donorId: BOB_UID,
      donorDisplayName: "Verdant Tech Pvt Ltd",
      donorType: "COMPANY",
      companyName: "Verdant Tech Pvt Ltd",
      amountRupees: 75000,
      treesFunded: 500,
      paymentMethod: "CORPORATE_CSR",
      transactionId: "CSR-NEFT-90421",
      campaignTitle: "Urban Miyawaki Belt",
      visibility: "PUBLIC",
      createdAt: pastDate(),
    })
  );

  // Shadow field `id` rejected
  await assertFails(
    aliceDb.collection("donations").doc("don_shadow").set({
      id: "don_shadow",
      donorId: ALICE_UID,
      donorDisplayName: "Alice",
      donorType: "INDIVIDUAL",
      amountRupees: 500,
      treesFunded: 3,
      paymentMethod: "UPI",
      transactionId: "UPI-2026-99911",
      campaignTitle: "General Fund",
      visibility: "PUBLIC",
      createdAt: pastDate(),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("donations").doc("don_future").set({
      donorId: ALICE_UID,
      donorDisplayName: "Alice",
      donorType: "INDIVIDUAL",
      amountRupees: 500,
      treesFunded: 3,
      paymentMethod: "UPI",
      transactionId: "UPI-2026-99912",
      campaignTitle: "General Fund",
      visibility: "PUBLIC",
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Immutable ledger: update and delete rejected
  await assertFails(aliceDb.collection("donations").doc("don_alice_1").update({ amountRupees: 99999 }));
  await assertFails(aliceDb.collection("donations").doc("don_alice_1").delete());

  // Aligned filtered queries succeed; unfiltered list query fails
  await assertSucceeds(aliceDb.collection("donations").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(aliceDb.collection("donations").where("donorId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("donations").get());
});

test("Plantations, QR-verified Expenses & Donor Photo Verifications enforce all audit rules", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(15000);

  // Non-admin cannot create plantation
  await assertFails(
    aliceDb.collection("plantations").doc("drive_1").set({
      adminId: ALICE_UID,
      adminName: "Alice",
      driveTitle: "Unauthorized Drive",
      speciesName: "Banyan",
      siteLocation: "Hilltop",
      saplingsCount: 50,
      treesPlantedCount: 0,
      status: "SAPLINGS_PURCHASED",
      saplingPhotoData: "drawable:img_sapling_nursery",
      totalAllocatedRupees: 0,
      verificationCount: 0,
      visibility: "PUBLIC",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin creates plantation drive with sapling photo
  await assertSucceeds(
    adminDb.collection("plantations").doc("drive_1").set({
      adminId: ADMIN_UID,
      adminName: "Rohith Chand",
      driveTitle: "Kaveri Basin Native Grove",
      speciesName: "Neem & Pongamia",
      siteLocation: "Sector 4 Watershed",
      saplingsCount: 250,
      treesPlantedCount: 0,
      status: "SAPLINGS_PURCHASED",
      saplingPhotoData: "drawable:img_sapling_nursery",
      totalAllocatedRupees: 0,
      verificationCount: 0,
      visibility: "PUBLIC",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Rule: No donated money transferred to personal accounts
  await assertFails(
    adminDb.collection("expenses").doc("exp_personal").set({
      adminId: ADMIN_UID,
      adminName: "Rohith Chand",
      plantationId: "drive_1",
      driveTitle: "Kaveri Basin Native Grove",
      amountRupees: 5000,
      purposeCategory: "SAPLING_PURCHASE",
      purposeDescription: "Personal transfer attempt",
      vendorName: "John Personal",
      payeeCategory: "PERSONAL",
      qrPayload: "upi://pay?pa=john@upi",
      qrVerified: true,
      billNumber: "INV-001",
      receiptPhotoData: "drawable:img_sapling_nursery",
      visibility: "PUBLIC",
      createdAt: pastDate(5000),
    })
  );

  // Rule: No expense without QR scan verification
  await assertFails(
    adminDb.collection("expenses").doc("exp_noqr").set({
      adminId: ADMIN_UID,
      adminName: "Rohith Chand",
      plantationId: "drive_1",
      driveTitle: "Kaveri Basin Native Grove",
      amountRupees: 5000,
      purposeCategory: "SAPLING_PURCHASE",
      purposeDescription: "250 native saplings from nursery",
      vendorName: "GreenRoots Nursery",
      payeeCategory: "REGISTERED_NURSERY",
      qrPayload: "upi://pay?pa=greenroots@icici&mc=5261",
      qrVerified: false,
      billNumber: "INV-002",
      receiptPhotoData: "drawable:img_sapling_nursery",
      visibility: "PUBLIC",
      createdAt: pastDate(5000),
    })
  );

  // Rule: Valid institutional QR-verified expense succeeds + atomic allocation update
  const expBatch = adminDb.batch();
  expBatch.set(adminDb.collection("expenses").doc("exp_valid_1"), {
    adminId: ADMIN_UID,
    adminName: "Rohith Chand",
    plantationId: "drive_1",
    driveTitle: "Kaveri Basin Native Grove",
    amountRupees: 12500,
    purposeCategory: "SAPLING_PURCHASE",
    purposeDescription: "Purchased 250 native Neem & Pongamia saplings with bio-pots",
    vendorName: "GreenRoots Registered Nursery",
    payeeCategory: "REGISTERED_NURSERY",
    qrPayload: "upi://pay?pa=greenroots.nursery@icici&pn=GreenRoots%20Nursery&mc=5261",
    qrVerified: true,
    billNumber: "GRN-2026-409",
    receiptPhotoData: "drawable:img_sapling_nursery",
    visibility: "PUBLIC",
    createdAt: pastDate(4000),
  });
  expBatch.update(adminDb.collection("plantations").doc("drive_1"), {
    totalAllocatedRupees: 12500,
    updatedAt: pastDate(4000),
  });
  await assertSucceeds(expBatch.commit());

  // Admin uploads planted tree photo proof & marks PLANTED_AND_VERIFIED
  await assertSucceeds(
    adminDb.collection("plantations").doc("drive_1").update({
      treesPlantedCount: 250,
      status: "PLANTED_AND_VERIFIED",
      plantedPhotoData: "drawable:img_planted_grove",
      updatedAt: pastDate(2000),
    })
  );

  // Donor atomically verifies planted tree proof
  const verifyBatch = aliceDb.batch();
  verifyBatch.set(aliceDb.collection("verifications").doc(`drive_1_${ALICE_UID}`), {
    plantationId: "drive_1",
    donorId: ALICE_UID,
    donorName: "Alice Green",
    comment: "Verified healthy saplings in sector 4 plot.",
    visibility: "PUBLIC",
    createdAt: pastDate(1000),
  });
  verifyBatch.update(aliceDb.collection("plantations").doc("drive_1"), {
    verificationCount: 1,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(verifyBatch.commit());

  // Donor cannot tamper with verificationCount without paired verification doc
  await assertFails(
    aliceDb.collection("plantations").doc("drive_1").update({
      verificationCount: 99,
      updatedAt: pastDate(500),
    })
  );

  // Filtered queries succeed; unfiltered fail
  await assertSucceeds(aliceDb.collection("expenses").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(aliceDb.collection("plantations").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(aliceDb.collection("verifications").where("visibility", "==", "PUBLIC").get());
  await assertFails(aliceDb.collection("expenses").get());
  await assertFails(aliceDb.collection("plantations").get());
});
