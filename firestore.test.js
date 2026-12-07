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
const PROVIDER_UID = "parvez_provider_001";
const PROVIDER_EMAIL = "parvezhj1@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTimestamp() {
  return new Date(Date.now() - 1000);
}

function validProfilePayload(uid) {
  return {
    userId: uid,
    displayName: "Rahim Uddin",
    email: "rahim@example.com",
    phoneNumber: "01711000000",
    defaultAddress: "House 12, Road 5, Dhanmondi, Dhaka",
    defaultLat: 23.7461,
    defaultLng: 90.3742,
    createdAt: validTimestamp(),
    updatedAt: validTimestamp(),
  };
}

function validBookingPayload(uid, overrides = {}) {
  return {
    userId: uid,
    serviceIds: ["gas_refill"],
    serviceTitlesEn: "Refrigerant Gas Refill",
    serviceTitlesBn: "গ্যাস রিফিল",
    applianceType: "DOUBLE_DOOR",
    fridgeBrand: "Walton",
    serviceArea: "Dhanmondi",
    estimatedMinBdt: 1500,
    estimatedMaxBdt: 2500,
    customerName: "Rahim Uddin",
    phoneNumber: "01711000000",
    addressLine: "House 12, Road 5, Dhanmondi",
    landmarkNote: "3rd Floor, Flat 3B",
    customerLat: 23.7461,
    customerLng: 90.3742,
    preferredDate: "2026-11-17",
    timeSlot: "MORNING",
    issueNotes: "Freezer not cooling properly",
    status: "PENDING",
    technicianName: "Parvez Hossain",
    technicianPhone: "+8801754359069",
    technicianLat: 23.7515,
    technicianLng: 90.3805,
    etaMinutes: 25,
    assignedTechnicianKey: "",
    receivedAtMillis: 0,
    completedAtMillis: 0,
    createdAt: validTimestamp(),
    updatedAt: validTimestamp(),
    ...overrides,
  };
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

test("Unauthenticated user cannot read or write profiles or bookings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("bookings").get()
  );
  await assertFails(unauthDb.collectionGroup("bookings").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b1")
      .set(validBookingPayload(ALICE_UID))
  );
});

test("Authenticated user can create and update own profile, but not another user's", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      phoneNumber: "01722000000",
      updatedAt: validTimestamp(),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
});

test("Authenticated user can create, list, reschedule, and cancel own booking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bookingRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("bookings")
    .doc("booking_1");

  await assertSucceeds(bookingRef.set(validBookingPayload(ALICE_UID)));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").get()
  );

  await assertSucceeds(
    bookingRef.update({
      timeSlot: "EVENING",
      issueNotes: "Updated note",
      updatedAt: validTimestamp(),
    })
  );

  await assertSucceeds(
    bookingRef.update({
      status: "CANCELLED",
      updatedAt: validTimestamp(),
    })
  );

  // Terminal state lock: cannot update after CANCELLED
  await assertFails(
    bookingRef.update({
      status: "PENDING",
      updatedAt: validTimestamp(),
    })
  );
});

test("Rejects cross-user booking access, ghost fields, and invalid initial status", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob_fridge@test.com", email_verified: true })
    .firestore();

  // Cannot create booking with non-PENDING initial status
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_bad_status")
      .set(validBookingPayload(ALICE_UID, { status: "COMPLETED" }))
  );

  // Cannot inject ghost field
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_ghost")
      .set(validBookingPayload(ALICE_UID, { isVerified: true }))
  );

  // Alice creates valid booking
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_alice")
      .set(validBookingPayload(ALICE_UID))
  );

  // Bob cannot read, list, collectionGroup-query, or update Alice's booking
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_alice")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("bookings").get()
  );
  await assertFails(bobDb.collectionGroup("bookings").get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_alice")
      .update({ status: "CONFIRMED", updatedAt: validTimestamp() })
  );

  // Owner cannot delete booking directly
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_alice")
      .delete()
  );
});

