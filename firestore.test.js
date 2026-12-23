const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_merchant_1";
const BOB_UID = "bob_merchant_2";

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

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function makeProduct(uid = ALICE_UID) {
  const now = pastDate(5000);
  return {
    userId: uid,
    name: "Organic Arabica Beans",
    sku: "COF-001",
    category: "Beverages",
    unit: "bag",
    costPrice: 8.5,
    sellPrice: 14.99,
    stockQty: 25,
    lowStockThreshold: 5,
    taxRate: 8,
    barcode: "8901234567890",
    notes: "250g roasted pack",
    createdAt: now,
    updatedAt: now,
  };
}

function makeCustomer(uid = ALICE_UID) {
  const now = pastDate(5000);
  return {
    userId: uid,
    name: "Elena Vance",
    phone: "+1-555-0192",
    email: "elena@example.com",
    address: "42 Harbor St, Seattle",
    taxId: "TAX-9910",
    totalSpent: 0,
    dueBalance: 0,
    invoiceCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function makeInvoice(uid = ALICE_UID) {
  const now = pastDate(5000);
  return {
    userId: uid,
    invoiceNumber: "INV-2026-0001",
    customerId: "cust_1",
    customerName: "Elena Vance",
    customerPhone: "+1-555-0192",
    customerEmail: "elena@example.com",
    customerAddress: "42 Harbor St, Seattle",
    customerTaxId: "TAX-9910",
    items: [
      {
        productId: "prod_1",
        name: "Organic Arabica Beans",
        sku: "COF-001",
        unit: "bag",
        qty: 2,
        unitPrice: 14.99,
        taxRate: 8,
        lineSubtotal: 29.98,
        lineTax: 2.4,
        lineTotal: 32.38,
      },
    ],
    subtotal: 29.98,
    discountType: "FLAT",
    discountValue: 0,
    discountAmount: 0,
    taxAmount: 2.4,
    grandTotal: 32.38,
    amountPaid: 10,
    balanceDue: 22.38,
    paymentMethod: "CASH",
    status: "PARTIAL",
    notes: "Thanks for shopping with us",
    createdAt: now,
    updatedAt: now,
  };
}

function makeProfile(uid = ALICE_UID) {
  const now = pastDate(5000);
  return {
    userId: uid,
    companyName: "Harbor Goods",
    ownerName: "Alice",
    phone: "+1-555-0100",
    email: "alice@harborgoods.test",
    address: "100 Pike St",
    taxId: "GSTIN-001",
    currencySymbol: "$",
    invoicePrefix: "INV",
    defaultTaxRate: 8,
    footerNote: "Goods once sold can be exchanged within 7 days.",
    nextInvoiceSeq: 1,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user: denied across all merchant collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/customers`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/invoices`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/settings`).get());
  await assertFails(
    unauth.doc(`users/${ALICE_UID}/products/prod_1`).set(makeProduct())
  );
});

test("Cross-user isolation: Bob cannot read or mutate Alice's store", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${ALICE_UID}/products/prod_1`).set(makeProduct());
    await db.doc(`users/${ALICE_UID}/customers/cust_1`).set(makeCustomer());
    await db.doc(`users/${ALICE_UID}/invoices/inv_1`).set(makeInvoice());
    await db.doc(`users/${ALICE_UID}/settings/profile`).set(makeProfile());
  });

  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(bob.doc(`users/${ALICE_UID}/products/prod_1`).get());
  await assertFails(
    bob.doc(`users/${ALICE_UID}/products/prod_1`).update({ stockQty: 0, updatedAt: pastDate() })
  );
  await assertFails(bob.doc(`users/${ALICE_UID}/customers/cust_1`).get());
  await assertFails(bob.doc(`users/${ALICE_UID}/invoices/inv_1`).get());
  await assertFails(bob.doc(`users/${ALICE_UID}/settings/profile`).get());
});

