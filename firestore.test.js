const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_1";
const OWNER_EMAIL = "rajeevr550@gmail.com";
const CUST1_UID = "cust1_uid";
const CUST1_EMAIL = "dr.sharma@gmail.com";
const CUST2_UID = "cust2_uid";
const CUST2_EMAIL = "dr.verma@gmail.com";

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

function ownerDb() {
  return testEnv
    .authenticatedContext(OWNER_UID, {
      email: OWNER_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function customerDb(uid, email, verified = true) {
  return testEnv
    .authenticatedContext(uid, {
      email,
      email_verified: verified,
    })
    .firestore();
}

function makeSeat(email, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    customerEmail: email,
    customerName: "Dr. R. K. Sharma",
    clinicName: "Sharma Care Clinic",
    phone: "9876543210",
    planCode: "1Y",
    status: "active",
    expiresAtMillis: Date.now() + 30 * 24 * 60 * 60 * 1000,
    notes: "City Center branch",
    lastLoginAtMillis: 0,
    lastDevicePlatform: "",
    ownerUid: OWNER_UID,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write clinicSeats, clinicWorkspaces, or clinic_shares", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("clinicSeats").get());
  await assertFails(unauthDb.collection("clinicSeats").doc("seat_1").get());
  await assertFails(unauthDb.collection("clinicWorkspaces").doc("seat_1").get());
  await assertFails(unauthDb.collection("clinic_shares").doc("DELHI01").get());
  await assertFails(
    unauthDb.collection("clinicSeats").doc("seat_1").set(makeSeat(CUST1_EMAIL))
  );
});

test("Owner (rajeevr550@gmail.com) has full CRUD and list access on clinicSeats", async () => {
  const db = ownerDb();
  const seatId = "seat_dr_sharma_gmail_com";

  await assertSucceeds(db.collection("clinicSeats").doc(seatId).set(makeSeat(CUST1_EMAIL)));
  await assertSucceeds(db.collection("clinicSeats").get());

  await assertSucceeds(
    db.collection("clinicSeats").doc(seatId).update({
      planCode: "LT",
      status: "suspended",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Tampered future updatedAt fails
  await assertFails(
    db.collection("clinicSeats").doc(seatId).update({
      status: "active",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(db.collection("clinicSeats").doc(seatId).delete());
});

test("Customer can read only their assigned seat and update heartbeat only; cannot list all or escalate plan", async () => {
  const odb = ownerDb();
  const seat1Id = "seat_1";
  const seat2Id = "seat_2";
  await assertSucceeds(odb.collection("clinicSeats").doc(seat1Id).set(makeSeat(CUST1_EMAIL)));
  await assertSucceeds(
    odb.collection("clinicSeats").doc(seat2Id).set(
      makeSeat(CUST2_EMAIL, { clinicName: "Verma Clinic" })
    )
  );

  const c1 = customerDb(CUST1_UID, CUST1_EMAIL, true);
  // Filtered query by verified email succeeds
  await assertSucceeds(
    c1.collection("clinicSeats").where("customerEmail", "==", CUST1_EMAIL).get()
  );
  // Own seat get succeeds
  await assertSucceeds(c1.collection("clinicSeats").doc(seat1Id).get());
  // Unfiltered list or another customer's seat fails
  await assertFails(c1.collection("clinicSeats").get());
  await assertFails(c1.collection("clinicSeats").doc(seat2Id).get());
  await assertFails(
    c1.collection("clinicSeats").where("customerEmail", "==", CUST2_EMAIL).get()
  );

  // Heartbeat update succeeds
  await assertSucceeds(
    c1.collection("clinicSeats").doc(seat1Id).update({
      lastLoginAtMillis: Date.now(),
      lastDevicePlatform: "web",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot self-extend plan or change status
  await assertFails(
    c1.collection("clinicSeats").doc(seat1Id).update({
      planCode: "LT",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    c1.collection("clinicSeats").doc(seat1Id).update({
      status: "suspended",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Cannot create new seats
  await assertFails(
    c1.collection("clinicSeats").doc("seat_rogue").set(makeSeat(CUST1_EMAIL, { ownerUid: CUST1_UID }))
  );
  // Unverified email cannot read seat
  const c1Unverified = customerDb(CUST1_UID, CUST1_EMAIL, false);
  await assertFails(c1Unverified.collection("clinicSeats").doc(seat1Id).get());
});

test("Isolated clinicWorkspaces allow active seat writes and block suspended/expired or cross-customer access", async () => {
  const odb = ownerDb();
  const activeSeat = "seat_active";
  const expiredSeat = "seat_expired";
  const suspendedSeat = "seat_suspended";

  await assertSucceeds(odb.collection("clinicSeats").doc(activeSeat).set(makeSeat(CUST1_EMAIL)));
  await assertSucceeds(
    odb.collection("clinicSeats").doc(expiredSeat).set(
      makeSeat(CUST2_EMAIL, { expiresAtMillis: Date.now() - 10000 })
    )
  );
  await assertSucceeds(
    odb.collection("clinicSeats").doc(suspendedSeat).set(
      makeSeat(CUST2_EMAIL, { status: "suspended" })
    )
  );

  const c1 = customerDb(CUST1_UID, CUST1_EMAIL, true);
  const c2 = customerDb(CUST2_UID, CUST2_EMAIL, true);
  const now = new Date(Date.now() - 1000);

  // Active customer creates & updates own workspace
  await assertSucceeds(
    c1.collection("clinicWorkspaces").doc(activeSeat).set({
      seatId: activeSeat,
      customerEmail: CUST1_EMAIL,
      clinicName: "Sharma Care Clinic",
      backupJson: JSON.stringify({ records: [{ rxId: "RX-1" }] }),
      recordCount: 1,
      updatedByUid: CUST1_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(c1.collection("clinicWorkspaces").doc(activeSeat).get());
  await assertSucceeds(
    c1.collection("clinicWorkspaces").doc(activeSeat).update({
      recordCount: 2,
      backupJson: JSON.stringify({ records: [{ rxId: "RX-1" }, { rxId: "RX-2" }] }),
      updatedByUid: CUST1_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-customer access blocked
  await assertFails(c2.collection("clinicWorkspaces").doc(activeSeat).get());
  await assertFails(c1.collection("clinicWorkspaces").get());

  // Expired seat cannot write workspace
  await assertFails(
    c2.collection("clinicWorkspaces").doc(expiredSeat).set({
      seatId: expiredSeat,
      customerEmail: CUST2_EMAIL,
      clinicName: "Verma Clinic",
      backupJson: "{}",
      recordCount: 0,
      updatedByUid: CUST2_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Suspended seat cannot write workspace
  await assertFails(
    c2.collection("clinicWorkspaces").doc(suspendedSeat).set({
      seatId: suspendedSeat,
      customerEmail: CUST2_EMAIL,
      clinicName: "Verma Clinic",
      backupJson: "{}",
      recordCount: 0,
      updatedByUid: CUST2_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated users can use clinic_shares without cross-owner overwrite or unfiltered list", async () => {
  const c1 = customerDb(CUST1_UID, CUST1_EMAIL, true);
  const c2 = customerDb(CUST2_UID, CUST2_EMAIL, true);

  await assertSucceeds(
    c1.collection("clinic_shares").doc("DELHI01").set({
      joinCode: "DELHI01",
      updatedAtMillis: Date.now(),
      backupJson: "{}",
      ownerUid: CUST1_UID,
    })
  );
  await assertSucceeds(c2.collection("clinic_shares").doc("DELHI01").get());
  await assertFails(c2.collection("clinic_shares").get());
  await assertFails(
    c2.collection("clinic_shares").doc("DELHI01").update({
      backupJson: "{\"hijack\":true}",
    })
  );
});

test("Owner manages subscriptionCodes (+1/-1 device, featuresJson, controlJson) while customer can only claim slot", async () => {
  const odb = ownerDb();
  const c1 = customerDb(CUST1_UID, CUST1_EMAIL, true);
  const now = new Date(Date.now() - 1000);
  const codeHash = "A".repeat(64);

  await assertSucceeds(
    odb.collection("subscriptionCodes").doc(codeHash).set({
      codeHash,
      fullCode: "MRX2-1Y-ALL00000-D002-1234-ABCDEF12",
      codeMasked: "MRX2-1Y-D002-1234••••",
      label: "Dr. Sharma 2-Dev",
      planCode: "1Y",
      targetHex: "ALL00000",
      maxDevices: 2,
      activeInstallIds: [],
      devicesJson: "[]",
      featuresJson: "",
      controlJson: "",
      status: "active",
      ownerUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer cannot create or delete or alter control panel / maxDevices
  await assertFails(
    c1.collection("subscriptionCodes").doc(codeHash).update({
      maxDevices: 10,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    c1.collection("subscriptionCodes").doc(codeHash).update({
      featuresJson: "{\"xray_ai\":false}",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Customer can read doc and claim 1 device slot
  await assertSucceeds(c1.collection("subscriptionCodes").doc(codeHash).get());
  await assertSucceeds(
    c1.collection("subscriptionCodes").doc(codeHash).update({
      activeInstallIds: ["MRX-1111-2222"],
      devicesJson: JSON.stringify([{ installId: "MRX-1111-2222", platform: "android", email: CUST1_EMAIL }]),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can increment/decrement maxDevices and push per-code featuresJson + controlJson
  await assertSucceeds(
    odb.collection("subscriptionCodes").doc(codeHash).update({
      maxDevices: 3,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    odb.collection("subscriptionCodes").doc(codeHash).update({
      maxDevices: 2,
      label: "Dr. Sharma Updated",
      featuresJson: JSON.stringify({ xray_ai: false }),
      controlJson: JSON.stringify({ superAdminEnabled: false, appName: "SharmaRx" }),
      updatedAt: new Date(Date.now() - 300),
    })
  );
});
