const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_A = "student_alice_01";
const STUDENT_B = "student_bob_02";
const MENTOR_1 = "mentor_raj_01";
const MENTOR_2 = "mentor_priya_02";
const HOD_CSE = "hod_cse_01";
const HOD_ECE = "hod_ece_02";
const BOOTSTRAP_ADMIN = "admin_shreyash_01";
const BOOTSTRAP_EMAIL = "shreyashnannaware236@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function futureDate(msOffset = 60000) {
  return new Date(Date.now() + msOffset);
}

function studentProfilePayload(uid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    fullName: "Alice Sharma",
    email: "alice@campus.edu",
    role: "STUDENT",
    department: "CSE",
    rollNumber: "CS2026001",
    semester: 5,
    attendancePercent: 91.5,
    cgpa: 8.75,
    availableLeaves: 20,
    usedLeaves: 0,
    assignedMentorId: "",
    assignedMentorName: "",
    hodUid: "",
    status: "ACTIVE",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function recordPayload(studentId, overrides = {}) {
  const ts = pastDate(5000);
  return {
    studentId,
    studentName: "Alice Sharma",
    department: "CSE",
    mentorId: MENTOR_1,
    hodUid: HOD_CSE,
    recordType: "MARKSHEET",
    title: "Semester 5 Mark Sheet",
    issuer: "University Exam Cell",
    semesterOrYear: "Sem 5 (2026)",
    gradeOrScore: "9.1 SGPA",
    fileName: "sem5_marksheet.pdf",
    fileMimeType: "application/pdf",
    fileSizeKb: 240,
    verificationStatus: "PENDING",
    verifiedByName: "",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function leavePayload(studentId, overrides = {}) {
  const ts = pastDate(5000);
  return {
    studentId,
    studentName: "Alice Sharma",
    studentEmail: "alice@campus.edu",
    rollNumber: "CS2026001",
    department: "CSE",
    mentorId: MENTOR_1,
    mentorName: "Prof. Raj",
    hodUid: HOD_CSE,
    leaveType: "MEDICAL",
    durationType: "FULL_DAY",
    startDate: "2026-11-28",
    endDate: "2026-11-29",
    totalDays: 2,
    reason: "Recovering from seasonal fever as advised by doctor.",
    attachmentName: "doctor_note.pdf",
    status: "PENDING_MENTOR",
    mentorDecision: "PENDING",
    mentorRemark: "",
    mentorActionBy: "",
    hodDecision: "PENDING",
    hodRemark: "",
    hodActionBy: "",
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

// 1. Unauthenticated bounds
test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(STUDENT_A).get());
  await assertFails(db.collection("users").get());
  await assertFails(db.collection("users").doc(STUDENT_A).set(studentProfilePayload(STUDENT_A)));
  await assertFails(db.collection("academic_records").get());
  await assertFails(db.collection("leave_requests").get());
  await assertFails(db.collection("mentors").get());
});

// 2. Student registration, Role Escalation block & PII isolation
test("Student can self-register as STUDENT, cannot escalate role, and cannot read other students", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A, { email: "alice@campus.edu", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(STUDENT_B, { email: "bob@campus.edu", email_verified: true }).firestore();

  // Valid Kotlin createInitialProfile payload
  await assertSucceeds(aliceDb.collection("users").doc(STUDENT_A).set(studentProfilePayload(STUDENT_A)));

  // Reject self-assigned HOD or MENTOR role on create
  await assertFails(
    bobDb.collection("users").doc(STUDENT_B).set(studentProfilePayload(STUDENT_B, { role: "HOD" }))
  );
  await assertFails(
    bobDb.collection("users").doc(STUDENT_B).set(studentProfilePayload(STUDENT_B, { role: "MENTOR" }))
  );

  // Reject ghost/shadow field & @DocumentId 'id' field
  await assertFails(
    bobDb.collection("users").doc(STUDENT_B).set(studentProfilePayload(STUDENT_B, { isVerified: true }))
  );
  await assertFails(
    bobDb.collection("users").doc(STUDENT_B).set(studentProfilePayload(STUDENT_B, { id: STUDENT_B }))
  );

  // Reject tampered future timestamp
  await assertFails(
    bobDb.collection("users").doc(STUDENT_B).set(studentProfilePayload(STUDENT_B, { createdAt: futureDate() }))
  );

  // Valid partial own-profile update (mirrors ErpRepository.updateOwnProfile)
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).update({
      fullName: "Alice K. Sharma",
      department: "IT",
      rollNumber: "IT2026001",
      semester: 6,
      updatedAt: pastDate(1000),
    })
  );

  // Reject student attempting to escalate role or fake attendance/leaves
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).update({
      role: "HOD",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).update({
      attendancePercent: 100.0,
      updatedAt: pastDate(1000),
    })
  );

  // PII Isolation: Bob cannot get or list Alice's profile
  await assertFails(bobDb.collection("users").doc(STUDENT_A).get());
  await assertFails(bobDb.collection("users").get());
});