test("Products: owner create, list, stock decrement, edit, reject ghost field & negative stock", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = alice.collection(`users/${ALICE_UID}/products`);

  await assertSucceeds(col.get()); // empty collection list must succeed
  await assertSucceeds(col.doc("prod_1").set(makeProduct()));
  await assertSucceeds(col.doc("prod_1").update({ stockQty: 20, updatedAt: pastDate() }));
  await assertSucceeds(
    col.doc("prod_1").update({ sellPrice: 16.5, name: "Reserve Arabica", updatedAt: pastDate() })
  );

  // Reject negative stock
  await assertFails(col.doc("prod_1").update({ stockQty: -1, updatedAt: pastDate() }));
  // Reject @DocumentId 'id' leak
  await assertFails(col.doc("prod_bad").set({ ...makeProduct(), id: "prod_bad" }));
  // Reject shadow ghost field
  await assertFails(col.doc("prod_ghost").set({ ...makeProduct(), isAdmin: true }));
  // Reject future timestamp
  await assertFails(
    col.doc("prod_future").set({ ...makeProduct(), createdAt: new Date(Date.now() + 60000) })
  );
  // Reject mutating immutable createdAt
  await assertFails(
    col.doc("prod_1").update({ createdAt: pastDate(1000), updatedAt: pastDate(500) })
  );
  // Reject invalid document ID
  await assertFails(col.doc("bad id!").set(makeProduct()));
  // Allow delete
  await assertSucceeds(col.doc("prod_1").delete());
});

test("Customers: owner CRUD and balance updates succeed; spoofing fails", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = alice.doc(`users/${ALICE_UID}/customers/cust_1`);

  await assertSucceeds(ref.set(makeCustomer()));
  await assertSucceeds(
    ref.update({ totalSpent: 32.38, dueBalance: 22.38, invoiceCount: 1, updatedAt: pastDate() })
  );
  await assertSucceeds(ref.update({ dueBalance: 0, updatedAt: pastDate() }));
  await assertFails(ref.update({ dueBalance: -5, updatedAt: pastDate() }));
  await assertFails(
    alice.doc(`users/${ALICE_UID}/customers/cust_2`).set(makeCustomer(BOB_UID))
  );
  await assertSucceeds(ref.delete());
});

test("Invoices: owner create, settle partial->PAID, lock terminal PAID state", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = alice.doc(`users/${ALICE_UID}/invoices/inv_1`);

  await assertSucceeds(ref.set(makeInvoice()));
  // Reject changing grandTotal on update
  await assertFails(ref.update({ grandTotal: 1.0, updatedAt: pastDate() }));
  // Reject empty items on create
  await assertFails(
    alice.doc(`users/${ALICE_UID}/invoices/inv_empty`).set({ ...makeInvoice(), items: [] })
  );
  // Settle partial -> PAID
  await assertSucceeds(
    ref.update({
      amountPaid: 32.38,
      balanceDue: 0,
      status: "PAID",
      paymentMethod: "UPI",
      updatedAt: pastDate(),
    })
  );
  // Terminal state lock: once PAID, cannot modify payment fields again
  await assertFails(
    ref.update({
      amountPaid: 0,
      balanceDue: 32.38,
      status: "DUE",
      updatedAt: pastDate(),
    })
  );
});

test("BusinessProfile settings: owner create, update prefix & sequence", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = alice.doc(`users/${ALICE_UID}/settings/profile`);

  await assertSucceeds(ref.set(makeProfile()));
  await assertSucceeds(ref.update({ nextInvoiceSeq: 2, updatedAt: pastDate() }));
  await assertSucceeds(
    ref.update({ companyName: "Harbor Retail LLC", taxId: "GST-2026", updatedAt: pastDate() })
  );
  await assertFails(ref.update({ nextInvoiceSeq: 0, updatedAt: pastDate() }));
  await assertFails(ref.update({ companyName: "", updatedAt: pastDate() }));
});
