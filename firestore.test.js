const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OP_ALICE = "alice_op_001";
const OP_BOB = "bob_op_002";
const SUP_UID = "sup_aniket_001";
const SUP_EMAIL = "aniketsinghdhn2@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 2000) {
  return new Date(Date.now() - ms);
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

function supervisorDb(verified = true) {
  return testEnv
    .authenticatedContext(SUP_UID, { email: SUP_EMAIL, email_verified: verified })
    .firestore();
}

async function seedAllowlist(email, status = "APPROVED") {
  const emailId = email.trim().toLowerCase();
  const ts = nowMinus();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("team_allowlist").doc(emailId).set({
      email: emailId,
      status,
      jobRole: "OPERATOR",
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users are denied across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(OP_ALICE).get());
  await assertFails(db.collection("shift_logs").get());
  await assertFails(db.collection("safety_reports").get());
  await assertFails(db.collection("compliance_checks").get());
  await assertFails(db.collection("tools").get());
  await assertFails(db.collection("dispatches").get());
});

test("User profile: operator creates own profile, cannot self-escalate, PII isolated", async () => {
  const alice = testEnv.authenticatedContext(OP_ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(OP_BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = nowMinus();

  // Valid create
  await assertSucceeds(
    alice.collection("users").doc(OP_ALICE).set({
      userId: OP_ALICE,
      displayName: "Alice Kumar",
      email: "alice@example.com",
      role: "OPERATOR",
      assignedZone: "PLANT_10KM",
      shiftPreference: "SHIFT_A",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Self-escalation to SUPERVISOR rejected
  await assertFails(
    bob.collection("users").doc(OP_BOB).set({
      userId: OP_BOB,
      displayName: "Bob Singh",
      email: "bob@example.com",
      role: "SUPERVISOR",
      assignedZone: "PLANT_10KM",
      shiftPreference: "SHIFT_A",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user PII read rejected
  await assertFails(bob.collection("users").doc(OP_ALICE).get());
  await assertFails(alice.collection("users").get());

  // Verified supervisor can read roster
  await assertSucceeds(supervisorDb(true).collection("users").get());

  // Unverified spoofed supervisor email rejected
  await assertFails(supervisorDb(false).collection("users").get());
});

test("Shift logs: operator check-in, check-out terminal lock, and aligned queries", async () => {
  await seedAllowlist("alice@example.com", "APPROVED");
  await seedAllowlist("bob@example.com", "APPROVED");
  const alice = testEnv.authenticatedContext(OP_ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(OP_BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = nowMinus();

  await assertSucceeds(
    alice.collection("shift_logs").doc("shift_1").set({
      userId: OP_ALICE,
      memberName: "Alice Kumar",
      employeeCode: "BDE-001",
      shift: "SHIFT_A",
      zone: "PLANT_10KM",
      shiftDate: "2026-12-27",
      ppeConfirmed: true,
      status: "CHECKED_IN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Operator filtered query succeeds, unfiltered fails
  await assertSucceeds(alice.collection("shift_logs").where("userId", "==", OP_ALICE).get());
  await assertFails(alice.collection("shift_logs").get());

  // Bob cannot read Alice's shift log
  await assertFails(bob.collection("shift_logs").doc("shift_1").get());

  // Alice can check out
  await assertSucceeds(
    alice.collection("shift_logs").doc("shift_1").update({
      status: "CHECKED_OUT",
      updatedAt: nowMinus(500),
    })
  );

  // Terminal lock: Alice cannot reopen checked-out shift
  await assertFails(
    alice.collection("shift_logs").doc("shift_1").update({
      status: "CHECKED_IN",
      updatedAt: nowMinus(200),
    })
  );

  // Supervisor sees all team shifts
  await assertSucceeds(supervisorDb(true).collection("shift_logs").get());
});

test("Safety reports: create, shadow-field reject, supervisor triage & close", async () => {
  await seedAllowlist("alice@example.com", "APPROVED");
  const alice = testEnv.authenticatedContext(OP_ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const ts = nowMinus();

  // Valid near miss report
  await assertSucceeds(
    alice.collection("safety_reports").doc("rep_1").set({
      userId: OP_ALICE,
      reporterName: "Alice Kumar",
      reportType: "NEAR_MISS",
      severity: "HIGH",
      location: "Noamundi Mine",
      title: "Oil spill near charging hose",
      description: "Slippery hydraulic oil patch spotted near BMU rear ladder.",
      immediateAction: "Absorbent pads placed and area barricaded.",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost/shadow field (`id`)
  await assertFails(
    alice.collection("safety_reports").doc("rep_bad").set({
      id: "rep_bad",
      userId: OP_ALICE,
      reporterName: "Alice Kumar",
      reportType: "NEAR_MISS",
      severity: "LOW",
      location: "Plant Bay (10 km)",
      title: "Ghost ID",
      description: "Should fail because @DocumentId id is forbidden.",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("safety_reports").doc("rep_future").set({
      userId: OP_ALICE,
      reporterName: "Alice Kumar",
      reportType: "NEAR_MISS",
      severity: "LOW",
      location: "Plant Bay (10 km)",
      title: "Future TS",
      description: "Should fail because timestamp is in the future.",
      status: "OPEN",
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Operator cannot close own report directly
  await assertFails(
    alice.collection("safety_reports").doc("rep_1").update({
      status: "CLOSED",
      updatedAt: nowMinus(500),
    })
  );

  // Verified supervisor closes report
  await assertSucceeds(
    supervisorDb(true).collection("safety_reports").doc("rep_1").update({
      status: "CLOSED",
      supervisorNote: "Area cleaned and degreaser stock replenished.",
      updatedAt: nowMinus(500),
    })
  );
});

test("Compliance checks, Tools tagging & SME Dispatch full lifecycle", async () => {
  await seedAllowlist("alice@example.com", "APPROVED");
  const alice = testEnv.authenticatedContext(OP_ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const ts = nowMinus();

  // Compliance check
  await assertSucceeds(
    alice.collection("compliance_checks").doc("comp_1").set({
      userId: OP_ALICE,
      inspectorName: "Alice Kumar",
      category: "PESO_EXPLOSIVES",
      siteLocation: "Plant Bay (10 km)",
      permitRef: "PESO/2026-09",
      passedCount: 10,
      totalCount: 10,
      status: "COMPLIANT",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject invalid passedCount > totalCount
  await assertFails(
    alice.collection("compliance_checks").doc("comp_bad").set({
      userId: OP_ALICE,
      inspectorName: "Alice Kumar",
      category: "PESO_EXPLOSIVES",
      siteLocation: "Plant Bay (10 km)",
      passedCount: 12,
      totalCount: 10,
      status: "COMPLIANT",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Tool tagging + cycle
  await assertSucceeds(
    alice.collection("tools").doc("tool_1").set({
      userId: OP_ALICE,
      assetCode: "BD-TL-014",
      toolName: "Anti-static Charging Hose",
      category: "CHARGING_HOSE",
      tagStatus: "TAG_OK_GREEN",
      assignedSite: "Plant Bay (10 km)",
      lastInspectedBy: "Alice Kumar",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("tools").doc("tool_1").update({
      tagStatus: "LOCKED_OUT_RED",
      lastInspectedBy: "Alice Kumar",
      updatedAt: nowMinus(500),
    })
  );

  // SME Dispatch + advance + terminal lock
  await assertSucceeds(
    alice.collection("dispatches").doc("disp_1").set({
      userId: OP_ALICE,
      operatorName: "Alice Kumar",
      tripCode: "SME-0001",
      vehicleNo: "JH05-AB-1234",
      mineSite: "Noamundi Mine",
      productGrade: "SME_MATRIX",
      quantityTonnes: 12.5,
      escortVerified: true,
      status: "DISPATCHED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("dispatches").doc("disp_1").update({
      status: "DELIVERED",
      updatedAt: nowMinus(400),
    })
  );
  // Terminal lock: operator cannot modify after DELIVERED
  await assertFails(
    alice.collection("dispatches").doc("disp_1").update({
      quantityTonnes: 9.0,
      updatedAt: nowMinus(200),
    })
  );
  // Supervisor can read all collections
  await assertSucceeds(supervisorDb(true).collection("compliance_checks").get());
  await assertSucceeds(supervisorDb(true).collection("tools").get());
  await assertSucceeds(supervisorDb(true).collection("dispatches").get());
});

test("Shared OPEN safety alerts & photo proof size limits", async () => {
  await seedAllowlist("alice@example.com", "APPROVED");
  await seedAllowlist("bob@example.com", "APPROVED");
  const alice = testEnv.authenticatedContext(OP_ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(OP_BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = nowMinus();

  // Valid safety report with compact photoBase64 proof
  await assertSucceeds(
    alice.collection("safety_reports").doc("alert_open").set({
      userId: OP_ALICE,
      reporterName: "Alice Kumar",
      reportType: "UNSAFE_CONDITION",
      severity: "HIGH",
      location: "Noamundi Mine",
      title: "Loose rock overhang",
      description: "Observed fractured bench face overhang near charging ramp.",
      photoBase64: "AAAA",
      photoCaption: "Bench north corner",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Oversized photoBase64 (> 80000 chars) rejected
  await assertFails(
    alice.collection("safety_reports").doc("alert_huge").set({
      userId: OP_ALICE,
      reporterName: "Alice Kumar",
      reportType: "NEAR_MISS",
      severity: "LOW",
      location: "Plant Bay (10 km)",
      title: "Huge photo test",
      description: "Should fail because photo exceeds 80KB Base64 cap.",
      photoBase64: "A".repeat(81000),
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can query shared OPEN alerts, read Alice's OPEN alert, but CANNOT update or delete it
  await assertSucceeds(bob.collection("safety_reports").where("status", "==", "OPEN").get());
  await assertSucceeds(bob.collection("safety_reports").doc("alert_open").get());
  await assertFails(bob.collection("safety_reports").doc("alert_open").update({ title: "Tampered", updatedAt: nowMinus(200) }));
  await assertFails(bob.collection("safety_reports").doc("alert_open").delete());

  // Unfiltered safety_reports list by Bob still fails
  await assertFails(bob.collection("safety_reports").get());

  // Once supervisor closes alert, Bob can no longer read it
  await assertSucceeds(
    supervisorDb(true).collection("safety_reports").doc("alert_open").update({
      status: "CLOSED",
      updatedAt: nowMinus(200),
    })
  );
  await assertFails(bob.collection("safety_reports").doc("alert_open").get());
});

test("Blast reports (GRN/Invoice) & Manpower records (PF/ESI/No-Dues/FnF) isolation & validation", async () => {
  await seedAllowlist("alice@example.com", "APPROVED");
  await seedAllowlist("bob@example.com", "APPROVED");
  const alice = testEnv.authenticatedContext(OP_ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(OP_BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = nowMinus();

  // Valid Blast Report with Invoice & GRN
  await assertSucceeds(
    alice.collection("blast_reports").doc("blast_1").set({
      userId: OP_ALICE,
      reporterName: "Alice Kumar",
      blastDate: "2026-12-27",
      mineSite: "Noamundi Mine",
      benchCode: "B-14",
      suppliedTonnes: 14.5,
      blastedTonnes: 14.0,
      salesTonnes: 14.0,
      saleAmountInr: 560000,
      invoiceNo: "BDE/INV/2026/089",
      grnNo: "TSL-GRN-44521",
      paymentStatus: "GRN_RECEIVED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject cross-user read of Blast report
  await assertFails(bob.collection("blast_reports").doc("blast_1").get());
  await assertSucceeds(supervisorDb(true).collection("blast_reports").get());

  // Valid Manpower record with PF/ESI & Exit FnF
  await assertSucceeds(
    alice.collection("manpower_records").doc("emp_1").set({
      userId: OP_ALICE,
      employeeName: "Ramesh Mahto",
      employeeCode: "BDE-011",
      designation: "SME Operator",
      assignedZone: "PLANT_10KM",
      payMonth: "2026-12",
      uanPfNo: "100123456789",
      esicNo: "2345678901",
      daysPresent: 26,
      totalMonthDays: 30,
      grossPayInr: 22000,
      pfContributionInr: 2640,
      esiContributionInr: 165,
      netPayInr: 19195,
      paymentStatus: "PAID",
      employmentStatus: "EXITED",
      exitDate: "2026-12-26",
      noDuesCleared: true,
      fnfStatus: "SETTLED",
      fnfAmountInr: 34500,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject cross-user read of Manpower payroll/PF/ESI
  await assertFails(bob.collection("manpower_records").doc("emp_1").get());
  await assertFails(bob.collection("manpower_records").get());
  await assertSucceeds(supervisorDb(true).collection("manpower_records").get());

  // Reject invalid daysPresent > totalMonthDays
  await assertFails(
    alice.collection("manpower_records").doc("emp_bad").set({
      userId: OP_ALICE,
      employeeName: "Invalid Attendance",
      assignedZone: "PLANT_10KM",
      payMonth: "2026-12",
      daysPresent: 32,
      totalMonthDays: 30,
      grossPayInr: 20000,
      pfContributionInr: 2400,
      esiContributionInr: 150,
      netPayInr: 17450,
      paymentStatus: "PENDING",
      employmentStatus: "ACTIVE",
      noDuesCleared: false,
      fnfStatus: "NA",
      fnfAmountInr: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Safety JCC / Mass Meeting types & Work Tasks notice flags", async () => {
  await seedAllowlist("alice@example.com", "APPROVED");
  await seedAllowlist("bob@example.com", "APPROVED");
  const alice = testEnv.authenticatedContext(OP_ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(OP_BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = nowMinus();

  // JCC and MASS_MEETING safety logs succeed
  await assertSucceeds(
    alice.collection("safety_reports").doc("jcc_1").set({
      userId: OP_ALICE,
      reporterName: "Alice Kumar",
      reportType: "JCC",
      severity: "LOW",
      location: "Noamundi Mine",
      title: "BMU Hose Coupling JCC",
      description: "Job cycle check completed with 2 operators on bench B-14.",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("safety_reports").doc("mm_1").set({
      userId: OP_ALICE,
      reporterName: "Alice Kumar",
      reportType: "MASS_MEETING",
      severity: "LOW",
      location: "Plant Bay (10 km)",
      title: "Weekly Safety Mass Meeting",
      description: "Discussed PPE compliance, earthing checks, and monsoon SOP.",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Supervisor assigns a flagged daily task to team
  await assertSucceeds(
    supervisorDb(true).collection("work_tasks").doc("task_1").set({
      userId: SUP_UID,
      assignedByName: "Aniket Singh",
      assigneeName: "Bob Singh",
      assigneeEmail: "bob@example.com",
      title: "Inspect all BMU earthing straps",
      instructions: "Check resistance and attach Green tag before dispatch.",
      frequency: "DAILY",
      priority: "HIGH",
      dueDate: "2026-12-27",
      noticeFlag: true,
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can read his flagged notice and mark status DONE, but cannot delete it
  await assertSucceeds(bob.collection("work_tasks").where("noticeFlag", "==", true).get());
  await assertSucceeds(bob.collection("work_tasks").doc("task_1").update({ status: "DONE", updatedAt: nowMinus(300) }));
  await assertFails(bob.collection("work_tasks").doc("task_1").delete());
  await assertSucceeds(supervisorDb(true).collection("work_tasks").doc("task_1").delete());
});

test("Team allowlist gate: pending/blocked denied, onboarding role & ID proof allowed, admin approves/blocks", async () => {
  const pendingUid = "eng_pending_003";
  const pendingEmail = "eng.ramesh@gmail.com";
  const pendingDb = testEnv.authenticatedContext(pendingUid, { email: pendingEmail, email_verified: true }).firestore();
  const sup = supervisorDb(true);
  const ts = nowMinus();

  // Pending user can create own onboarding profile with ENGINEER jobRole, SP No, Work Order & ID proof
  await assertSucceeds(
    pendingDb.collection("users").doc(pendingUid).set({
      userId: pendingUid,
      displayName: "Ramesh Verma",
      email: pendingEmail,
      role: "OPERATOR",
      jobRole: "ENGINEER",
      spNumber: "SP-2048",
      workOrderNo: "WO/TSL/2026/089",
      idProofType: "SP_CARD",
      idProofNumber: "SP-2048",
      profilePhotoBase64: "AAAA",
      idProofPhotoBase64: "BBBB",
      onboardingCompleted: true,
      accessStatus: "PENDING",
      assignedZone: "NOAMUNDI",
      shiftPreference: "SHIFT_A",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Pending user CANNOT self-approve accessStatus or read/write operational data
  await assertFails(
    pendingDb.collection("users").doc(pendingUid).update({
      accessStatus: "APPROVED",
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(pendingDb.collection("shift_logs").where("userId", "==", pendingUid).get());
  await assertFails(pendingDb.collection("safety_reports").where("status", "==", "OPEN").get());
  await assertFails(pendingDb.collection("team_allowlist").get());

  // Pending user CAN read their own allowlist doc (non-existent -> null)
  await assertSucceeds(pendingDb.collection("team_allowlist").doc(pendingEmail).get());

  // Non-admin CANNOT add themselves to team_allowlist
  await assertFails(
    pendingDb.collection("team_allowlist").doc(pendingEmail).set({
      email: pendingEmail,
      status: "APPROVED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin approves the user
  await assertSucceeds(
    sup.collection("team_allowlist").doc(pendingEmail).set({
      email: pendingEmail,
      displayName: "Ramesh Verma",
      jobRole: "ENGINEER",
      status: "APPROVED",
      note: "Verified SP card",
      updatedBy: SUP_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Now approved user CAN read & write operational data
  await assertSucceeds(pendingDb.collection("shift_logs").where("userId", "==", pendingUid).get());
  await assertSucceeds(
    pendingDb.collection("shift_logs").doc("shift_eng_1").set({
      userId: pendingUid,
      memberName: "Ramesh Verma",
      shift: "SHIFT_A",
      zone: "NOAMUNDI",
      shiftDate: "2026-12-27",
      ppeConfirmed: true,
      status: "CHECKED_IN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin blocks the user -> IMMEDIATELY denied access
  await assertSucceeds(
    sup.collection("team_allowlist").doc(pendingEmail).update({
      status: "BLOCKED",
      note: "Access revoked",
      updatedBy: SUP_EMAIL,
      updatedAt: nowMinus(300),
    })
  );
  await assertFails(pendingDb.collection("shift_logs").doc("shift_eng_1").get());
  await assertFails(pendingDb.collection("safety_reports").where("status", "==", "OPEN").get());
});

test("Team chat: approved members discuss & file complaints, unapproved denied, admin resolves", async () => {
  await seedAllowlist("alice@example.com", "APPROVED");
  await seedAllowlist("bob@example.com", "APPROVED");
  const alice = testEnv.authenticatedContext(OP_ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(OP_BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const outsider = testEnv.authenticatedContext("out_99", { email: "stranger@gmail.com", email_verified: true }).firestore();
  const sup = supervisorDb(true);
  const ts = nowMinus();

  // Alice posts a complaint with photo
  await assertSucceeds(
    alice.collection("team_chat").doc("msg_1").set({
      userId: OP_ALICE,
      senderName: "Alice Kumar",
      senderJobRole: "ENGINEER",
      messageType: "COMPLAINT",
      messageText: "Water drainage blocked near bay 2 hose rack.",
      photoBase64: "AAAA",
      resolved: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can read all chat messages and post a normal reply
  await assertSucceeds(bob.collection("team_chat").get());
  await assertSucceeds(
    bob.collection("team_chat").doc("msg_2").set({
      userId: OP_BOB,
      senderName: "Bob Singh",
      senderJobRole: "OPERATOR",
      messageType: "UPDATE",
      messageText: "Maintenance team informed, checking now.",
      resolved: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot edit or delete Alice's message
  await assertFails(bob.collection("team_chat").doc("msg_1").update({ messageText: "Tampered", updatedAt: nowMinus(200) }));
  await assertFails(bob.collection("team_chat").doc("msg_1").delete());

  // Unapproved outsider CANNOT read or send chat messages
  await assertFails(outsider.collection("team_chat").get());
  await assertFails(
    outsider.collection("team_chat").doc("msg_out").set({
      userId: "out_99",
      senderName: "Stranger",
      messageType: "GENERAL",
      messageText: "Hello",
      resolved: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin can reply and mark complaint resolved
  await assertSucceeds(
    sup.collection("team_chat").doc("msg_1").update({
      resolved: true,
      adminReply: "Cleared by civil team.",
      updatedAt: nowMinus(100),
    })
  );
  await assertSucceeds(sup.collection("team_chat").doc("msg_1").delete());
});



