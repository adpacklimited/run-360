const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const COACH_UID = "coach_don_123";
const OTHER_UID = "other_user_456";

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

test("Unauthenticated user cannot read or write coach data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(COACH_UID).collection("children").get());
  await assertFails(
    unauthDb.collection("users").doc(COACH_UID).collection("children").doc("c1").set({
      userId: COACH_UID,
      firstName: "Amani",
      schoolId: "s1",
      nameShareAllowed: false,
      termsStatus: "not_sent",
      active: true,
      sampleData: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Cross-user access is strictly denied", async () => {
  const coachDb = testEnv.authenticatedContext(COACH_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("children").doc("c1").set({
      userId: COACH_UID,
      firstName: "Amani",
      schoolId: "s1",
      medicalNotes: "Asthma, carries inhaler",
      nameShareAllowed: false,
      termsStatus: "not_sent",
      active: true,
      sampleData: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(otherDb.collection("users").doc(COACH_UID).collection("children").doc("c1").get());
  await assertFails(otherDb.collection("users").doc(COACH_UID).collection("children").get());
  await assertFails(
    otherDb.collection("users").doc(COACH_UID).collection("children").doc("c1").update({
      firstName: "Tampered",
      updatedAt: now,
    })
  );
});

test("Coach can create, list empty collection, and partially update child records", async () => {
  const coachDb = testEnv.authenticatedContext(COACH_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // Listing empty subcollection succeeds
  await assertSucceeds(coachDb.collection("users").doc(COACH_UID).collection("children").get());

  // Valid create payload (no @DocumentId `id` field)
  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("children").doc("child_1").set({
      userId: COACH_UID,
      firstName: "Zawadi",
      lastName: "Kamau",
      schoolId: "school_1",
      ageFallback: 11,
      squadIds: ["squad_u12"],
      parents: [{ name: "Grace Kamau", phone: "+254712345678", email: "grace@example.com" }],
      medicalNotes: "Asthma, carries inhaler",
      nameShareAllowed: false,
      termsStatus: "not_sent",
      active: true,
      sampleData: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost `id` field matching @DocumentId trap
  await assertFails(
    coachDb.collection("users").doc(COACH_UID).collection("children").doc("child_bad").set({
      id: "child_bad",
      userId: COACH_UID,
      firstName: "Bad",
      schoolId: "school_1",
      nameShareAllowed: false,
      termsStatus: "not_sent",
      active: true,
      sampleData: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("children").doc("child_1").update({
      termsStatus: "accepted",
      nameShareAllowed: true,
      termsAcceptedAtIso: "2026-12-28T08:00:00Z",
      updatedAt: updated,
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    coachDb.collection("users").doc(COACH_UID).collection("children").doc("child_1").update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject deleting real child record (sampleData == false)
  await assertFails(coachDb.collection("users").doc(COACH_UID).collection("children").doc("child_1").delete());

  // Reject tampered future timestamp
  await assertFails(
    coachDb.collection("users").doc(COACH_UID).collection("children").doc("child_future").set({
      userId: COACH_UID,
      firstName: "Future",
      schoolId: "school_1",
      nameShareAllowed: false,
      termsStatus: "not_sent",
      active: true,
      sampleData: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Sample data can be cleared; real payments are append-only", async () => {
  const coachDb = testEnv.authenticatedContext(COACH_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Real payment cannot be updated or deleted
  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("payments").doc("pay_real").set({
      userId: COACH_UID,
      childIds: ["child_1"],
      parentName: "Grace Kamau",
      amountKes: 1500,
      dateIso: "2026-12-28",
      method: "M-Pesa",
      mpesaCode: "SLK4ABC123",
      reversal: false,
      sampleData: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    coachDb.collection("users").doc(COACH_UID).collection("payments").doc("pay_real").update({
      amountKes: 500,
      updatedAt: now,
    })
  );
  await assertFails(
    coachDb.collection("users").doc(COACH_UID).collection("payments").doc("pay_real").delete()
  );

  // Reversing entry succeeds
  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("payments").doc("pay_rev").set({
      userId: COACH_UID,
      childIds: ["child_1"],
      parentName: "Grace Kamau",
      amountKes: -1500,
      dateIso: "2026-12-28",
      method: "M-Pesa",
      note: "Correction for duplicate entry",
      reversal: true,
      reversesPaymentId: "pay_real",
      sampleData: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Sample payment can be cleared by Clear test data
  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("payments").doc("pay_sample").set({
      userId: COACH_UID,
      childIds: ["child_1"],
      amountKes: 1500,
      dateIso: "2026-12-20",
      method: "Cash",
      reversal: false,
      sampleData: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("payments").doc("pay_sample").delete()
  );
});

test("Consent records and terms versions are immutable audit logs", async () => {
  const coachDb = testEnv.authenticatedContext(COACH_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("termsVersions").doc("v1").set({
      userId: COACH_UID,
      versionNumber: 1,
      text: "Starter terms for Coach Don...",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    coachDb.collection("users").doc(COACH_UID).collection("termsVersions").doc("v1").update({
      text: "Tampered",
      updatedAt: now,
    })
  );

  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("termsAcceptances").doc("acc_1").set({
      userId: COACH_UID,
      childId: "child_1",
      parentName: "Grace Kamau",
      versionId: "v1",
      versionNumber: 1,
      acceptedAtIso: "2026-12-28T08:00:00Z",
      nameShareAllowed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    coachDb.collection("users").doc(COACH_UID).collection("termsAcceptances").doc("acc_1").update({
      nameShareAllowed: true,
      updatedAt: now,
    })
  );
  await assertFails(
    coachDb.collection("users").doc(COACH_UID).collection("termsAcceptances").doc("acc_1").delete()
  );
});

test("Profile settings accept KES 1,500 per session default and reject invalid fee model", async () => {
  const coachDb = testEnv.authenticatedContext(COACH_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("profile").doc("settings").set({
      userId: COACH_UID,
      coachName: "Coach Don",
      feeModel: "PER_SESSION",
      defaultFeeKes: 1500,
      siblingDiscountType: "PERCENT",
      siblingDiscountValue: 10,
      termStartDate: "2026-09-01",
      termEndDate: "2026-12-04",
      customSessionTypes: [],
      testDataSeeded: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    coachDb.collection("users").doc(COACH_UID).collection("profile").doc("settings").update({
      feeModel: "UNKNOWN",
      updatedAt: now,
    })
  );
});

test("Structured session builder, location loop length, custom lists, and legacy sessions work securely", async () => {
  const coachDb = testEnv.authenticatedContext(COACH_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Location with loopLengthMeters
  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("locations").doc("loc_school").set({
      userId: COACH_UID,
      name: "School field",
      notes: "Grass loop",
      loopLengthMeters: 380,
      active: true,
      sampleData: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    coachDb.collection("users").doc(COACH_UID).collection("locations").doc("loc_bad").set({
      userId: COACH_UID,
      name: "Bad loop",
      loopLengthMeters: -10,
      active: true,
      sampleData: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Profile with custom warm-up/cool-down/activity lists
  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("profile").doc("settings").set({
      userId: COACH_UID,
      coachName: "RUN 360",
      feeModel: "PER_SESSION",
      defaultFeeKes: 1500,
      siblingDiscountType: "PERCENT",
      siblingDiscountValue: 10,
      customSessionTypes: [],
      customWarmupItems: ["Band walks"],
      customCooldownItems: ["Foam rolling"],
      customActivityItems: ["Mini hurdles"],
      testDataSeeded: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Full structured session
  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("sessions").doc("ses_new").set({
      userId: COACH_UID,
      dateIso: "2026-12-28",
      timeText: "16:00",
      locationId: "loc_school",
      type: "Sprints",
      warmupItems: [{ name: "Mobility drills", amount: "10", unit: "min" }],
      blocks: [
        { id: "blk_1", category: "Long", label: "2 loops", reps: 1, value: "2", unit: "loops", recovery: "Full", timed: true, note: "" },
        { id: "blk_2", category: "Sprints", label: "120 m", reps: 2, value: "120", unit: "m", recovery: "Full", timed: true, note: "" },
      ],
      activityItems: [{ name: "Relay races", amount: "2", unit: "sets" }],
      cooldownItems: [{ name: "Static stretches", amount: "5", unit: "min" }],
      loopLengthMeters: 380,
      distanceMeters: 4140,
      distanceOverrideMeters: 4200,
      mainSet: "2 loops timed; 2 x 120 m timed",
      times: [{ childId: "c1", blockId: "blk_1", effortLabel: "2 loops", distance: "2 loops", timeDisplay: "2:50", timeMs: 170000, unit: "min_sec" }],
      sampleData: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Legacy session (no new fields) continues to work
  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("sessions").doc("ses_legacy").set({
      userId: COACH_UID,
      dateIso: "2026-12-20",
      type: "Short distance",
      mainSet: "6 x 200 m",
      sampleData: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Other coach still cannot read structured session
  await assertFails(otherDb.collection("users").doc(COACH_UID).collection("sessions").doc("ses_new").get());

  // Session template with full structured lists
  await assertSucceeds(
    coachDb.collection("users").doc(COACH_UID).collection("sessionTemplates").doc("tpl_mixed").set({
      userId: COACH_UID,
      name: "Mixed loop & sprints",
      type: "Sprints",
      warmupItems: [{ name: "Mobility drills", amount: "10", unit: "min" }],
      blocks: [{ id: "b1", category: "Sprints", label: "60 m", reps: 2, value: "60", unit: "m", recovery: "Full", timed: false, note: "" }],
      activityItems: [{ name: "Core", amount: "5", unit: "min" }],
      cooldownItems: [{ name: "Walk", amount: "5", unit: "min" }],
      loopLengthMeters: 380,
      mainSet: "2 x 60 m",
      sampleData: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

