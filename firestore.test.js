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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "ksharxindustry@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const past = (ms = 5000) => new Date(Date.now() - ms);
const future = (ms = 60000) => new Date(Date.now() + ms);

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

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoofer_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

test("Unauthenticated user: blocked from private collections, allowed public catalogue reads", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection("categories").get());
  await assertSucceeds(unauthDb.collection("skills").get());
  await assertSucceeds(unauthDb.collection("publicMentors").get());

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("enquiries").get());
  await assertFails(unauthDb.collection("bookings").get());
  await assertFails(unauthDb.collection("mentorApplications").get());
  await assertFails(unauthDb.collection("safetyReports").get());
  await assertFails(unauthDb.collection("auditLogs").get());
});

test("User profiles: owner create/read/update, blocks self-admin escalation, shadow fields, future timestamps, and cross-user reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = past(10000);

  // Valid Kotlin-mirrored create payload (no @DocumentId `id`, no null values)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Learner",
      email: "alice@example.com",
      role: "learner",
      minorFlag: false,
      guardianConsentVerified: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid owner partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice L.",
      updatedAt: past(1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: past(500) }));

  // Self-admin escalation on create denied
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob Admin Wannabe",
      role: "admin",
      minorFlag: false,
      guardianConsentVerified: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Role & guardianConsentVerified self-mutation denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: past(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      guardianConsentVerified: true,
      updatedAt: past(500),
    })
  );

  // Immutable createdAt mutation denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: past(100),
      updatedAt: past(100),
    })
  );

  // Future timestamp rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob Future",
      role: "learner",
      minorFlag: false,
      guardianConsentVerified: false,
      createdAt: future(),
      updatedAt: past(1000),
    })
  );

  // @DocumentId `id` field and shadow field rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      displayName: "Bob ID Leak",
      role: "learner",
      minorFlag: false,
      guardianConsentVerified: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob Shadow",
      role: "learner",
      minorFlag: false,
      guardianConsentVerified: false,
      isVerified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Client cannot write /admins
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set({ note: "spoof" }));
});

test("Email spoofing: unverified admin email is rejected; verified admin email succeeds", async () => {
  const spooferDb = spoofedAdminContext().firestore();
  const realAdminDb = adminContext().firestore();
  const ts = past(5000);

  await assertFails(
    spooferDb.collection("auditLogs").doc("log_1").set({
      actorEmail: ADMIN_EMAIL,
      action: "spoof_grant",
      targetLabel: "Python Beginner",
      reason: "Attempting spoofed admin access",
      createdAt: ts,
    })
  );

  await assertSucceeds(
    realAdminDb.collection("auditLogs").doc("log_1").set({
      actorEmail: ADMIN_EMAIL,
      action: "grant_approved",
      targetLabel: "Python Beginner",
      oldState: "pending",
      newState: "approved",
      reason: "Completed live practical interview rubric cleanly.",
      createdAt: ts,
    })
  );

  // Append-only auditLogs: even admin cannot update or delete
  await assertFails(realAdminDb.collection("auditLogs").doc("log_1").update({ reason: "tampered" }));
  await assertFails(realAdminDb.collection("auditLogs").doc("log_1").delete());
});

