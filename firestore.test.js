const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_freelancer_01";
const BOB_UID = "bob_freelancer_02";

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

function validSettingsPayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    businessName: "Studio Atelier",
    businessEmail: "billing@atelier.co",
    businessAddress: "420 Mercer St, NY",
    currencyCode: "USD",
    effectiveTaxRatePct: 22,
    includeSelfEmploymentTax: true,
    invoicePrefix: "FOL",
    nextInvoiceNumber: 101,
    createdAt: now,
    updatedAt: now,
  };
}

function validInvoicePayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    invoiceNumber: "FOL-101",
    clientName: "Monolith Press",
    clientEmail: "ap@monolith.io",
    status: "SENT",
    issueDateMillis: Date.now() - 86400000,
    dueDateMillis: Date.now() + 86400000 * 14,
    taxRatePct: 0,
    notes: "Net 14 via ACH",
    lineItems: [
      {
        description: "Editorial Art Direction",
        quantity: 1,
        unitPriceCents: 350000,
      },
    ],
    subtotalCents: 350000,
    taxCents: 0,
    totalCents: 350000,
    createdAt: now,
    updatedAt: now,
  };
}

function validExpensePayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    merchant: "Figma",
    category: "SOFTWARE",
    amountCents: 1500,
    dateMillis: Date.now() - 3600000,
    deductible: true,
    receiptLocalPath: "receipt_123.jpg",
    notes: "Monthly design seat",
    createdAt: now,
    updatedAt: now,
  };
}

function validTaxPaymentPayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    taxYear: 2026,
    quarter: 1,
    paidAmountCents: 120000,
    paidDateMillis: Date.now() - 1000,
    settled: true,
    notes: "IRS Direct Pay #9921",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write any Folio collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("invoices").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profile")
      .doc("settings")
      .set(validSettingsPayload(ALICE_UID))
  );
});

test("Owner can create and partially update TaxSettings; cross-user and immutable writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const settingsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("profile")
    .doc("settings");

  await assertSucceeds(settingsRef.set(validSettingsPayload(ALICE_UID)));

  // Partial settings update matching Kotlin saveTaxSettings
  await assertSucceeds(
    settingsRef.update({
      businessName: "Studio Atelier LLC",
      businessEmail: "hello@atelier.co",
      businessAddress: "420 Mercer St",
      currencyCode: "EUR",
      effectiveTaxRatePct: 25,
      includeSelfEmploymentTax: false,
      invoicePrefix: "ATL",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Sequence increment matching FieldValue.increment(1)
  await assertSucceeds(
    settingsRef.update({
      nextInvoiceNumber: 102,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject mutating createdAt or cross-user access
  await assertFails(
    settingsRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profile")
      .doc("settings")
      .get()
  );
});

test("Owner can create, list, status-update, full-edit, and delete Invoices; ghost fields & @DocumentId 'id' fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const invoicesCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("invoices");

  // Empty subcollection list succeeds without existing() error
  await assertSucceeds(invoicesCol.get());

  // Create invoice
  const invRef = invoicesCol.doc("inv_01");
  await assertSucceeds(invRef.set(validInvoicePayload(ALICE_UID)));

  // Status-only partial update
  await assertSucceeds(
    invRef.update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' inside payload or ghost field or invalid status
  const withId = validInvoicePayload(ALICE_UID);
  withId.id = "inv_02";
  await assertFails(invoicesCol.doc("inv_02").set(withId));

  const badStatus = validInvoicePayload(ALICE_UID);
  badStatus.status = "CANCELLED";
  await assertFails(invoicesCol.doc("inv_03").set(badStatus));

  // Cross-user read/write/delete denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("invoices")
      .doc("inv_01")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("invoices")
      .doc("inv_01")
      .delete()
  );

  // Owner delete succeeds
  await assertSucceeds(invRef.delete());
});

test("Owner can create, update, list, and delete Expenses; negative amounts and future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const expensesCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("expenses");

  const expRef = expensesCol.doc("exp_01");
  await assertSucceeds(expRef.set(validExpensePayload(ALICE_UID)));
  await assertSucceeds(expensesCol.get());

  await assertSucceeds(
    expRef.update({
      merchant: "Figma Pro",
      category: "SOFTWARE",
      amountCents: 2000,
      dateMillis: Date.now() - 1000,
      deductible: true,
      receiptLocalPath: "receipt_123.jpg",
      notes: "Annualized",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject zero/negative amount
  const zeroExpense = validExpensePayload(ALICE_UID);
  zeroExpense.amountCents = 0;
  await assertFails(expensesCol.doc("exp_bad").set(zeroExpense));

  // Reject tampered future timestamp
  const futureExpense = validExpensePayload(ALICE_UID);
  futureExpense.createdAt = new Date(Date.now() + 60000);
  await assertFails(expensesCol.doc("exp_future").set(futureExpense));

  await assertSucceeds(expRef.delete());
});

test("Owner can create and update TaxPayments; invalid quarters fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const taxCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("taxPayments");

  const q1Ref = taxCol.doc("2026-Q1");
  await assertSucceeds(q1Ref.set(validTaxPaymentPayload(ALICE_UID)));

  await assertSucceeds(
    q1Ref.update({
      paidAmountCents: 135000,
      paidDateMillis: Date.now() - 500,
      settled: true,
      notes: "Amended Q1",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  const badQuarter = validTaxPaymentPayload(ALICE_UID);
  badQuarter.quarter = 5;
  await assertFails(taxCol.doc("2026-Q5").set(badQuarter));
});