// 3. Email Spoofing Red Team Test (unverified admin email MUST fail!)
test("Email spoofing with email_verified=false is strictly rejected", async () => {
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", { email: BOOTSTRAP_EMAIL, email_verified: false })
    .firestore();

  await assertFails(
    spoofDb.collection("users").doc("spoof_uid").set(
      studentProfilePayload("spoof_uid", { role: "HOD", hodUid: "spoof_uid" })
    )
  );
  await assertFails(spoofDb.collection("users").get());
});

// 4. Mentor & HOD scoped queries (Mentor sees ONLY assigned students; HOD sees ONLY dept students)
test("Mentor sees only assigned students; HOD sees only their department students", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STUDENT_A).set(
      studentProfilePayload(STUDENT_A, {
        assignedMentorId: MENTOR_1,
        assignedMentorName: "Prof. Raj",
        hodUid: HOD_CSE,
      })
    );
    await db.collection("users").doc(STUDENT_B).set(
      studentProfilePayload(STUDENT_B, {
        fullName: "Bob Verma",
        email: "bob@campus.edu",
        department: "ECE",
        assignedMentorId: MENTOR_2,
        assignedMentorName: "Prof. Priya",
        hodUid: HOD_ECE,
      })
    );
  });

  const mentor1Db = testEnv.authenticatedContext(MENTOR_1).firestore();
  const hodCseDb = testEnv.authenticatedContext(HOD_CSE).firestore();

  // Mentor 1 query aligned with ErpRepository.observeAssignedStudents
  await assertSucceeds(mentor1Db.collection("users").where("assignedMentorId", "==", MENTOR_1).get());
  // Mentor 1 cannot read Student B (assigned to Mentor 2) or run unfiltered list
  await assertFails(mentor1Db.collection("users").doc(STUDENT_B).get());
  await assertFails(mentor1Db.collection("users").get());
  // Mentor 1 CAN update Student A's attendance/CGPA/status
  await assertSucceeds(
    mentor1Db.collection("users").doc(STUDENT_A).update({
      attendancePercent: 89.0,
      cgpa: 8.9,
      status: "ACTIVE",
      updatedAt: pastDate(1000),
    })
  );
  // Mentor 1 CANNOT update Student B
  await assertFails(
    mentor1Db.collection("users").doc(STUDENT_B).update({
      attendancePercent: 50.0,
      updatedAt: pastDate(1000),
    })
  );

  // HOD CSE query aligned with ErpRepository.observeDepartmentStudents
  await assertSucceeds(hodCseDb.collection("users").where("hodUid", "==", HOD_CSE).get());
  // HOD CSE cannot read ECE student
  await assertFails(hodCseDb.collection("users").doc(STUDENT_B).get());
  await assertFails(hodCseDb.collection("users").get());
});