test("Exact (subject, level) approval enforcement on availabilitySlots", async () => {
  const adminDb = adminContext().firestore();
  const mentorDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = past(10000);

  // Admin creates approved grant strictly for intro-python / Beginner
  await assertSucceeds(
    adminDb.collection("mentorGrants").doc("grant_py_beg").set({
      mentorUserId: ALICE_UID,
      mentorName: "Alice Mentor",
      skillId: "intro-python",
      skillTitle: "Introduction to Python",
      level: "Beginner",
      status: "approved",
      rationale: "Passed Beginner Python practical demonstration.",
      grantedByEmail: ADMIN_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Allowed: exact matching skillId & level
  await assertSucceeds(
    mentorDb.collection("availabilitySlots").doc("slot_ok").set({
      mentorUserId: ALICE_UID,
      grantId: "grant_py_beg",
      skillId: "intro-python",
      skillTitle: "Introduction to Python",
      level: "Beginner",
      weekdayLabel: "Saturday",
      startTime: "10:00",
      endTime: "11:00",
      format: "Home",
      createdAt: past(2000),
      updatedAt: past(2000),
    })
  );

  // Rejected: wrong level (Intermediate)
  await assertFails(
    mentorDb.collection("availabilitySlots").doc("slot_wrong_level").set({
      mentorUserId: ALICE_UID,
      grantId: "grant_py_beg",
      skillId: "intro-python",
      skillTitle: "Introduction to Python",
      level: "Intermediate",
      weekdayLabel: "Saturday",
      startTime: "12:00",
      endTime: "13:00",
      format: "Home",
      createdAt: past(2000),
      updatedAt: past(2000),
    })
  );

  // Rejected: wrong subject (graphic-design)
  await assertFails(
    mentorDb.collection("availabilitySlots").doc("slot_wrong_skill").set({
      mentorUserId: ALICE_UID,
      grantId: "grant_py_beg",
      skillId: "graphic-design",
      skillTitle: "Graphic design fundamentals",
      level: "Beginner",
      weekdayLabel: "Sunday",
      startTime: "10:00",
      endTime: "11:00",
      format: "Online",
      createdAt: past(2000),
      updatedAt: past(2000),
    })
  );

  // Non-admin cannot self-approve a grant
  await assertFails(
    mentorDb.collection("mentorGrants").doc("grant_fake").set({
      mentorUserId: ALICE_UID,
      mentorName: "Alice",
      skillId: "graphic-design",
      skillTitle: "Graphic design fundamentals",
      level: "Advanced",
      status: "approved",
      rationale: "Self approved attempt",
      createdAt: past(1000),
      updatedAt: past(1000),
    })
  );
});

test("Client query alignment: owner-filtered list succeeds; unfiltered list fails", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("enquiries").doc("enq_alice").set({
      userId: ALICE_UID,
      reference: "SG-12345678",
      skillId: "intro-python",
      skillTitle: "Introduction to Python",
      learnerName: "Alice",
      contact: "alice@example.com",
      format: "online",
      status: "new",
      createdAt: past(5000),
      updatedAt: past(5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("enquiries").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("enquiries").get());
  await assertFails(bobDb.collection("enquiries").where("userId", "==", ALICE_UID).get());
});

test("Bookings: strictly demo paymentMode and terminal state locking", async () => {
  const learnerDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const mentorDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = past(8000);

  // Live paymentMode rejected
  await assertFails(
    learnerDb.collection("bookings").doc("bk_live").set({
      learnerId: ALICE_UID,
      mentorUserId: BOB_UID,
      reference: "BK-LIVE0001",
      skillId: "intro-python",
      skillTitle: "Introduction to Python",
      level: "Beginner",
      mentorName: "Bob Mentor",
      learnerName: "Alice Learner",
      format: "Online",
      slotLabel: "Sat 10:00",
      status: "requested",
      paymentMode: "live",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid demo booking
  await assertSucceeds(
    learnerDb.collection("bookings").doc("bk_demo").set({
      learnerId: ALICE_UID,
      mentorUserId: BOB_UID,
      reference: "BK-DEMO0001",
      skillId: "intro-python",
      skillTitle: "Introduction to Python",
      level: "Beginner",
      mentorName: "Bob Mentor",
      learnerName: "Alice Learner",
      format: "Online",
      slotLabel: "Sat 10:00",
      status: "requested",
      paymentMode: "demo",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Mentor completes booking
  await assertSucceeds(
    mentorDb.collection("bookings").doc("bk_demo").update({
      status: "completed",
      note: "Session finished.",
      updatedAt: past(1000),
    })
  );

  // Terminal state lock: neither learner nor mentor can reopen
  await assertFails(
    learnerDb.collection("bookings").doc("bk_demo").update({
      status: "disputed",
      updatedAt: past(500),
    })
  );
  await assertFails(
    mentorDb.collection("bookings").doc("bk_demo").update({
      status: "confirmed",
      updatedAt: past(500),
    })
  );
});

test("User subcollections: savedMentors and guardianConsents isolated by owner path wildcard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = past(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedMentors").doc("mentor_1").set({
      mentorId: "mentor_1",
      displayName: "Meera Mentor",
      city: "Jaipur",
      createdAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("savedMentors").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savedMentors").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("guardianConsents").doc("gc_1").set({
      userId: ALICE_UID,
      guardianName: "Parent Name",
      guardianContact: "parent@example.com",
      scope: "Supervised home learning sessions",
      confirmedFlag: true,
      status: "submitted",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("guardianConsents").get());
});
