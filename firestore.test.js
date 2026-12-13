const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const MANAGER_UID = "manager_uid";
const MANAGER_EMAIL = "sandipphuyal444@gmail.com";
const PASSENGER_UID = "passenger_123";
const OTHER_UID = "other_456";
const STAFF_UID = "staff_789";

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

function managerCtx() {
  return testEnv.authenticatedContext(MANAGER_UID, {
    email: MANAGER_EMAIL,
    email_verified: true,
  });
}

function spoofedManagerCtx() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: MANAGER_EMAIL,
    email_verified: false,
  });
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("routes").get());
  await assertFails(unauthDb.collection("trips").get());
  await assertFails(unauthDb.collection("bookings").get());
  await assertFails(unauthDb.collection("customer_records").get());
  await assertFails(unauthDb.collection("vehicle_dispatches").get());
});

test("Email spoofing attack without email_verified fails manager checks", async () => {
  const spoofDb = spoofedManagerCtx().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(
    spoofDb.collection("routes").doc("ktm_jkp").set({
      origin: "Kathmandu",
      destination: "Janakpur",
      fareNpr: 1000,
      serviceHoursLabel: "5:30 AM - 3:00 PM",
      durationEstimate: "7h 30m",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(spoofDb.collection("customer_records").get());
});

test("Manager can create routes, trips, notifications, and verify staff/agent accounts", async () => {
  const mDb = managerCtx().firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    mDb.collection("routes").doc("ktm_jkp").set({
      origin: "Kathmandu",
      destination: "Janakpur",
      fareNpr: 1000,
      serviceHoursLabel: "5:30 AM - 3:00 PM",
      durationEstimate: "7h 30m",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    mDb.collection("trips").doc("trip_ktm_jkp_01").set({
      routeId: "ktm_jkp",
      origin: "Kathmandu",
      destination: "Janakpur",
      departureDate: "2026-12-13",
      departureTime: "05:30 AM",
      vehicleCapacity: 14,
      fareNpr: 1000,
      bookedSeats: [],
      blockedSeats: [],
      dispatchOrder: 1,
      status: "SCHEDULED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    mDb.collection("notifications").doc("notif_1").set({
      title: "Dashain EV Offer",
      message: "Advance booking open from Rs. 200!",
      targetAudience: "ALL",
      priority: "OFFER",
      createdByUid: MANAGER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Passenger booking enforces Rs. 200 minimum advance, trip existence, and seat append only", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("trips").doc("trip_1").set({
      routeId: "ktm_jkp",
      origin: "Kathmandu",
      destination: "Janakpur",
      departureDate: "2026-12-13",
      departureTime: "05:30 AM",
      vehicleCapacity: 11,
      fareNpr: 1000,
      bookedSeats: ["1A"],
      blockedSeats: [],
      dispatchOrder: 1,
      status: "SCHEDULED",
      createdAt: now,
      updatedAt: now,
    });
  });

  const pDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  // Fail if advance < 200
  await assertFails(
    pDb.collection("bookings").doc("bk_low").set({
      userId: PASSENGER_UID,
      pnrCode: "RBK-1001",
      tripId: "trip_1",
      routeId: "ktm_jkp",
      origin: "Kathmandu",
      destination: "Janakpur",
      departureDate: "2026-12-13",
      departureTime: "05:30 AM",
      vehicleCapacity: 11,
      seats: ["1B"],
      passengerName: "Sita Sharma",
      passengerPhone: "9841000001",
      pickupPoint: "Koteshwor",
      totalFareNpr: 1000,
      advancePaidNpr: 150,
      remainingDueNpr: 850,
      paymentMethod: "ESEWA",
      paymentReference: "ESW-99881",
      paymentStatus: "ADVANCE_PAID",
      bookingStatus: "CONFIRMED",
      bookedByRole: "PASSENGER",
      agentCommissionNpr: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Succeed with advance >= 200
  await assertSucceeds(
    pDb.collection("bookings").doc("bk_ok").set({
      userId: PASSENGER_UID,
      pnrCode: "RBK-1002",
      tripId: "trip_1",
      routeId: "ktm_jkp",
      origin: "Kathmandu",
      destination: "Janakpur",
      departureDate: "2026-12-13",
      departureTime: "05:30 AM",
      vehicleCapacity: 11,
      seats: ["1B"],
      passengerName: "Sita Sharma",
      passengerPhone: "9841000001",
      pickupPoint: "Koteshwor",
      totalFareNpr: 1000,
      advancePaidNpr: 200,
      remainingDueNpr: 800,
      paymentMethod: "ESEWA",
      paymentReference: "ESW-99882",
      paymentStatus: "ADVANCE_PAID",
      bookingStatus: "CONFIRMED",
      bookedByRole: "PASSENGER",
      agentCommissionNpr: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Passenger can append seat to trip
  await assertSucceeds(
    pDb.collection("trips").doc("trip_1").update({
      bookedSeats: ["1A", "1B"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Passenger cannot remove existing seat or alter fare
  await assertFails(
    pDb.collection("trips").doc("trip_1").update({
      bookedSeats: ["1B"],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    pDb.collection("trips").doc("trip_1").update({
      fareNpr: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Filtered query succeeds for owner, unfiltered fails for non-staff
  await assertSucceeds(
    pDb.collection("bookings").where("userId", "==", PASSENGER_UID).get()
  );
  await assertFails(pDb.collection("bookings").get());
  await assertFails(otherDb.collection("bookings").doc("bk_ok").get());
});

test("Portal application blocks self-verification; Manager can verify and issue ID/passcode", async () => {
  const now = new Date(Date.now() - 3000);
  const sDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const mDb = managerCtx().firestore();

  // Cannot self-verify or set companyId/passcode
  await assertFails(
    sDb.collection("portal_accounts").doc(STAFF_UID).set({
      userId: STAFF_UID,
      applicantName: "Ramesh Thapa",
      applicantEmail: "ramesh@example.com",
      phone: "9841223344",
      citizenshipNo: "27-01-75-1234",
      hubLocation: "Bardibas",
      role: "STAFF",
      status: "VERIFIED",
      companyId: "RBK-STF-01",
      portalPasscode: "1234",
      commissionPerTicketNpr: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Pending application succeeds
  await assertSucceeds(
    sDb.collection("portal_accounts").doc(STAFF_UID).set({
      userId: STAFF_UID,
      applicantName: "Ramesh Thapa",
      applicantEmail: "ramesh@example.com",
      phone: "9841223344",
      citizenshipNo: "27-01-75-1234",
      hubLocation: "Bardibas",
      role: "STAFF",
      status: "PENDING",
      commissionPerTicketNpr: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager verifies and issues companyId and portalPasscode
  await assertSucceeds(
    mDb.collection("portal_accounts").doc(STAFF_UID).update({
      status: "VERIFIED",
      companyId: "RBK-STF-104",
      portalPasscode: "884422",
      verifiedByUid: MANAGER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified staff can now manage vehicle_dispatches; passenger cannot
  await assertSucceeds(
    sDb.collection("vehicle_dispatches").doc("trip_1").set({
      tripId: "trip_1",
      hubLocation: "Bardibas",
      vehicleNumber: "Ba 2 Jha 4821",
      driverName: "Hari Bahadur",
      driverPhone: "9715615151",
      queueOrder: 1,
      dispatchStatus: "ORDERED",
      assignedByUid: STAFF_UID,
      assignedByName: "Ramesh Thapa",
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const pDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  await assertFails(pDb.collection("vehicle_dispatches").doc("trip_1").get());
  await assertFails(pDb.collection("vehicle_dispatches").get());
});

test("Customer records are strictly readable only by Manager", async () => {
  const now = new Date(Date.now() - 2000);
  const pDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const sDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const mDb = managerCtx().firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("portal_accounts").doc(STAFF_UID).set({
      userId: STAFF_UID,
      applicantName: "Ramesh Thapa",
      applicantEmail: "ramesh@example.com",
      phone: "9841223344",
      citizenshipNo: "27-01-75-1234",
      hubLocation: "Bardibas",
      role: "STAFF",
      status: "VERIFIED",
      companyId: "RBK-STF-104",
      portalPasscode: "884422",
      commissionPerTicketNpr: 0,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Passenger can save their record on booking with 0 discount, but CANNOT read or list it
  await assertSucceeds(
    pDb.collection("customer_records").doc("cust_9841000001").set({
      customerName: "Sita Sharma",
      customerPhone: "9841000001",
      preferredRoute: "Kathmandu -> Janakpur",
      totalBookings: 1,
      totalAdvancePaidNpr: 200,
      discountPercent: 0,
      offerNote: "Auto-saved on booking",
      createdByUid: PASSENGER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(pDb.collection("customer_records").get());
  await assertFails(pDb.collection("customer_records").doc("cust_9841000001").get());
  await assertFails(sDb.collection("customer_records").get());
  await assertFails(sDb.collection("customer_records").doc("cust_9841000001").get());

  // Only Manager can read, list, and grant discounts/offers
  await assertSucceeds(mDb.collection("customer_records").get());
  await assertSucceeds(
    mDb.collection("customer_records").doc("cust_9841000001").update({
      discountPercent: 15,
      offerNote: "15% loyal BP highway rider discount",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Official catalog trip materialization, company_settings, and rejected portal resubmission", async () => {
  const now = new Date(Date.now() - 4000);
  const pDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const sDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const mDb = managerCtx().firestore();

  // Signed-in passenger can materialize an official catalog trip with exact official fare
  await assertSucceeds(
    pDb.collection("trips").doc("ktm_jkp_20261213_0").set({
      routeId: "ktm_jkp",
      origin: "Kathmandu",
      destination: "Janakpur",
      departureDate: "2026-12-13",
      departureTime: "05:30 AM",
      vehicleCapacity: 14,
      fareNpr: 1000,
      bookedSeats: ["1A"],
      blockedSeats: [],
      dispatchOrder: 1,
      status: "SCHEDULED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Tampered fare on trip creation is rejected
  await assertFails(
    pDb.collection("trips").doc("ktm_jkp_tampered").set({
      routeId: "ktm_jkp",
      origin: "Kathmandu",
      destination: "Janakpur",
      departureDate: "2026-12-13",
      departureTime: "05:30 AM",
      vehicleCapacity: 14,
      fareNpr: 100,
      bookedSeats: ["1A"],
      blockedSeats: [],
      dispatchOrder: 1,
      status: "SCHEDULED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Company config writable only by Manager
  await assertFails(
    pDb.collection("company_settings").doc("config").set({
      apkDownloadUrl: "https://evil.example/app.apk",
      kathmanduPhones: ["9763444533"],
      bardibasPhone: "9715615151",
      janakpurPhone: "9844053863",
      updatedByUid: PASSENGER_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mDb.collection("company_settings").doc("config").set({
      apkDownloadUrl: "https://ais-pre-ko2eacns5wlzdrdnyuhicj-987313042097.asia-northeast1.run.app",
      kathmanduPhones: ["9763444533", "9864048444"],
      bardibasPhone: "9715615151",
      janakpurPhone: "9844053863",
      updatedByUid: MANAGER_UID,
      updatedAt: now,
    })
  );

  // Rejected portal applicant can resubmit back to PENDING
  await assertSucceeds(
    sDb.collection("portal_accounts").doc(STAFF_UID).set({
      userId: STAFF_UID,
      applicantName: "Suman Karki",
      applicantEmail: "suman@example.com",
      phone: "9841009988",
      citizenshipNo: "20-01-74-5566",
      hubLocation: "Sindhuli",
      role: "AGENT",
      status: "PENDING",
      commissionPerTicketNpr: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mDb.collection("portal_accounts").doc(STAFF_UID).update({
      status: "REJECTED",
      verifiedByUid: MANAGER_UID,
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    sDb.collection("portal_accounts").doc(STAFF_UID).update({
      applicantName: "Suman Karki Updated",
      status: "PENDING",
      commissionPerTicketNpr: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Reels collection allows signed-in read and Manager-only create/delete", async () => {
  const now = new Date(Date.now() - 2000);
  const pDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const mDb = managerCtx().firestore();

  await assertFails(
    pDb.collection("reels").doc("reel_1").set({
      title: "Unauthorized Reel",
      caption: "Should fail",
      videoUrl: "https://example.com/ev.mp4",
      active: true,
      createdByUid: PASSENGER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    mDb.collection("reels").doc("reel_1").set({
      title: "Royal Bijay EV Tour",
      caption: "Bardibas to Kathmandu EV Van",
      videoUrl: "https://example.com/ev.mp4",
      active: true,
      createdByUid: MANAGER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(pDb.collection("reels").get());
  await assertFails(pDb.collection("reels").doc("reel_1").delete());
  await assertSucceeds(mDb.collection("reels").doc("reel_1").delete());
});


