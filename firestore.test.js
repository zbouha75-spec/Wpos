const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_store_owner";
const BOB_UID = "bob_other_owner";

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

test("Unauthenticated user: denied across all store collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("products")
      .doc("prod_1")
      .set({
        userId: ALICE_UID,
        barcode: "6130000123456",
        nameAr: "حليب",
        category: "مواد غذائية",
        purchasePriceDa: 100,
        sellingPriceDa: 120,
        quantity: 10,
        lowStockThreshold: 3,
        unit: "لتر",
        weighedOrInternal: false,
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("customers").get()
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's store data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customers")
      .doc("cust_1")
      .set({
        userId: ALICE_UID,
        name: "محمد أمين",
        phone: "0550112233",
        debtBalanceDa: 1200,
        creditLimitDa: 5000,
        lastTransactionAt: now,
        createdAt: now,
        updatedAt: now,
      })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customers")
      .doc("cust_1")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("customers").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customers")
      .doc("cust_1")
      .update({
        debtBalanceDa: 0,
        updatedAt: new Date(Date.now() - 500),
      })
  );
});

test("Products: valid Kotlin create, partial update, price history, and negative bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("products")
      .doc("prod_1")
      .set({
        userId: ALICE_UID,
        barcode: "6130123456789",
        nameAr: "حليب Candia 1L",
        nameFr: "Candia Lait 1L",
        category: "مواد غذائية",
        purchasePriceDa: 125,
        sellingPriceDa: 150,
        quantity: 24,
        lowStockThreshold: 5,
        unit: "لتر",
        weighedOrInternal: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Partial update succeeds while preserving createdAt & userId
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("products")
      .doc("prod_1")
      .update({
        sellingPriceDa: 160,
        quantity: 20,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Price history immutable log succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("priceHistory")
      .doc("ph_1")
      .set({
        userId: ALICE_UID,
        productId: "prod_1",
        productName: "حليب Candia 1L",
        barcode: "6130123456789",
        oldPurchasePriceDa: 125,
        newPurchasePriceDa: 125,
        oldSellingPriceDa: 150,
        newSellingPriceDa: 160,
        changedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject ghost field on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("products")
      .doc("prod_ghost")
      .set({
        id: "prod_ghost",
        userId: ALICE_UID,
        barcode: "2001234567890",
        nameAr: "تفاح",
        category: "خضر وفواكه",
        purchasePriceDa: 200,
        sellingPriceDa: 280,
        quantity: 12,
        lowStockThreshold: 3,
        unit: "كغ",
        weighedOrInternal: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("products")
      .doc("prod_future")
      .set({
        userId: ALICE_UID,
        barcode: "2001234567891",
        nameAr: "برتقال",
        category: "خضر وفواكه",
        purchasePriceDa: 150,
        sellingPriceDa: 200,
        quantity: 10,
        lowStockThreshold: 3,
        unit: "كغ",
        weighedOrInternal: true,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Reject immutable createdAt modification on update
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("products")
      .doc("prod_1")
      .update({
        createdAt: new Date(Date.now() - 500),
        updatedAt: new Date(Date.now() - 500),
      })
  );
});

test("Atomic invoice + lines + credit transaction + audit log", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Batch write invoice + line (validates existsAfter on parent invoice)
  const batch = aliceDb.batch();
  const invRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("invoices")
    .doc("inv_1");
  const lineRef = invRef.collection("lines").doc("line_1");

  batch.set(invRef, {
    userId: ALICE_UID,
    invoiceNumber: "INV-20261214-001",
    paymentMethod: "CREDIT",
    customerId: "cust_1",
    customerName: "كريم بن علي",
    totalDa: 300,
    itemCount: 2,
    itemsPreview: "حليب Candia ×2",
    dayKey: "2026-12-14",
    createdAt: now,
  });

  batch.set(lineRef, {
    userId: ALICE_UID,
    productId: "prod_1",
    barcode: "6130123456789",
    productName: "حليب Candia 1L",
    unit: "لتر",
    quantity: 2,
    unitPriceDa: 150,
    lineTotalDa: 300,
  });

  await assertSucceeds(batch.commit());

  // Orphaned invoice line without parent invoice must fail existsAfter
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("invoices")
      .doc("missing_inv")
      .collection("lines")
      .doc("line_orphan")
      .set({
        userId: ALICE_UID,
        productId: "prod_1",
        barcode: "6130123456789",
        productName: "حليب",
        unit: "لتر",
        quantity: 1,
        unitPriceDa: 150,
        lineTotalDa: 150,
      })
  );

  // StoreConfig & AuditLog
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("storeConfig")
      .doc("main")
      .set({
        userId: ALICE_UID,
        storeName: "سبيرة البركة",
        region: "باب الزوار، الجزائر",
        defaultCreditLimitDa: 5000,
        overdueDaysThreshold: 15,
        ownerPin: "1234",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("auditLogs")
      .doc("log_1")
      .set({
        userId: ALICE_UID,
        logType: "ESCALATION",
        targetName: "فرق في المخزون",
        details: "اختلاف كمية الزيت على الرف",
        confirmedByOwner: false,
        createdAt: now,
      })
  );
});