test("Verified Service Provider can query collectionGroup and progress booking status cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const providerDb = testEnv
    .authenticatedContext(PROVIDER_UID, {
      email: PROVIDER_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_dispatch")
      .set(validBookingPayload(ALICE_UID))
  );

  // Verified provider can list all bookings via collectionGroup("bookings")
  await assertSucceeds(providerDb.collectionGroup("bookings").get());

  const targetRef = providerDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("bookings")
    .doc("b_dispatch");

  // Progress PENDING -> CONFIRMED -> ON_THE_WAY -> IN_PROGRESS -> COMPLETED
  await assertSucceeds(
    targetRef.update({ status: "CONFIRMED", updatedAt: validTimestamp() })
  );
  await assertSucceeds(
    targetRef.update({
      status: "ON_THE_WAY",
      etaMinutes: 15,
      technicianLat: 23.749,
      technicianLng: 90.378,
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    targetRef.update({ status: "IN_PROGRESS", updatedAt: validTimestamp() })
  );
  await assertSucceeds(
    targetRef.update({ status: "COMPLETED", updatedAt: validTimestamp() })
  );

  // Terminal state lock: provider cannot reopen COMPLETED booking
  await assertFails(
    targetRef.update({ status: "IN_PROGRESS", updatedAt: validTimestamp() })
  );
});

test("Unverified provider email spoofing and unauthorized price/address mutations are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofedProviderDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: PROVIDER_EMAIL,
      email_verified: false,
    })
    .firestore();
  const verifiedProviderDb = testEnv
    .authenticatedContext(PROVIDER_UID, {
      email: PROVIDER_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_guard")
      .set(validBookingPayload(ALICE_UID))
  );

  // Unverified provider token is rejected (Email Spoofing Test)
  await assertFails(spoofedProviderDb.collectionGroup("bookings").get());
  await assertFails(
    spoofedProviderDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_guard")
      .update({ status: "CONFIRMED", updatedAt: validTimestamp() })
  );

  // Even verified provider cannot mutate customer pricing, addressLine, or skip PENDING -> COMPLETED
  const targetRef = verifiedProviderDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("bookings")
    .doc("b_guard");

  await assertFails(
    targetRef.update({
      status: "CONFIRMED",
      estimatedMaxBdt: 9999,
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    targetRef.update({
      status: "CONFIRMED",
      addressLine: "Changed Address",
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    targetRef.update({
      status: "COMPLETED",
      updatedAt: validTimestamp(),
    })
  );
});

test("Accepts valid serviceArea/fridgeBrand, enforces length bounds, and allows legacy docs without them", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const providerDb = testEnv
    .authenticatedContext(PROVIDER_UID, {
      email: PROVIDER_EMAIL,
      email_verified: true,
    })
    .firestore();

  // Rejects oversized serviceArea
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_long_area")
      .set(validBookingPayload(ALICE_UID, { serviceArea: "A".repeat(121) }))
  );

  // Legacy booking without fridgeBrand or serviceArea can still be created and updated by provider
  const legacyPayload = validBookingPayload(ALICE_UID);
  delete legacyPayload.fridgeBrand;
  delete legacyPayload.serviceArea;
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_legacy")
      .set(legacyPayload)
  );
  await assertSucceeds(
    providerDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_legacy")
      .update({ status: "CONFIRMED", updatedAt: validTimestamp() })
  );
});

test("Only primary owner can grant or revoke technician access and customers cannot escalate privileges", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "customer@gmail.com", email_verified: true })
    .firestore();
  const approvedTechEmail = "rafiq.tech@gmail.com";
  const approvedTechDb = testEnv
    .authenticatedContext("tech_rafiq_uid", { email: approvedTechEmail, email_verified: true })
    .firestore();
  const ownerDb = testEnv
    .authenticatedContext(PROVIDER_UID, { email: PROVIDER_EMAIL, email_verified: true })
    .firestore();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_owner_gate")
      .set(validBookingPayload(ALICE_UID))
  );

  // Customer cannot self-approve as technician, list technicians, or read others' entries
  await assertFails(
    aliceDb.collection("approved_technicians").doc("customer@gmail.com").set({
      contactKey: "customer@gmail.com",
      displayName: "Alice",
      rawContact: "customer@gmail.com",
      grantedBy: "customer@gmail.com",
      active: true,
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(aliceDb.collection("approved_technicians").get());
  await assertFails(aliceDb.collection("approved_technicians").doc(approvedTechEmail).get());

  // Unapproved Rafiq cannot query collectionGroup bookings or dispatch_orders
  await assertFails(approvedTechDb.collectionGroup("bookings").get());
  await assertFails(
    approvedTechDb.collection("dispatch_orders").where("status", "==", "PENDING").get()
  );

  // Primary owner grants access to Rafiq
  await assertSucceeds(
    ownerDb.collection("approved_technicians").doc(approvedTechEmail).set({
      contactKey: approvedTechEmail,
      displayName: "Rafiq Tech",
      rawContact: approvedTechEmail,
      grantedBy: PROVIDER_EMAIL,
      active: true,
      updatedAt: validTimestamp(),
    })
  );

  // Approved Rafiq can read his own approval doc, read PENDING bookings, and confirm order with his email key
  await assertSucceeds(approvedTechDb.collection("approved_technicians").doc(approvedTechEmail).get());
  await assertFails(approvedTechDb.collection("approved_technicians").get());
  await assertFails(approvedTechDb.collectionGroup("bookings").get());
  await assertSucceeds(
    approvedTechDb.collection("dispatch_orders").where("status", "==", "PENDING").get()
  );
  await assertSucceeds(
    approvedTechDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_owner_gate")
      .update({
        status: "CONFIRMED",
        assignedTechnicianKey: approvedTechEmail,
        updatedAt: validTimestamp(),
      })
  );

  // Owner revokes Rafiq -> Rafiq loses provider access immediately
  await assertSucceeds(ownerDb.collection("approved_technicians").doc(approvedTechEmail).delete());
  await assertFails(
    approvedTechDb.collection("dispatch_orders").where("status", "==", "PENDING").get()
  );
  await assertFails(
    approvedTechDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_owner_gate")
      .get()
  );
});

test("Signed-in customers can read technician_directory while only primary owner can write or delete entries", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "customer@gmail.com", email_verified: true })
    .firestore();
  const ownerDb = testEnv
    .authenticatedContext(PROVIDER_UID, { email: PROVIDER_EMAIL, email_verified: true })
    .firestore();

  const arifEntry = {
    contactKey: "01748352956",
    displayName: "Arif",
    phoneNumber: "01748352956",
    rawContact: "01748352956",
    active: true,
    updatedAt: validTimestamp(),
  };

  // Unauthenticated access denied
  await assertFails(unauthDb.collection("technician_directory").get());
  await assertFails(unauthDb.collection("technician_directory").doc("01748352956").get());

  // Customer cannot write or delete technician_directory
  await assertFails(aliceDb.collection("technician_directory").doc("01748352956").set(arifEntry));

  // Primary owner writes both approved_technicians (with phoneNumber) and technician_directory
  await assertSucceeds(
    ownerDb.collection("approved_technicians").doc("01748352956").set({
      contactKey: "01748352956",
      displayName: "Arif",
      rawContact: "01748352956",
      phoneNumber: "01748352956",
      grantedBy: PROVIDER_EMAIL,
      active: true,
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(ownerDb.collection("technician_directory").doc("01748352956").set(arifEntry));

  // Authenticated customer can list and read technician_directory
  await assertSucceeds(aliceDb.collection("technician_directory").get());
  await assertSucceeds(aliceDb.collection("technician_directory").doc("01748352956").get());

  // Customer cannot update or delete directory entries
  await assertFails(
    aliceDb.collection("technician_directory").doc("01748352956").update({
      displayName: "Hacked",
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(aliceDb.collection("technician_directory").doc("01748352956").delete());

  // Owner can delete directory entry cleanly
  await assertSucceeds(ownerDb.collection("technician_directory").doc("01748352956").delete());
});

test("Approved technician can confirm booking with technicianPhotoUrl and owner can store photoUrl", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "customer@gmail.com", email_verified: true })
    .firestore();
  const approvedTechEmail = "arif.tech@gmail.com";
  const approvedTechDb = testEnv
    .authenticatedContext("tech_arif_uid", { email: approvedTechEmail, email_verified: true })
    .firestore();
  const ownerDb = testEnv
    .authenticatedContext(PROVIDER_UID, { email: PROVIDER_EMAIL, email_verified: true })
    .firestore();

  const samplePhoto = "data:image/jpeg;base64,/9j/4AAQSkZJRg==";

  await assertSucceeds(
    ownerDb.collection("approved_technicians").doc(approvedTechEmail).set({
      contactKey: approvedTechEmail,
      displayName: "Arif",
      rawContact: approvedTechEmail,
      phoneNumber: "01748352956",
      photoUrl: samplePhoto,
      grantedBy: PROVIDER_EMAIL,
      active: true,
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    ownerDb.collection("technician_directory").doc(approvedTechEmail).set({
      contactKey: approvedTechEmail,
      displayName: "Arif",
      phoneNumber: "01748352956",
      rawContact: approvedTechEmail,
      photoUrl: samplePhoto,
      active: true,
      updatedAt: validTimestamp(),
    })
  );

  // Reject oversized photoUrl (> 40000)
  await assertFails(
    ownerDb.collection("approved_technicians").doc(approvedTechEmail).set({
      contactKey: approvedTechEmail,
      displayName: "Arif",
      rawContact: approvedTechEmail,
      phoneNumber: "01748352956",
      photoUrl: "a".repeat(40001),
      grantedBy: PROVIDER_EMAIL,
      active: true,
      updatedAt: validTimestamp(),
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_photo_test")
      .set(validBookingPayload(ALICE_UID))
  );

  // Approved technician confirms with technicianName, technicianPhone, technicianPhotoUrl, and own assignedTechnicianKey
  await assertSucceeds(
    approvedTechDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_photo_test")
      .update({
        status: "CONFIRMED",
        technicianName: "Arif",
        technicianPhone: "01748352956",
        technicianPhotoUrl: samplePhoto,
        assignedTechnicianKey: approvedTechEmail,
        updatedAt: validTimestamp(),
      })
  );

  // Customer cannot mutate technicianPhotoUrl directly
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_photo_test")
      .update({
        technicianPhotoUrl: "https://evil.example/a.png",
        updatedAt: validTimestamp(),
      })
  );
});

test("Pending orders broadcast to all added technicians, then isolate strictly to the claiming technician while primary owner retains full admin visibility", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "customer@gmail.com", email_verified: true })
    .firestore();
  const ownerDb = testEnv
    .authenticatedContext(PROVIDER_UID, { email: PROVIDER_EMAIL, email_verified: true })
    .firestore();
  const techAEmail = "arif.tech@gmail.com";
  const techBEmail = "rafiq.tech@gmail.com";
  const techADb = testEnv
    .authenticatedContext("uid_tech_a", { email: techAEmail, email_verified: true })
    .firestore();
  const techBDb = testEnv
    .authenticatedContext("uid_tech_b", { email: techBEmail, email_verified: true })
    .firestore();

  for (const [email, name] of [
    [techAEmail, "Arif"],
    [techBEmail, "Rafiq"],
  ]) {
    await assertSucceeds(
      ownerDb.collection("approved_technicians").doc(email).set({
        contactKey: email,
        displayName: name,
        rawContact: email,
        phoneNumber: "01748352956",
        grantedBy: PROVIDER_EMAIL,
        active: true,
        updatedAt: validTimestamp(),
      })
    );
  }

  // Customer creates booking in both /users/{uid}/bookings/{id} and /dispatch_orders/{id}
  const orderId = "b_exclusive_1";
  const payload = validBookingPayload(ALICE_UID);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).set(payload)
  );
  await assertSucceeds(
    aliceDb.collection("dispatch_orders").doc(orderId).set(payload)
  );

  // Both Tech A and Tech B can see the PENDING booking
  const techAPending = await assertSucceeds(
    techADb.collection("dispatch_orders").where("status", "==", "PENDING").get()
  );
  const techBPending = await assertSucceeds(
    techBDb.collection("dispatch_orders").where("status", "==", "PENDING").get()
  );
  if (techAPending.size !== 1 || techBPending.size !== 1) {
    throw new Error("Expected both approved technicians to see 1 pending dispatch order");
  }
  await assertSucceeds(techBDb.collection("dispatch_orders").doc(orderId).get());

  // Tech A cannot claim using someone else's email
  await assertFails(
    techADb.collection("dispatch_orders").doc(orderId).update({
      status: "CONFIRMED",
      assignedTechnicianKey: techBEmail,
      updatedAt: validTimestamp(),
    })
  );

  // Tech A claims the order properly
  const claimTime = Date.now();
  await assertSucceeds(
    techADb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      status: "CONFIRMED",
      technicianName: "Arif",
      technicianPhone: "01748352956",
      assignedTechnicianKey: techAEmail,
      receivedAtMillis: claimTime,
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    techADb.collection("dispatch_orders").doc(orderId).update({
      status: "CONFIRMED",
      technicianName: "Arif",
      technicianPhone: "01748352956",
      assignedTechnicianKey: techAEmail,
      receivedAtMillis: claimTime,
      updatedAt: validTimestamp(),
    })
  );

  // Tech B immediately loses ALL read & write access to the claimed order
  await assertFails(techBDb.collection("dispatch_orders").doc(orderId).get());
  await assertFails(
    techBDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).get()
  );
  await assertFails(
    techBDb.collection("dispatch_orders").doc(orderId).update({
      status: "ON_THE_WAY",
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    techBDb.collection("dispatch_orders").where("assignedTechnicianKey", "==", techAEmail).get()
  );
  await assertFails(techBDb.collection("dispatch_orders").get());

  // Tech B's own scoped queries return 0 docs now
  const techBPendingAfter = await assertSucceeds(
    techBDb.collection("dispatch_orders").where("status", "==", "PENDING").get()
  );
  const techBOwnAfter = await assertSucceeds(
    techBDb.collection("dispatch_orders").where("assignedTechnicianKey", "==", techBEmail).get()
  );
  if (techBPendingAfter.size !== 0 || techBOwnAfter.size !== 0) {
    throw new Error("Expected Tech B scoped queries to return 0 docs after Tech A claim");
  }

  // Tech A retains exclusive dispatch & completion access
  await assertSucceeds(
    techADb.collection("dispatch_orders").where("assignedTechnicianKey", "==", techAEmail).get()
  );
  for (const nextStep of [
    { status: "ON_THE_WAY", technicianLat: 23.76, technicianLng: 90.39, etaMinutes: 12 },
    { status: "IN_PROGRESS", technicianLat: 23.7461, technicianLng: 90.3742, etaMinutes: 0 },
    { status: "COMPLETED", completedAtMillis: Date.now(), etaMinutes: 0 },
  ]) {
    await assertSucceeds(
      techADb.collection("dispatch_orders").doc(orderId).update({
        ...nextStep,
        updatedAt: validTimestamp(),
      })
    );
    await assertSucceeds(
      techADb
        .collection("users")
        .doc(ALICE_UID)
        .collection("bookings")
        .doc(orderId)
        .update({
          ...nextStep,
          updatedAt: validTimestamp(),
        })
    );
  }

  // Tech B still denied after completion
  await assertFails(techBDb.collection("dispatch_orders").doc(orderId).get());

  // Primary Admin (Parvez) sees all bookings via collectionGroup and dispatch_orders
  const adminGroup = await assertSucceeds(ownerDb.collectionGroup("bookings").get());
  const adminDispatch = await assertSucceeds(ownerDb.collection("dispatch_orders").get());
  if (adminGroup.size !== 1 || adminDispatch.size !== 1) {
    throw new Error("Expected Primary Admin to see all bookings and dispatch orders");
  }
});

