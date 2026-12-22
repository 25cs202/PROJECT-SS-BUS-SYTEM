const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_01";
const BOB_UID = "bob_uid_02";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function validBusPayload(uid, overrides = {}) {
  const ts = pastTime(3000);
  return {
    campusId: "main_campus",
    busNumber: "CB-01",
    routeId: "route_a",
    routeName: "North Express",
    driverName: "R. Kumar",
    latitude: 12.9852,
    longitude: 77.5898,
    speedKmh: 33.4,
    heading: 172.0,
    currentStopIndex: 2,
    status: "EN_ROUTE",
    delayMinutes: 1,
    etaToCollegeMinutes: 7,
    trafficWaitMinutes: 0,
    capacityPct: 68,
    reachedCollege: false,
    stuckInTraffic: false,
    liveGpsBroadcast: false,
    lastUpdatedByUid: uid,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validStopPayload(uid, overrides = {}) {
  const ts = pastTime(3000);
  return {
    campusId: "main_campus",
    name: "Vidhana Gate",
    code: "VDG",
    routeId: "route_a",
    orderIndex: 3,
    latitude: 12.9794,
    longitude: 77.5906,
    scheduledMinutesFromStart: 23,
    collegeGate: false,
    busesCrossedCount: 1,
    busesArrivingCount: 1,
    lastUpdatedByUid: uid,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validAlertPayload(uid, overrides = {}) {
  const ts = pastTime(2000);
  return {
    campusId: "main_campus",
    busId: "bus_cb03",
    busNumber: "CB-03",
    stopName: "Trinity Circle",
    severity: "MODERATE",
    predictedDelayMinutes: 7,
    message: "Slow traffic near Trinity Circle signal.",
    latitude: 12.9768,
    longitude: 77.6186,
    active: true,
    reportedByUid: uid,
    createdAt: ts,
    updatedAt: ts,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied access to all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("buses").where("campusId", "==", "main_campus").get());
  await assertFails(db.collection("stops").where("campusId", "==", "main_campus").get());
  await assertFails(db.collection("trafficAlerts").where("campusId", "==", "main_campus").get());
  await assertFails(db.collection("buses").doc("bus_cb01").set(validBusPayload(ALICE_UID)));
});

test("User profile PII is strictly isolated to owner and blocks list scraping", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@college.edu",
      displayName: "Alice",
      role: "STUDENT",
      alertsEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "DRIVER",
      preferredStopId: "stop_a2",
      updatedAt: pastTime(500),
    })
  );

  // Other user cannot read or update Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ role: "FACULTY", updatedAt: pastTime(500) }));

  // Listing /users is denied
  await assertFails(aliceDb.collection("users").get());
});

test("Tracked buses subcollection is owner-scoped and supports Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trackedBuses").doc("bus_cb01").set({
      busNumber: "CB-01",
      routeId: "route_a",
      trafficAlerts: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("trackedBuses").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("trackedBuses").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("trackedBuses").doc("bus_cb01").delete());
});

test("Campus buses enforce aligned queries, valid bounds, immutable fields, and deny delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("buses").doc("bus_cb01").set(validBusPayload(ALICE_UID)));

  // Aligned campusId list query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("buses").where("campusId", "==", "main_campus").get());
  await assertFails(bobDb.collection("buses").get());

  // Valid telemetry update succeeds
  await assertSucceeds(
    bobDb.collection("buses").doc("bus_cb01").update({
      latitude: 12.9810,
      longitude: 77.5902,
      speedKmh: 28.0,
      status: "EN_ROUTE",
      lastUpdatedByUid: BOB_UID,
      updatedAt: pastTime(500),
    })
  );

  // Reject ghost field, invalid future timestamp, out-of-range latitude, and deletes
  await assertFails(
    aliceDb.collection("buses").doc("bus_cb02").set(validBusPayload(ALICE_UID, { id: "bus_cb02" }))
  );
  await assertFails(
    aliceDb.collection("buses").doc("bus_cb01").update({
      latitude: 120.0,
      lastUpdatedByUid: ALICE_UID,
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    aliceDb.collection("buses").doc("bus_cb01").update({
      createdAt: pastTime(100),
      lastUpdatedByUid: ALICE_UID,
      updatedAt: pastTime(100),
    })
  );
  await assertFails(
    aliceDb.collection("buses").doc("bus_cb03").set(validBusPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );
  await assertFails(aliceDb.collection("buses").doc("bus_cb01").delete());
});

test("Campus stops enforce campusId filtering and reject deletes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("stops").doc("stop_a3").set(validStopPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("stops").where("campusId", "==", "main_campus").get());
  await assertFails(aliceDb.collection("stops").get());
  await assertSucceeds(
    aliceDb.collection("stops").doc("stop_a3").update({
      busesCrossedCount: 2,
      busesArrivingCount: 0,
      lastUpdatedByUid: ALICE_UID,
      updatedAt: pastTime(400),
    })
  );
  await assertFails(aliceDb.collection("stops").doc("stop_a3").delete());
});

test("Traffic alerts allow campus reporting, collaborative resolve, and owner-only delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("trafficAlerts").doc("alert_1").set(validAlertPayload(ALICE_UID)));
  await assertSucceeds(bobDb.collection("trafficAlerts").where("campusId", "==", "main_campus").get());
  await assertFails(bobDb.collection("trafficAlerts").get());

  // Bob cannot delete Alice's alert or edit message
  await assertFails(bobDb.collection("trafficAlerts").doc("alert_1").delete());
  await assertFails(
    bobDb.collection("trafficAlerts").doc("alert_1").update({
      message: "Tampered",
      updatedAt: pastTime(300),
    })
  );

  // Bob CAN mark an active alert as cleared
  await assertSucceeds(
    bobDb.collection("trafficAlerts").doc("alert_1").update({
      active: false,
      updatedAt: pastTime(200),
    })
  );

  // Alice can delete her own alert
  await assertSucceeds(aliceDb.collection("trafficAlerts").doc("alert_1").delete());
});