// 5. Two-Stage Leave Workflow, State Shortcutting Block & Terminal State Locking
test("Two-stage Leave Workflow: Student -> Mentor -> HOD with state-shortcutting and terminal lock", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const mentorDb = testEnv.authenticatedContext(MENTOR_1).firestore();
  const otherMentorDb = testEnv.authenticatedContext(MENTOR_2).firestore();
  const hodDb = testEnv.authenticatedContext(HOD_CSE).firestore();

  // Student applies for leave (mirrors ErpRepository.applyForLeave)
  await assertSucceeds(studentDb.collection("leave_requests").doc("leave_001").set(leavePayload(STUDENT_A)));

  // Reject student creating pre-approved leave
  await assertFails(
    studentDb.collection("leave_requests").doc("leave_002").set(
      leavePayload(STUDENT_A, { status: "APPROVED", hodDecision: "APPROVED" })
    )
  );

  // Scoped list queries succeed; unfiltered fails
  await assertSucceeds(studentDb.collection("leave_requests").where("studentId", "==", STUDENT_A).get());
  await assertSucceeds(mentorDb.collection("leave_requests").where("mentorId", "==", MENTOR_1).get());
  await assertSucceeds(hodDb.collection("leave_requests").where("hodUid", "==", HOD_CSE).get());
  await assertFails(studentDb.collection("leave_requests").get());

  // Unassigned mentor cannot read or review leave_001
  await assertFails(otherMentorDb.collection("leave_requests").doc("leave_001").get());
  await assertFails(
    otherMentorDb.collection("leave_requests").doc("leave_001").update({
      status: "MENTOR_APPROVED",
      mentorDecision: "APPROVED",
      mentorRemark: "Unauthorized",
      mentorActionBy: "Other",
      updatedAt: pastDate(1000),
    })
  );

  // State Shortcutting Attack: Assigned mentor CANNOT jump directly to APPROVED (must go to MENTOR_APPROVED)
  await assertFails(
    mentorDb.collection("leave_requests").doc("leave_001").update({
      status: "APPROVED",
      mentorDecision: "APPROVED",
      mentorRemark: "Trying to bypass HOD",
      mentorActionBy: "Prof. Raj",
      updatedAt: pastDate(1000),
    })
  );

  // Valid Mentor Recommendation: PENDING_MENTOR -> MENTOR_APPROVED
  await assertSucceeds(
    mentorDb.collection("leave_requests").doc("leave_001").update({
      status: "MENTOR_APPROVED",
      mentorDecision: "APPROVED",
      mentorRemark: "Medical proof verified; recommended.",
      mentorActionBy: "Prof. Raj",
      updatedAt: pastDate(1000),
    })
  );

  // Valid HOD Final Approval: MENTOR_APPROVED -> APPROVED
  await assertSucceeds(
    hodDb.collection("leave_requests").doc("leave_001").update({
      status: "APPROVED",
      hodDecision: "APPROVED",
      hodRemark: "Approved. Take care.",
      hodActionBy: "Dr. Deshmukh",
      updatedAt: pastDate(500),
    })
  );

  // Terminal State Locking: Neither student nor mentor nor non-admin HOD can mutate APPROVED leave
  await assertFails(
    studentDb.collection("leave_requests").doc("leave_001").update({
      reason: "Modified after approval",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    mentorDb.collection("leave_requests").doc("leave_001").update({
      status: "REJECTED",
      mentorDecision: "REJECTED",
      mentorRemark: "Late reject",
      mentorActionBy: "Prof. Raj",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(studentDb.collection("leave_requests").doc("leave_001").delete());
});

// 6. Academic Records Vault (Certificates & Mark Sheets) + Verification Lock
test("Academic Records: Student uploads PENDING, Mentor/HOD verifies, terminal lock prevents edits", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const mentorDb = testEnv.authenticatedContext(MENTOR_1).firestore();
  const strangerDb = testEnv.authenticatedContext(STUDENT_B).firestore();

  // Valid upload (omits optional null localFileUri just like Kotlin .filterValues { it != null })
  await assertSucceeds(studentDb.collection("academic_records").doc("rec_001").set(recordPayload(STUDENT_A)));

  // Reject student uploading pre-VERIFIED certificate
  await assertFails(
    studentDb.collection("academic_records").doc("rec_002").set(
      recordPayload(STUDENT_A, { verificationStatus: "VERIFIED", verifiedByName: "Fake HOD" })
    )
  );

  // Stranger cannot read or list Alice's certificates
  await assertFails(strangerDb.collection("academic_records").doc("rec_001").get());
  await assertFails(strangerDb.collection("academic_records").get());

  // Assigned Mentor verifies certificate
  await assertSucceeds(
    mentorDb.collection("academic_records").doc("rec_001").update({
      verificationStatus: "VERIFIED",
      verifiedByName: "Prof. Raj",
      updatedAt: pastDate(500),
    })
  );

  // Terminal State Lock: Student cannot edit or delete after VERIFIED
  await assertFails(
    studentDb.collection("academic_records").doc("rec_001").update({
      gradeOrScore: "10.0 SGPA",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(studentDb.collection("academic_records").doc("rec_001").delete());
});

// 7. Persisted Gemini AI Chat subcollection & Verified Bootstrap Admin flows
test("User-scoped AI chat messages & verified bootstrap HOD Admin operations succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const bobDb = testEnv.authenticatedContext(STUDENT_B).firestore();
  const adminDb = testEnv
    .authenticatedContext(BOOTSTRAP_ADMIN, { email: BOOTSTRAP_EMAIL, email_verified: true })
    .firestore();

  // Empty chat subcollection list succeeds for owner, fails for other user
  await assertSucceeds(aliceDb.collection("users").doc(STUDENT_A).collection("chat_messages").get());
  await assertFails(bobDb.collection("users").doc(STUDENT_A).collection("chat_messages").get());

  // Owner can save chat turn; cannot mutate immutable history
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("chat_messages").doc("msg_1").set({
      sender: "USER",
      text: "Draft a 1-day casual leave note",
      modelName: "gemini-3.1-flash-lite",
      createdAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).collection("chat_messages").doc("msg_1").update({
      text: "Tampered",
    })
  );

  // Verified Bootstrap HOD Admin can create HOD profile and register mentors
  await assertSucceeds(
    adminDb.collection("users").doc(BOOTSTRAP_ADMIN).set(
      studentProfilePayload(BOOTSTRAP_ADMIN, {
        fullName: "Dr. Shreyash",
        email: BOOTSTRAP_EMAIL,
        role: "HOD",
        semester: 0,
        assignedMentorId: BOOTSTRAP_ADMIN,
        assignedMentorName: "Dr. Shreyash",
        hodUid: BOOTSTRAP_ADMIN,
      })
    )
  );
  await assertSucceeds(
    adminDb.collection("mentors").doc("mentor_cse_1").set({
      mentorUid: "mentor_cse_1",
      displayName: "Prof. Deshmukh",
      email: "deshmukh@campus.edu",
      department: "CSE",
      employeeId: "FAC-CSE-101",
      hodUid: BOOTSTRAP_ADMIN,
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});
