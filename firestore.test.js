const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_warehouse_1";
const BOB_UID = "bob_warehouse_2";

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

function sampleProduct(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    barcode: "6221000123456",
    name: "طابعة باركود حرارية",
    category: "إلكترونيات",
    quantity: 12,
    minStock: 3,
    costPrice: 1200.5,
    salePrice: 1550.0,
    unit: "قطعة",
    location: "رف A-1",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write products or movements", async () => {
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
      .set(sampleProduct(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("movements").get()
  );
});

test("Owner can create, list, partially update, and delete products with Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const productsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("products");

  // Create product without optional notes (omitted null) and without "id" field
  await assertSucceeds(
    productsCol.doc("prod_1").set(sampleProduct(ALICE_UID))
  );

  // List user's own products
  await assertSucceeds(productsCol.get());

  // Stock-only partial update
  await assertSucceeds(
    productsCol.doc("prod_1").update({
      quantity: 15,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Full product edit preserving createdAt and userId
  await assertSucceeds(
    productsCol.doc("prod_1").update({
      name: "طابعة باركود USB",
      salePrice: 1600.0,
      notes: "تعمل مع ويندوز وأندرويد",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field ("Shadow Update")
  await assertFails(
    productsCol.doc("prod_1").update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    productsCol.doc("prod_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject @DocumentId "id" key inside document payload
  await assertFails(
    productsCol.doc("prod_2").set(sampleProduct(ALICE_UID, { id: "prod_2" }))
  );

  // Reject negative quantity
  await assertFails(
    productsCol.doc("prod_3").set(sampleProduct(ALICE_UID, { quantity: -1 }))
  );

  // Reject future tampered timestamp
  await assertFails(
    productsCol
      .doc("prod_4")
      .set(
        sampleProduct(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
      )
  );

  await assertSucceeds(productsCol.doc("prod_1").delete());
});

test("Cross-user isolation prevents Bob from reading or modifying Alice's warehouse", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("products")
      .doc("prod_alice")
      .set(sampleProduct(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("products")
      .doc("prod_alice")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("products").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("products")
      .doc("prod_alice")
      .update({ quantity: 999, updatedAt: new Date(Date.now() - 500) })
  );
});

test("Stock movements enforce parent product existence, atomic batch creation, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);
  const now = new Date(Date.now() - 1000);

  // Orphan movement without existing product must fail
  await assertFails(
    userDoc.collection("movements").doc("mov_orphan").set({
      userId: ALICE_UID,
      productId: "missing_prod",
      productName: "صنف غير موجود",
      barcode: "111",
      type: "IN",
      delta: 5,
      quantityAfter: 5,
      createdAt: now,
    })
  );

  // Atomic batch creating product + initial movement succeeds via existsAfter()
  const batch = aliceDb.batch();
  batch.set(
    userDoc.collection("products").doc("prod_batch"),
    sampleProduct(ALICE_UID)
  );
  batch.set(userDoc.collection("movements").doc("mov_1"), {
    userId: ALICE_UID,
    productId: "prod_batch",
    productName: "طابعة باركود حرارية",
    barcode: "6221000123456",
    type: "IN",
    delta: 12,
    quantityAfter: 12,
    note: "رصيد افتتاحي",
    createdAt: now,
  });
  await assertSucceeds(batch.commit());

  // Audit movement cannot be updated
  await assertFails(
    userDoc.collection("movements").doc("mov_1").update({ delta: 100 })
  );

  // Invalid enum type rejected
  await assertFails(
    userDoc.collection("movements").doc("mov_bad").set({
      userId: ALICE_UID,
      productId: "prod_batch",
      productName: "طابعة باركود حرارية",
      barcode: "6221000123456",
      type: "DELETE_ALL",
      delta: 1,
      quantityAfter: 13,
      createdAt: now,
    })
  );
});