test("Only primary provider Parvez can set and edit finalBillBdt while added technicians and customers are denied", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "customer@gmail.com", email_verified: true })
    .firestore();
  const ownerDb = testEnv
    .authenticatedContext(PROVIDER_UID, { email: PROVIDER_EMAIL, email_verified: true })
    .firestore();
  const addedTechEmail = "arif.tech@gmail.com";
  const addedTechDb = testEnv
    .authenticatedContext("uid_tech_arif", { email: addedTechEmail, email_verified: true })
    .firestore();

  await assertSucceeds(
    ownerDb.collection("approved_technicians").doc(addedTechEmail).set({
      contactKey: addedTechEmail,
      displayName: "Arif",
      rawContact: addedTechEmail,
      phoneNumber: "01748352956",
      grantedBy: PROVIDER_EMAIL,
      active: true,
      updatedAt: validTimestamp(),
    })
  );

  // Customer cannot create a booking with a non-zero finalBillBdt
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_bill_bad_init")
      .set(validBookingPayload(ALICE_UID, { finalBillBdt: 2500 }))
  );

  // Customer creates valid booking with finalBillBdt = 0
  const orderId = "b_final_bill_1";
  const payload = validBookingPayload(ALICE_UID, { finalBillBdt: 0 });
  const userBookingRef = aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId);
  const dispatchRef = aliceDb.collection("dispatch_orders").doc(orderId);
  await assertSucceeds(userBookingRef.set(payload));
  await assertSucceeds(dispatchRef.set(payload));

  // Added technician claims order and moves it to IN_PROGRESS
  await assertSucceeds(
    addedTechDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      status: "CONFIRMED",
      technicianName: "Arif",
      technicianPhone: "01748352956",
      assignedTechnicianKey: addedTechEmail,
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    addedTechDb.collection("dispatch_orders").doc(orderId).update({
      status: "CONFIRMED",
      technicianName: "Arif",
      technicianPhone: "01748352956",
      assignedTechnicianKey: addedTechEmail,
      updatedAt: validTimestamp(),
    })
  );

  // Customer and added technician CANNOT set finalBillBdt
  await assertFails(userBookingRef.update({ finalBillBdt: 2500, updatedAt: validTimestamp() }));
  await assertFails(
    addedTechDb.collection("dispatch_orders").doc(orderId).update({
      finalBillBdt: 2500,
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    addedTechDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      status: "IN_PROGRESS",
      finalBillBdt: 2500,
      updatedAt: validTimestamp(),
    })
  );

  // Added technician moves order to IN_PROGRESS
  await assertSucceeds(
    addedTechDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      status: "IN_PROGRESS",
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    addedTechDb.collection("dispatch_orders").doc(orderId).update({
      status: "IN_PROGRESS",
      updatedAt: validTimestamp(),
    })
  );

  // Primary owner Parvez CAN set exact finalBillBdt = 2500 BEFORE completion on both collections
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      finalBillBdt: 2500,
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    ownerDb.collection("dispatch_orders").doc(orderId).update({
      finalBillBdt: 2500,
      updatedAt: validTimestamp(),
    })
  );

  // Complete order (IN_PROGRESS -> COMPLETED)
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      status: "COMPLETED",
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    ownerDb.collection("dispatch_orders").doc(orderId).update({
      status: "COMPLETED",
      updatedAt: validTimestamp(),
    })
  );

  // Primary owner Parvez CAN still adjust finalBillBdt (e.g., 2800), while status remains locked at COMPLETED
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      finalBillBdt: 2800,
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    ownerDb.collection("dispatch_orders").doc(orderId).update({
      finalBillBdt: 2800,
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    ownerDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      status: "IN_PROGRESS",
      finalBillBdt: 2800,
      updatedAt: validTimestamp(),
    })
  );
});

