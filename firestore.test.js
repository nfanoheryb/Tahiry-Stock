const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shop_123";
const BOB_UID = "bob_shop_456";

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("parts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("movements").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("parts").doc("part_1").set({
      userId: ALICE_UID,
      refCode: "14",
      name: "DERAER 7 SPID",
      category: "Chains & Gears",
      quantity: 31,
      purchasePrice: 6200,
      sellingPrice: 6500,
      lowStockThreshold: 5,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and update ShopProfile; extra ghost fields and createdAt mutation rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      shopName: "Tahiry Stock",
      catalogSeeded: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      catalogSeeded: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can create, list, partially update, and delete SparePart including negative stock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty list query succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("parts").get());

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("parts").doc("part_deraer_av").set({
      userId: ALICE_UID,
      refCode: "14",
      name: "DERAER AV",
      category: "Chains & Gears",
      quantity: -4,
      purchasePrice: 3800,
      sellingPrice: 4000,
      lowStockThreshold: 5,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Action 1: Stock quantity update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("parts").doc("part_deraer_av").update({
      quantity: 10,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Action 2: Full edit update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("parts").doc("part_deraer_av").update({
      refCode: "14A",
      name: "DERAER AV PRO",
      category: "Chains & Gears",
      quantity: 12,
      purchasePrice: 3900,
      sellingPrice: 4500,
      lowStockThreshold: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId `id` key in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("parts").doc("part_with_id").set({
      id: "part_with_id",
      userId: ALICE_UID,
      refCode: "1",
      name: "AX TSOTRA",
      category: "Axles & Hubs",
      quantity: 24,
      purchasePrice: 1800,
      sellingPrice: 1800,
      lowStockThreshold: 5,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("parts").doc("part_future").set({
      userId: ALICE_UID,
      refCode: "1",
      name: "AX TSOTRA",
      category: "Axles & Hubs",
      quantity: 24,
      purchasePrice: 1800,
      sellingPrice: 1800,
      lowStockThreshold: 5,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject negative sellingPrice
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("parts").doc("part_neg_price").set({
      userId: ALICE_UID,
      refCode: "1",
      name: "AX TSOTRA",
      category: "Axles & Hubs",
      quantity: 24,
      purchasePrice: 1800,
      sellingPrice: -100,
      lowStockThreshold: 5,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's parts or movements", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    const now = new Date(Date.now() - 10000);
    await adminDb.collection("users").doc(ALICE_UID).collection("parts").doc("part_1").set({
      userId: ALICE_UID,
      refCode: "2",
      name: "CHALBRE LS GOLDE",
      category: "Tires & Tubes",
      quantity: 90,
      purchasePrice: 4900,
      sellingPrice: 5200,
      lowStockThreshold: 5,
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("parts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("parts").doc("part_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("parts").doc("part_1").update({
      quantity: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("movements").doc("mov_1").set({
      userId: BOB_UID,
      partId: "part_1",
      partName: "CHALBRE LS GOLDE",
      type: "SALE",
      quantityDelta: -1,
      unitPrice: 5200,
      totalAmount: 5200,
      note: "Hijack",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can record and delete StockMovement (24h void) and cannot mutate existing movements", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("movements").doc("mov_1").set({
      userId: ALICE_UID,
      partId: "part_1",
      partName: "CHALBRE LS GOLDE",
      type: "SALE",
      quantityDelta: -2,
      unitPrice: 5200,
      totalAmount: 10400,
      note: "Counter sale",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("movements").orderBy("createdAt", "desc").get()
  );

  // Movements cannot be updated
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("movements").doc("mov_1").update({
      totalAmount: 999999,
    })
  );

  // Zero delta must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("movements").doc("mov_2").set({
      userId: ALICE_UID,
      partId: "part_1",
      partName: "CHALBRE LS GOLDE",
      type: "SALE",
      quantityDelta: 0,
      unitPrice: 5200,
      totalAmount: 0,
      note: "Invalid zero delta",
      createdAt: created,
    })
  );

  // Owner can delete movement (24h void)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("movements").doc("mov_1").delete()
  );
});

test("Owner can manage DeviceSessions and cross-user access is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1").set({
      userId: ALICE_UID,
      deviceName: "Redmi Note 12",
      active: true,
      loginAt: ts,
      lastSeenAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1").update({
      active: false,
      lastSeenAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_2").set({
      userId: BOB_UID,
      deviceName: "Attacker",
      active: true,
      loginAt: ts,
      lastSeenAt: ts,
    })
  );
});

test("Owner can create, update, and delete Expenses; negative amounts and cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      title: "Jiro sy Rano",
      category: "Jiro/Rano",
      amount: 45000,
      note: "Volana",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").update({
      amount: 50000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_neg").set({
      userId: ALICE_UID,
      title: "Bad",
      category: "Hafa",
      amount: -500,
      note: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").delete()
  );
});

test("ShopProfile allows phone, address, and license fields; invalid licensePlan rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      shopName: "Tahiry Stock Analakely",
      phone: "0340000000",
      address: "Antananarivo",
      catalogSeeded: true,
      licenseCode: "TS-30D-ALL-12345678",
      licensePlan: "DAYS_30",
      licenseExpiryMillis: Date.now() + 86400000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      licensePlan: "INVALID_PLAN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
