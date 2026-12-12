const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_atelier_01";
const BOB_UID = "bob_atelier_02";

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
    businessName: "Atelier Solis",
    businessEmail: "billing@solis.studio",
    businessAddress: "420 Mercer St, NY",
    currencyCode: "USD",
    effectiveTaxRatePct: 22,
    includeSelfEmploymentTax: true,
    invoicePrefix: "FOL",
    nextInvoiceNumber: 101,
    defaultHourlyRateCents: 15000,
    createdAt: now,
    updatedAt: now,
  };
}

function validClientPayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Monolith Press",
    email: "ap@monolith.io",
    company: "Monolith Media LLC",
    phone: "+1 212 555 0144",
    address: "88 Crosby St, New York",
    defaultHourlyRateCents: 16500,
    notes: "Net 14 preferred",
    archived: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validInvoicePayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    clientId: "cli_01",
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
    reminderCount: 0,
    lastReminderSentMillis: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validRecurringPayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Monthly Design Retainer",
    clientId: "cli_01",
    clientName: "Monolith Press",
    clientEmail: "ap@monolith.io",
    cadence: "MONTHLY",
    nextIssueDateMillis: Date.now() + 86400000 * 7,
    dueInDays: 14,
    taxRatePct: 0,
    notes: "Monthly design direction retainer",
    lineItems: [
      {
        description: "Design Systems Retainer",
        quantity: 1,
        unitPriceCents: 450000,
      },
    ],
    subtotalCents: 450000,
    taxCents: 0,
    totalCents: 450000,
    active: true,
    lastIssuedMillis: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validTimeEntryPayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    clientId: "cli_01",
    clientName: "Monolith Press",
    projectName: "Autumn Issue Layout",
    description: "Grid architecture and cover typography",
    startedAtMillis: Date.now() - 7200000,
    endedAtMillis: Date.now() - 1000,
    durationSeconds: 7200,
    hourlyRateCents: 16500,
    billableCents: 33000,
    billed: false,
    invoiceId: "",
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
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("invoices").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("clients").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("timeEntries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("recurringTemplates").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profile")
      .doc("settings")
      .set(validSettingsPayload(ALICE_UID))
  );
});

test("Owner can create and update Clients; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const clientsCol = aliceDb.collection("users").doc(ALICE_UID).collection("clients");

  await assertSucceeds(clientsCol.get());
  await assertSucceeds(clientsCol.doc("cli_01").set(validClientPayload(ALICE_UID)));

  await assertSucceeds(
    clientsCol.doc("cli_01").update({
      name: "Monolith Press Int.",
      email: "finance@monolith.io",
      company: "Monolith Media LLC",
      phone: "+1 212 555 0144",
      address: "88 Crosby St, New York",
      defaultHourlyRateCents: 18500,
      notes: "Net 14",
      archived: false,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("clients").doc("cli_01").get()
  );
  await assertSucceeds(clientsCol.doc("cli_01").delete());
});

test("Owner can create, update status, record payment reminders, and delete Invoices", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const invoicesCol = aliceDb.collection("users").doc(ALICE_UID).collection("invoices");

  const invRef = invoicesCol.doc("inv_01");
  await assertSucceeds(invRef.set(validInvoicePayload(ALICE_UID)));

  // Payment reminder partial update
  await assertSucceeds(
    invRef.update({
      reminderCount: 1,
      lastReminderSentMillis: Date.now() - 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Status partial update
  await assertSucceeds(
    invRef.update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field / @DocumentId id
  const withId = validInvoicePayload(ALICE_UID);
  withId.id = "inv_02";
  await assertFails(invoicesCol.doc("inv_02").set(withId));

  // Cross-user denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_01").get()
  );

  await assertSucceeds(invRef.delete());
});

test("Owner can create, pause, advance, and delete RecurringTemplates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("recurringTemplates");

  const ref = col.doc("rec_01");
  await assertSucceeds(ref.set(validRecurringPayload(ALICE_UID)));

  await assertSucceeds(
    ref.update({
      active: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    ref.update({
      nextIssueDateMillis: Date.now() + 86400000 * 37,
      lastIssuedMillis: Date.now() - 100,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  const badCadence = validRecurringPayload(ALICE_UID);
  badCadence.cadence = "DAILY";
  await assertFails(col.doc("rec_bad").set(badCadence));

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("recurringTemplates").doc("rec_01").get()
  );
  await assertSucceeds(ref.delete());
});

test("Owner can create, mark billed, and delete TimeEntries; zero duration fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("timeEntries");

  const ref = col.doc("time_01");
  await assertSucceeds(ref.set(validTimeEntryPayload(ALICE_UID)));

  await assertSucceeds(
    ref.update({
      billed: true,
      invoiceId: "inv_01",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  const zeroDuration = validTimeEntryPayload(ALICE_UID);
  zeroDuration.durationSeconds = 0;
  await assertFails(col.doc("time_bad").set(zeroDuration));

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("timeEntries").doc("time_01").get()
  );
  await assertSucceeds(ref.delete());
});

test("Owner can create and update TaxSettings, Expenses, and TaxPayments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const settingsRef = aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings");
  await assertSucceeds(settingsRef.set(validSettingsPayload(ALICE_UID)));
  await assertSucceeds(
    settingsRef.update({
      businessName: "Atelier Solis LLC",
      businessEmail: "hello@solis.studio",
      businessAddress: "420 Mercer St",
      currencyCode: "USD",
      effectiveTaxRatePct: 24,
      includeSelfEmploymentTax: true,
      invoicePrefix: "SOL",
      defaultHourlyRateCents: 17500,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  const expRef = aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_01");
  await assertSucceeds(expRef.set(validExpensePayload(ALICE_UID)));
  await assertSucceeds(expRef.delete());

  const taxRef = aliceDb.collection("users").doc(ALICE_UID).collection("taxPayments").doc("2026-Q1");
  await assertSucceeds(taxRef.set(validTaxPaymentPayload(ALICE_UID)));
});