test("Only primary provider Parvez can set and edit serviceItemBillsBdt scoped to booked serviceIds", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "customer@gmail.com", email_verified: true })
    .firestore();
  const ownerDb = testEnv
    .authenticatedContext(PROVIDER_UID, { email: PROVIDER_EMAIL, email_verified: true })
    .firestore();
  const addedTechEmail = "arif.tech@gmail.com";
  const addedTechDb = testEnv
    .authenticatedContext("uid_tech_arif", { email: addedTechEmail, email_verified: true })
    .firestore();

  await assertSucceeds(
    ownerDb.collection("approved_technicians").doc(addedTechEmail).set({
      contactKey: addedTechEmail,
      displayName: "Arif",
      rawContact: addedTechEmail,
      phoneNumber: "01748352956",
      grantedBy: PROVIDER_EMAIL,
      active: true,
      updatedAt: validTimestamp(),
    })
  );

  // Customer cannot pre-populate non-empty serviceItemBillsBdt at booking creation
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookings")
      .doc("b_item_bad_init")
      .set(validBookingPayload(ALICE_UID, { serviceItemBillsBdt: { gas_refill: 2200 } }))
  );

  const orderId = "b_itemized_1";
  const multiPayload = validBookingPayload(ALICE_UID, {
    serviceIds: ["door_gasket", "checkup"],
    serviceTitlesEn: "Door Gasket Replacement, Fridge Checkup",
    serviceTitlesBn: "ডোর রাবার (গ্যাসকেট) পরিবর্তন, ফ্রিজ সমস্যা চেকআপ",
    estimatedMinBdt: 3350,
    estimatedMaxBdt: 5350,
  });
  const userRef = aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId);
  const dispatchRef = aliceDb.collection("dispatch_orders").doc(orderId);
  await assertSucceeds(userRef.set(multiPayload));
  await assertSucceeds(dispatchRef.set(multiPayload));

  // Added technician claims order
  await assertSucceeds(
    addedTechDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      status: "CONFIRMED",
      technicianName: "Arif",
      technicianPhone: "01748352956",
      assignedTechnicianKey: addedTechEmail,
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    addedTechDb.collection("dispatch_orders").doc(orderId).update({
      status: "CONFIRMED",
      technicianName: "Arif",
      technicianPhone: "01748352956",
      assignedTechnicianKey: addedTechEmail,
      updatedAt: validTimestamp(),
    })
  );

  // Customer and added technician CANNOT set serviceItemBillsBdt
  await assertFails(
    userRef.update({
      finalBillBdt: 3500,
      serviceItemBillsBdt: { door_gasket: 3500 },
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    addedTechDb.collection("dispatch_orders").doc(orderId).update({
      finalBillBdt: 3500,
      serviceItemBillsBdt: { door_gasket: 3500 },
      updatedAt: validTimestamp(),
    })
  );

  // Primary owner Parvez CANNOT pass unknown serviceId key or out-of-range bill amount
  await assertFails(
    ownerDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      finalBillBdt: 3500,
      serviceItemBillsBdt: { unknown_service: 3500 },
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    ownerDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      finalBillBdt: 3500,
      serviceItemBillsBdt: { door_gasket: 0 },
      updatedAt: validTimestamp(),
    })
  );

  // Primary owner Parvez CAN set exact per-service charges before completion
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      finalBillBdt: 3850,
      serviceItemBillsBdt: { door_gasket: 3500, checkup: 350 },
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    ownerDb.collection("dispatch_orders").doc(orderId).update({
      finalBillBdt: 3850,
      serviceItemBillsBdt: { door_gasket: 3500, checkup: 350 },
      updatedAt: validTimestamp(),
    })
  );

  // Primary owner can still advance and complete the booking cleanly after setting per-service bills
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      status: "IN_PROGRESS",
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      status: "COMPLETED",
      completedAtMillis: Date.now(),
      updatedAt: validTimestamp(),
    })
  );
});

test("Only primary provider Parvez can update booked services and visit schedule while added technicians and customers are denied", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "customer@gmail.com", email_verified: true })
    .firestore();
  const ownerDb = testEnv
    .authenticatedContext(PROVIDER_UID, { email: PROVIDER_EMAIL, email_verified: true })
    .firestore();
  const addedTechEmail = "arif.tech@gmail.com";
  const addedTechDb = testEnv
    .authenticatedContext("uid_tech_arif", { email: addedTechEmail, email_verified: true })
    .firestore();

  await assertSucceeds(
    ownerDb.collection("approved_technicians").doc(addedTechEmail).set({
      contactKey: addedTechEmail,
      displayName: "Arif",
      rawContact: addedTechEmail,
      phoneNumber: "01748352956",
      grantedBy: PROVIDER_EMAIL,
      active: true,
      updatedAt: validTimestamp(),
    })
  );

  const orderId = "b_primary_edit_1";
  const payload = validBookingPayload(ALICE_UID);
  const userRef = aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId);
  const dispatchRef = aliceDb.collection("dispatch_orders").doc(orderId);
  await assertSucceeds(userRef.set(payload));
  await assertSucceeds(dispatchRef.set(payload));

  // Added tech claims booking -> CONFIRMED
  await assertSucceeds(
    addedTechDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update({
      status: "CONFIRMED",
      technicianName: "Arif",
      technicianPhone: "01748352956",
      assignedTechnicianKey: addedTechEmail,
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    addedTechDb.collection("dispatch_orders").doc(orderId).update({
      status: "CONFIRMED",
      technicianName: "Arif",
      technicianPhone: "01748352956",
      assignedTechnicianKey: addedTechEmail,
      updatedAt: validTimestamp(),
    })
  );

  // Added tech and customer CANNOT edit booked services or visit schedule once CONFIRMED
  await assertFails(
    addedTechDb.collection("dispatch_orders").doc(orderId).update({
      serviceIds: ["door_gasket"],
      serviceTitlesEn: "Door Gasket Replacement",
      serviceTitlesBn: "ডোর রাবার (গ্যাসকেট) পরিবর্তন",
      estimatedMinBdt: 3000,
      estimatedMaxBdt: 5000,
      serviceItemBillsBdt: {},
      finalBillBdt: 0,
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    userRef.update({
      preferredDate: "2026-12-05",
      timeSlot: "EVENING",
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    addedTechDb.collection("dispatch_orders").doc(orderId).update({
      preferredDate: "2026-12-05",
      timeSlot: "EVENING",
      updatedAt: validTimestamp(),
    })
  );

  // Primary owner Parvez CANNOT set empty serviceIds, out-of-scope bills, invalid timeSlot, or invalid date
  await assertFails(
    ownerDb.collection("dispatch_orders").doc(orderId).update({
      serviceIds: [],
      serviceTitlesEn: "None",
      serviceTitlesBn: "নেই",
      estimatedMinBdt: 0,
      estimatedMaxBdt: 0,
      serviceItemBillsBdt: {},
      finalBillBdt: 0,
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    ownerDb.collection("dispatch_orders").doc(orderId).update({
      serviceIds: ["door_gasket"],
      serviceTitlesEn: "Door Gasket Replacement",
      serviceTitlesBn: "ডোর রাবার (গ্যাসকেট) পরিবর্তন",
      estimatedMinBdt: 3000,
      estimatedMaxBdt: 5000,
      serviceItemBillsBdt: { gas_refill: 2000 },
      finalBillBdt: 2000,
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    ownerDb.collection("dispatch_orders").doc(orderId).update({
      preferredDate: "2026-12-05",
      timeSlot: "MIDNIGHT",
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    ownerDb.collection("dispatch_orders").doc(orderId).update({
      preferredDate: "26",
      timeSlot: "EVENING",
      updatedAt: validTimestamp(),
    })
  );

  // Primary owner Parvez CAN update booked services and visit schedule on both collections
  const serviceUpdates = {
    serviceIds: ["door_gasket", "checkup_diagnosis"],
    serviceTitlesEn: "Door Gasket Replacement, Fridge Checkup",
    serviceTitlesBn: "ডোর রাবার (গ্যাসকেট) পরিবর্তন, ফ্রিজ সমস্যা চেকআপ",
    estimatedMinBdt: 3350,
    estimatedMaxBdt: 5350,
    serviceItemBillsBdt: {},
    finalBillBdt: 0,
    updatedAt: validTimestamp(),
  };
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update(serviceUpdates)
  );
  await assertSucceeds(ownerDb.collection("dispatch_orders").doc(orderId).update(serviceUpdates));

  const scheduleUpdates = {
    preferredDate: "2026-12-05",
    timeSlot: "EVENING",
    updatedAt: validTimestamp(),
  };
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("bookings").doc(orderId).update(scheduleUpdates)
  );
  await assertSucceeds(ownerDb.collection("dispatch_orders").doc(orderId).update(scheduleUpdates));
});





