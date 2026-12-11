const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_UID = "student_aarav_01";
const STUDENT2_UID = "student_priya_02";
const OWNER_UID = "owner_vikram_01";
const OWNER2_UID = "owner_neha_02";
const ADMIN_UID = "admin_naveen_01";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: "NAVEENFARKYA85@gmail.com",
    email_verified: true,
  });
}

function validStudentDoc(uid = STUDENT_UID, overrides = {}) {
  const now = pastDate();
  return {
    uid,
    role: "STUDENT",
    accountStatus: "ACTIVE",
    fullName: "Aarav Sharma",
    mobileNumber: "9876543210",
    email: "aarav@example.com",
    state: "Maharashtra",
    district: "Pune",
    city: "Pune",
    pincode: "411001",
    referralCode: "STUDY7A2K",
    usedReferralCode: "",
    firstEligiblePaymentCompleted: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validOwnerDoc(uid = OWNER_UID, overrides = {}) {
  const now = pastDate();
  return {
    uid,
    role: "OWNER",
    accountStatus: "PENDING_APPROVAL",
    fullName: "Vikram Deshmukh",
    mobileNumber: "9822001122",
    email: "vikram@library.in",
    state: "Maharashtra",
    district: "Pune",
    city: "Pune",
    pincode: "411004",
    referralCode: "",
    usedReferralCode: "",
    firstEligiblePaymentCompleted: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validLibraryDoc(ownerId = OWNER_UID, overrides = {}) {
  const now = pastDate();
  return {
    ownerId,
    ownerName: "Vikram Deshmukh",
    libraryName: "Nalanda Reading Hub",
    description: "Quiet AC reading room with dedicated cabins and high-speed Wi-Fi.",
    state: "Maharashtra",
    district: "Pune",
    city: "Pune",
    pincode: "411004",
    completeAddress: "Plot 12, FC Road, Shivajinagar, Pune",
    contactNumber: "9822001122",
    openingTime: "06:00 AM",
    closingTime: "11:00 PM",
    totalSeats: 80,
    availableSeats: 24,
    facilities: ["AC", "Wi-Fi", "Power Backup", "RO Water"],
    monthlyFee: 1200,
    hourlyFee: 30,
    coverPhotoBase64: "",
    galleryPhotosBase64: [],
    approvalStatus: "PENDING_APPROVAL",
    active: false,
    averageRating: 0,
    reviewCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validPlanDoc(libraryId = "lib_01", ownerId = OWNER_UID, overrides = {}) {
  const now = pastDate();
  return {
    libraryId,
    ownerId,
    planName: "Full-Time Monthly",
    durationType: "MONTHLY",
    durationDays: 30,
    originalPrice: 1200,
    discountAmount: 200,
    finalPrice: 1000,
    description: "Reserved seat with AC and Wi-Fi access",
    available: true,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(STUDENT_UID).get());
  await assertFails(
    unauthDb
      .collection("libraries")
      .where("approvalStatus", "==", "APPROVED")
      .where("active", "==", true)
      .get()
  );
  await assertFails(unauthDb.collection("platformConfig").doc("settings").get());
  await assertFails(unauthDb.collection("admissions").doc("adm_1").get());
});

test("Email spoofing with unverified admin email is rejected", async () => {
  const spoofAdmin = testEnv
    .authenticatedContext("spoof_uid", {
      email: "NAVEENFARKYA85@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofAdmin.collection("users").get());
  await assertFails(
    spoofAdmin.collection("platformConfig").doc("settings").set({
      manualPaymentsEnabled: true,
      upiId: "fake@upi",
      payeeName: "Spoof",
      paymentInstructions: "Pay",
      qrCodeBase64: "",
      commissionPercent: 10,
      referralSystemEnabled: true,
      referralDiscountAmount: 100,
      referralCashbackAmount: 100,
      updatedAt: pastDate(),
    })
  );
});

test("Student registration enforces role, active status, PII isolation, and blocks Admin self-assignment", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const otherStudentDb = testEnv.authenticatedContext(STUDENT2_UID).firestore();

  // Valid student registration succeeds
  await assertSucceeds(studentDb.collection("users").doc(STUDENT_UID).set(validStudentDoc()));

  // Student can update allowed profile fields
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).update({
      fullName: "Aarav K. Sharma",
      city: "Mumbai",
      updatedAt: pastDate(500),
    })
  );

  // Student cannot escalate role to ADMIN
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(500),
    })
  );

  // Student cannot register directly as ADMIN
  await assertFails(
    otherStudentDb
      .collection("users")
      .doc(STUDENT2_UID)
      .set(validStudentDoc(STUDENT2_UID, { role: "ADMIN" }))
  );

  // Another student cannot read Aarav's PII or list users
  await assertFails(otherStudentDb.collection("users").doc(STUDENT_UID).get());
  await assertFails(otherStudentDb.collection("users").get());

  // Verified Admin can list and suspend student
  const adminDb = adminContext().firestore();
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(STUDENT_UID).update({
      accountStatus: "SUSPENDED",
      updatedAt: pastDate(200),
    })
  );
});

test("Owner registration starts PENDING_APPROVAL and unapproved libraries are hidden from Student Search", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const adminDb = adminContext().firestore();

  // Owner cannot self-activate account
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).set(validOwnerDoc(OWNER_UID, { accountStatus: "ACTIVE" }))
  );
  // Owner registers PENDING_APPROVAL
  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).set(validOwnerDoc()));

  // Owner cannot create already-APPROVED library
  await assertFails(
    ownerDb
      .collection("libraries")
      .doc("lib_01")
      .set(validLibraryDoc(OWNER_UID, { approvalStatus: "APPROVED", active: true }))
  );

  // Owner creates PENDING_APPROVAL library
  await assertSucceeds(ownerDb.collection("libraries").doc("lib_01").set(validLibraryDoc()));

  // Student cannot get pending library or run unfiltered list
  await assertFails(studentDb.collection("libraries").doc("lib_01").get());
  await assertFails(studentDb.collection("libraries").get());

  // Owner can list their own library
  await assertSucceeds(
    ownerDb.collection("libraries").where("ownerId", "==", OWNER_UID).get()
  );

  // Admin approves and activates library
  await assertSucceeds(
    adminDb.collection("libraries").doc("lib_01").update({
      approvalStatus: "APPROVED",
      active: true,
      updatedAt: pastDate(500),
    })
  );

  // Student Explore query (approved + active) succeeds
  await assertSucceeds(
    studentDb
      .collection("libraries")
      .where("approvalStatus", "==", "APPROVED")
      .where("active", "==", true)
      .get()
  );
  await assertSucceeds(studentDb.collection("libraries").doc("lib_01").get());
});

test("Owner plans CRUD works for own library and blocks other owners", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const owner2Db = testEnv.authenticatedContext(OWNER2_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();

  await ownerDb.collection("libraries").doc("lib_01").set(validLibraryDoc());

  // Owner creates valid plan
  await assertSucceeds(
    ownerDb.collection("libraries").doc("lib_01").collection("plans").doc("plan_1").set(validPlanDoc())
  );

  // Other owner cannot create or delete plan in lib_01
  await assertFails(
    owner2Db
      .collection("libraries")
      .doc("lib_01")
      .collection("plans")
      .doc("plan_hack")
      .set(validPlanDoc("lib_01", OWNER2_UID))
  );
  await assertFails(
    owner2Db.collection("libraries").doc("lib_01").collection("plans").doc("plan_1").delete()
  );

  // Student can list available plans
  await assertSucceeds(
    studentDb
      .collection("libraries")
      .doc("lib_01")
      .collection("plans")
      .where("available", "==", true)
      .get()
  );
});

test("Owner bank details are isolated to that Owner and Admin only", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const owner2Db = testEnv.authenticatedContext(OWNER2_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const adminDb = adminContext().firestore();

  const bankPayload = {
    ownerId: OWNER_UID,
    accountHolderName: "Vikram Deshmukh",
    bankName: "State Bank of India",
    accountNumber: "123456789012",
    ifscCode: "SBIN0001234",
    upiId: "vikram@sbi",
    verificationStatus: "PENDING",
    adminNote: "",
    createdAt: pastDate(),
    updatedAt: pastDate(),
  };

  // Owner cannot self-verify bank details
  await assertFails(
    ownerDb
      .collection("ownerBankDetails")
      .doc(OWNER_UID)
      .set({ ...bankPayload, verificationStatus: "VERIFIED" })
  );

  // Owner submits PENDING bank details
  await assertSucceeds(ownerDb.collection("ownerBankDetails").doc(OWNER_UID).set(bankPayload));

  // Student & other owner cannot read bank details
  await assertFails(studentDb.collection("ownerBankDetails").doc(OWNER_UID).get());
  await assertFails(owner2Db.collection("ownerBankDetails").doc(OWNER_UID).get());
  await assertFails(ownerDb.collection("ownerBankDetails").get());

  // Admin can verify bank details
  await assertSucceeds(
    adminDb.collection("ownerBankDetails").doc(OWNER_UID).update({
      verificationStatus: "VERIFIED",
      adminNote: "Account verified via penny drop",
      updatedAt: pastDate(300),
    })
  );
});

test("Admission workflow blocks student self-approval, blocks owner financial tampering, and allows Admin approval & immutable payment", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const owner2Db = testEnv.authenticatedContext(OWNER2_UID).firestore();
  const adminDb = adminContext().firestore();

  await ownerDb.collection("libraries").doc("lib_01").set(validLibraryDoc());

  const now = pastDate();
  const admissionDoc = {
    studentId: STUDENT_UID,
    studentName: "Aarav Sharma",
    studentMobile: "9876543210",
    libraryId: "lib_01",
    libraryName: "Nalanda Reading Hub",
    ownerId: OWNER_UID,
    planId: "plan_1",
    planName: "Full-Time Monthly",
    planDurationType: "MONTHLY",
    planDurationDays: 30,
    originalFee: 1000,
    planDiscount: 0,
    referralCodeApplied: "",
    referrerUserId: "",
    referralDiscount: 0,
    finalPayableAmount: 1000,
    utrNumber: "",
    paymentScreenshotBase64: "",
    status: "PENDING_PAYMENT",
    adminNote: "",
    paymentProcessed: false,
    accountingMonth: "",
    createdAt: now,
    updatedAt: now,
  };

  // Student cannot create already-ACTIVE admission
  await assertFails(
    studentDb.collection("admissions").doc("adm_bad").set({ ...admissionDoc, status: "ACTIVE" })
  );

  // Student cannot self-refer
  await assertFails(
    studentDb
      .collection("admissions")
      .doc("adm_self")
      .set({ ...admissionDoc, referrerUserId: STUDENT_UID })
  );

  // Student creates PENDING_PAYMENT admission
  await assertSucceeds(studentDb.collection("admissions").doc("adm_1").set(admissionDoc));

  // Student submits payment proof -> PENDING_VERIFICATION
  await assertSucceeds(
    studentDb.collection("admissions").doc("adm_1").update({
      utrNumber: "UTR412345678901",
      paymentScreenshotBase64: "data_base64_stub",
      paymentDate: pastDate(1000),
      status: "PENDING_VERIFICATION",
      updatedAt: pastDate(500),
    })
  );

  // Student cannot approve their own payment
  await assertFails(
    studentDb.collection("admissions").doc("adm_1").update({
      status: "ACTIVE",
      paymentProcessed: true,
      updatedAt: pastDate(200),
    })
  );

  // Owner can view admission for their library and mark Cash on Counter paid/active
  await assertSucceeds(ownerDb.collection("admissions").where("ownerId", "==", OWNER_UID).get());
  await assertSucceeds(
    ownerDb.collection("admissions").doc("adm_1").update({
      status: "ACTIVE",
      paymentProcessed: true,
      utrNumber: "CASH_COUNTER",
      startDate: pastDate(500),
      expiryDate: new Date(Date.now() + 30 * 86400000),
      nextFeeDueDate: new Date(Date.now() + 30 * 86400000),
      adminNote: "Cash collected at counter",
      updatedAt: pastDate(200),
    })
  );

  // Another owner cannot view or modify admission
  await assertFails(owner2Db.collection("admissions").doc("adm_1").get());
  await assertFails(
    owner2Db.collection("admissions").doc("adm_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(100),
    })
  );

  // Admin approves admission and records immutable payment + monthly ledger
  await assertSucceeds(
    adminDb.collection("admissions").doc("adm_1").update({
      status: "ACTIVE",
      paymentProcessed: true,
      accountingMonth: "2026-12",
      startDate: pastDate(500),
      expiryDate: new Date(Date.now() + 30 * 86400000),
      nextFeeDueDate: new Date(Date.now() + 30 * 86400000),
      adminNote: "Verified UTR",
      updatedAt: pastDate(200),
    })
  );

  const paymentDoc = {
    admissionId: "adm_1",
    studentId: STUDENT_UID,
    studentName: "Aarav Sharma",
    libraryId: "lib_01",
    libraryName: "Nalanda Reading Hub",
    ownerId: OWNER_UID,
    planName: "Full-Time Monthly",
    grossFee: 1000,
    studentDiscount: 0,
    actualCollected: 1000,
    commissionPercent: 10,
    platformCommission: 100,
    ownerPayable: 900,
    referralCashbackLiability: 0,
    utrNumber: "UTR412345678901",
    paymentProvider: "MANUAL_QR",
    accountingMonth: "2026-12",
    adminNote: "Verified UTR",
    verifiedByAdminId: ADMIN_UID,
    createdAt: pastDate(200),
  };

  await assertSucceeds(adminDb.collection("payments").doc("adm_1").set(paymentDoc));

  // Payment records cannot be updated by anyone, and cannot be deleted by non-admins
  await assertFails(studentDb.collection("payments").doc("adm_1").delete());
  await assertFails(ownerDb.collection("payments").doc("adm_1").delete());
  await assertFails(
    adminDb.collection("payments").doc("adm_1").update({ ownerPayable: 500 })
  );

  // Owner can list their own payments, other owner cannot
  await assertSucceeds(ownerDb.collection("payments").where("ownerId", "==", OWNER_UID).get());
  await assertFails(owner2Db.collection("payments").doc("adm_1").get());

  // Admin can delete payment record during full Fresh Reset cleanup
  await assertSucceeds(adminDb.collection("payments").doc("adm_1").delete());
});

test("Referral codes, admin alerts, and user notifications enforce strict boundaries", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const student2Db = testEnv.authenticatedContext(STUDENT2_UID).firestore();
  const adminDb = adminContext().firestore();

  // Student registers unique referral code
  await assertSucceeds(
    studentDb.collection("referralCodes").doc("STUDY100").set({
      code: "STUDY100",
      ownerUserId: STUDENT_UID,
      ownerName: "Aarav Sharma",
      active: true,
      createdAt: pastDate(),
    })
  );

  // Second student can validate single referral code via get(), cannot overwrite it or list all
  await assertSucceeds(student2Db.collection("referralCodes").doc("STUDY100").get());
  await assertFails(student2Db.collection("referralCodes").get());
  await assertFails(
    student2Db.collection("referralCodes").doc("STUDY100").update({ ownerUserId: STUDENT2_UID })
  );

  // Student cannot self-create referral cashback record
  await assertFails(
    studentDb.collection("referrals").doc("adm_1").set({
      admissionId: "adm_1",
      referralCode: "STUDY100",
      referrerUserId: STUDENT_UID,
      referrerName: "Aarav Sharma",
      referredUserId: STUDENT2_UID,
      referredUserName: "Priya",
      studentDiscountAmount: 100,
      cashbackAmount: 100,
      cashbackStatus: "APPROVED",
      adminNote: "",
      payoutTransactionId: "",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Student can send an Admin alert (read=false), cannot read Admin alerts
  await assertSucceeds(
    studentDb.collection("adminAlerts").doc("alert_1").set({
      senderUserId: STUDENT_UID,
      title: "New Payment Proof",
      message: "Aarav submitted UTR412345678901",
      category: "NEW_PAYMENT_REQUEST",
      relatedEntityId: "adm_1",
      read: false,
      createdAt: pastDate(),
    })
  );
  await assertFails(studentDb.collection("adminAlerts").get());
  await assertSucceeds(adminDb.collection("adminAlerts").get());

  // Admin writes notification to student; student reads & marks read; other student cannot read
  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(STUDENT_UID)
      .collection("notifications")
      .doc("notif_1")
      .set({
        title: "Admission Activated",
        message: "Your Nalanda Reading Hub plan is now active!",
        category: "ADMISSION_APPROVED",
        read: false,
        relatedEntityId: "adm_1",
        createdAt: pastDate(),
      })
  );
  await assertSucceeds(
    studentDb
      .collection("users")
      .doc(STUDENT_UID)
      .collection("notifications")
      .doc("notif_1")
      .update({ read: true })
  );
  await assertFails(
    student2Db.collection("users").doc(STUDENT_UID).collection("notifications").get()
  );
});

test("Owner subscriptions enforce 1-month trial cap, block self-activation, and require Admin approval for UPI plans", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const owner2Db = testEnv.authenticatedContext(OWNER2_UID).firestore();
  const adminDb = adminContext().firestore();
  const now = pastDate();

  const trialSub = {
    ownerId: OWNER_UID,
    ownerName: "Vikram Deshmukh",
    libraryId: "lib_01",
    libraryName: "Nalanda Reading Hub",
    planType: "FREE_TRIAL",
    status: "TRIAL_ACTIVE",
    trialStartDate: now,
    trialEndDate: new Date(Date.now() + 30 * 86400000),
    lastPaymentId: "",
    lastAmountPaid: 0,
    adminNote: "",
    createdAt: now,
    updatedAt: now,
  };

  // Owner cannot forge a 1-year free trial or self-create ACTIVE subscription
  await assertFails(
    ownerDb.collection("ownerSubscriptions").doc(OWNER_UID).set({
      ...trialSub,
      trialEndDate: new Date(Date.now() + 365 * 86400000),
    })
  );
  await assertFails(
    ownerDb.collection("ownerSubscriptions").doc(OWNER_UID).set({
      ...trialSub,
      planType: "MONTHLY_499",
      status: "ACTIVE",
    })
  );

  // Valid 30-day free trial creation succeeds
  await assertSucceeds(ownerDb.collection("ownerSubscriptions").doc(OWNER_UID).set(trialSub));

  // Owner cannot self-extend or self-activate subscription
  await assertFails(
    ownerDb.collection("ownerSubscriptions").doc(OWNER_UID).update({
      status: "ACTIVE",
      subscriptionEndDate: new Date(Date.now() + 365 * 86400000),
      updatedAt: pastDate(500),
    })
  );

  // Owner submits valid Monthly 499 UPI payment
  const paymentDoc = {
    ownerId: OWNER_UID,
    ownerName: "Vikram Deshmukh",
    libraryId: "lib_01",
    libraryName: "Nalanda Reading Hub",
    planType: "MONTHLY_499",
    amount: 499,
    durationDays: 30,
    utrNumber: "UTR9988776655",
    paymentScreenshotBase64: "base64_stub",
    status: "PENDING_VERIFICATION",
    adminNote: "",
    verifiedByAdminId: "",
    createdAt: pastDate(500),
    updatedAt: pastDate(500),
  };

  // Tampered zero price or self-approved status is blocked
  await assertFails(
    ownerDb.collection("subscriptionPayments").doc("subpay_bad").set({
      ...paymentDoc,
      planType: "YEARLY_299",
      amount: 0,
      durationDays: 365,
    })
  );
  await assertFails(
    ownerDb.collection("subscriptionPayments").doc("subpay_self_approved").set({
      ...paymentDoc,
      status: "APPROVED",
    })
  );

  // Valid ₹499 Monthly payment succeeds
  await assertSucceeds(ownerDb.collection("subscriptionPayments").doc("subpay_1").set(paymentDoc));

  // Owner can mark own subscription PENDING_APPROVAL referencing payment
  await assertSucceeds(
    ownerDb.collection("ownerSubscriptions").doc(OWNER_UID).update({
      status: "PENDING_APPROVAL",
      lastPaymentId: "subpay_1",
      updatedAt: pastDate(300),
    })
  );

  // Another owner cannot view subscription or payment
  await assertFails(owner2Db.collection("ownerSubscriptions").doc(OWNER_UID).get());
  await assertFails(owner2Db.collection("subscriptionPayments").doc("subpay_1").get());

  // Admin approves subscription payment and activates Owner subscription
  await assertSucceeds(
    adminDb.collection("subscriptionPayments").doc("subpay_1").update({
      status: "APPROVED",
      verifiedByAdminId: ADMIN_UID,
      adminNote: "UPI verified",
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(
    adminDb.collection("ownerSubscriptions").doc(OWNER_UID).update({
      planType: "MONTHLY_499",
      status: "ACTIVE",
      subscriptionStartDate: pastDate(100),
      subscriptionEndDate: new Date(Date.now() + 30 * 86400000),
      lastAmountPaid: 499,
      adminNote: "Approved Monthly plan",
      updatedAt: pastDate(100),
    })
  );
});

test("Owner can manually add walk-in students and Student can save exam prep studyGoals", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const student2Db = testEnv.authenticatedContext(STUDENT2_UID).firestore();

  await ownerDb.collection("libraries").doc("lib_01").set(validLibraryDoc());

  const now = pastDate();
  await assertSucceeds(
    ownerDb.collection("admissions").doc("adm_walkin_1").set({
      studentId: "walkin_9876543210",
      studentName: "Rohan Verma",
      studentMobile: "9876543210",
      libraryId: "lib_01",
      libraryName: "Nalanda Reading Hub",
      ownerId: OWNER_UID,
      planId: "custom_monthly",
      planName: "Monthly Seat",
      planDurationType: "MONTHLY",
      planDurationDays: 30,
      originalFee: 800,
      planDiscount: 0,
      referralCodeApplied: "",
      referrerUserId: "",
      referralDiscount: 0,
      finalPayableAmount: 800,
      utrNumber: "CASH_COUNTER",
      paymentScreenshotBase64: "",
      paymentDate: now,
      status: "ACTIVE",
      startDate: now,
      expiryDate: new Date(Date.now() + 30 * 86400000),
      nextFeeDueDate: new Date(Date.now() + 30 * 86400000),
      adminNote: "Walk-in cash paid",
      paymentProcessed: true,
      accountingMonth: "2026-12",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student saves own exam prep & daily study goal
  const goalDoc = {
    userId: STUDENT_UID,
    targetExam: "MP Police",
    selectedSubject: "MP GK",
    language: "Hindi",
    dailyGoalMinutes: 240,
    dailyQuizTarget: 20,
    todayDateKey: "2026-12-09",
    todayStudiedMinutes: 45,
    todayQuizzesCompleted: 5,
    todayCorrectAnswers: 4,
    totalQuizzesAttempted: 5,
    totalCorrectAnswers: 4,
    updatedAt: now,
  };
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).collection("studyGoals").doc("current").set(goalDoc)
  );
  // Other student cannot read or tamper with studyGoals
  await assertFails(
    student2Db.collection("users").doc(STUDENT_UID).collection("studyGoals").doc("current").get()
  );
});

test("Walk-in students can claim their Owner-added admission on login, Owners can wish birthdays, and Owners can save auto-renew preferences", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const owner2Db = testEnv.authenticatedContext(OWNER2_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID, { email: "rohan@example.com", email_verified: true }).firestore();
  const student2Db = testEnv.authenticatedContext(STUDENT2_UID, { email: "other@example.com", email_verified: true }).firestore();
  const now = pastDate();

  // Setup library + student profile with matching mobile
  await ownerDb.collection("libraries").doc("lib_01").set(validLibraryDoc());
  await studentDb.collection("users").doc(STUDENT_UID).set({
    uid: STUDENT_UID,
    role: "STUDENT",
    accountStatus: "ACTIVE",
    fullName: "Rohan Verma",
    mobileNumber: "9876543210",
    email: "rohan@example.com",
    dateOfBirth: "09-12-2002",
    state: "Madhya Pradesh",
    district: "Indore",
    city: "Indore",
    pincode: "452001",
    referralCode: "ROHAN100",
    usedReferralCode: "",
    firstEligiblePaymentCompleted: false,
    createdAt: now,
    updatedAt: now,
  });
  await student2Db.collection("users").doc(STUDENT2_UID).set({
    uid: STUDENT2_UID,
    role: "STUDENT",
    accountStatus: "ACTIVE",
    fullName: "Stranger Student",
    mobileNumber: "9000000000",
    email: "other@example.com",
    dateOfBirth: "",
    state: "Madhya Pradesh",
    district: "Indore",
    city: "Indore",
    pincode: "452001",
    referralCode: "STRANG100",
    usedReferralCode: "",
    firstEligiblePaymentCompleted: false,
    createdAt: now,
    updatedAt: now,
  });

  // Owner creates a claimable walk-in admission
  await assertSucceeds(
    ownerDb.collection("admissions").doc("adm_claimable_1").set({
      studentId: "walkin_9876543210_1234",
      studentName: "Rohan Verma",
      studentMobile: "9876543210",
      studentEmail: "rohan@example.com",
      studentDob: "09-12-2002",
      claimableByStudent: true,
      libraryId: "lib_01",
      libraryName: "Nalanda Reading Hub",
      ownerId: OWNER_UID,
      planId: "custom_monthly",
      planName: "Monthly Seat",
      planDurationType: "MONTHLY",
      planDurationDays: 30,
      originalFee: 800,
      planDiscount: 0,
      referralCodeApplied: "",
      referrerUserId: "",
      referralDiscount: 0,
      finalPayableAmount: 800,
      utrNumber: "CASH_COUNTER",
      paymentScreenshotBase64: "",
      paymentDate: now,
      status: "ACTIVE",
      startDate: now,
      expiryDate: new Date(Date.now() + 30 * 86400000),
      nextFeeDueDate: new Date(Date.now() + 30 * 86400000),
      adminNote: "Walk-in student",
      paymentProcessed: true,
      accountingMonth: "2026-12",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Stranger cannot list or claim Rohan's walk-in admission
  await assertFails(
    student2Db.collection("admissions").doc("adm_claimable_1").get()
  );
  await assertFails(
    student2Db.collection("admissions").doc("adm_claimable_1").update({
      studentId: STUDENT2_UID,
      claimableByStudent: false,
      updatedAt: pastDate(500),
    })
  );

  // Matching student can query by mobile & email and claim the admission
  await assertSucceeds(
    studentDb.collection("admissions")
      .where("claimableByStudent", "==", true)
      .where("studentMobile", "==", "9876543210")
      .get()
  );
  await assertSucceeds(
    studentDb.collection("admissions")
      .where("claimableByStudent", "==", true)
      .where("studentEmail", "==", "rohan@example.com")
      .get()
  );
  await assertSucceeds(
    studentDb.collection("admissions").doc("adm_claimable_1").update({
      studentId: STUDENT_UID,
      claimableByStudent: false,
      updatedAt: pastDate(500),
    })
  );

  // Owner can send BIRTHDAY_WISH notification to their own linked student
  await assertSucceeds(
    ownerDb.collection("users").doc(STUDENT_UID).collection("notifications").doc("bday_wish_1").set({
      title: "Happy Birthday Rohan!",
      message: "Wishing you a very Happy Birthday from Nalanda Reading Hub!",
      category: "BIRTHDAY_WISH",
      read: false,
      relatedEntityId: "adm_claimable_1",
      createdAt: pastDate(400),
    })
  );
  // Another owner cannot send birthday wish to this student
  await assertFails(
    owner2Db.collection("users").doc(STUDENT_UID).collection("notifications").doc("bday_wish_bad").set({
      title: "Spam",
      message: "Not your library",
      category: "BIRTHDAY_WISH",
      read: false,
      relatedEntityId: "adm_claimable_1",
      createdAt: pastDate(400),
    })
  );

  // Owner can submit direct-UPI subscription payment with empty screenshot and update auto-renew prefs
  await assertSucceeds(
    ownerDb.collection("ownerSubscriptions").doc(OWNER_UID).set({
      ownerId: OWNER_UID,
      ownerName: "Vikram Deshmukh",
      libraryId: "lib_01",
      libraryName: "Nalanda Reading Hub",
      planType: "FREE_TRIAL",
      status: "TRIAL_ACTIVE",
      trialStartDate: now,
      trialEndDate: new Date(Date.now() + 30 * 86400000),
      lastPaymentId: "",
      lastAmountPaid: 0,
      adminNote: "",
      preferredPlanType: "YEARLY_299",
      autoRenewReminderEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("ownerSubscriptions").doc(OWNER_UID).update({
      preferredPlanType: "MONTHLY_499",
      autoRenewReminderEnabled: true,
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    ownerDb.collection("subscriptionPayments").doc("subpay_utr_only").set({
      ownerId: OWNER_UID,
      ownerName: "Vikram Deshmukh",
      libraryId: "lib_01",
      libraryName: "Nalanda Reading Hub",
      planType: "YEARLY_299",
      amount: 3588,
      durationDays: 365,
      utrNumber: "432198765432",
      paymentScreenshotBase64: "",
      status: "PENDING_VERIFICATION",
      adminNote: "",
      verifiedByAdminId: "",
      createdAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );
});

test("Owner libraryExpenses enforces strict per-owner isolation and validates amounts and months", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const owner2Db = testEnv.authenticatedContext(OWNER2_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const now = pastDate();

  const validExpense = {
    ownerId: OWNER_UID,
    libraryId: "lib_01",
    expenseMonth: "2026-12",
    category: "RENT",
    title: "Library Building Rent",
    amount: 12000,
    note: "Paid to landlord",
    recurring: true,
    createdAt: now,
    updatedAt: now,
  };

  // Owner creates valid expense
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("libraryExpenses").doc("exp_1").set(validExpense)
  );

  // Invalid zero amount and invalid month format rejected
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).collection("libraryExpenses").doc("exp_zero").set({
      ...validExpense,
      amount: 0,
    })
  );
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).collection("libraryExpenses").doc("exp_bad_month").set({
      ...validExpense,
      expenseMonth: "Dec-2026",
    })
  );

  // Owner can list, update, and delete own expense
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("libraryExpenses").get()
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("libraryExpenses").doc("exp_1").update({
      amount: 12500,
      note: "Updated rent",
      updatedAt: pastDate(200),
    })
  );

  // Other owner & student cannot read, tamper, or delete
  await assertFails(
    owner2Db.collection("users").doc(OWNER_UID).collection("libraryExpenses").doc("exp_1").get()
  );
  await assertFails(
    studentDb.collection("users").doc(OWNER_UID).collection("libraryExpenses").get()
  );
  await assertFails(
    owner2Db.collection("users").doc(OWNER_UID).collection("libraryExpenses").doc("exp_1").delete()
  );

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("libraryExpenses").doc("exp_1").delete()
  );
});

test("Visual seatSlots allow student seat booking & privacy-safe viewing while blocking other students from overwriting", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const student2Db = testEnv.authenticatedContext(STUDENT2_UID).firestore();
  const now = pastDate();

  await ownerDb.collection("libraries").doc("lib_01").set(validLibraryDoc());

  // Student 1 reserves available seat S5 with MALE gender
  const seat5 = {
    libraryId: "lib_01",
    ownerId: OWNER_UID,
    seatNumber: 5,
    gender: "MALE",
    studentId: STUDENT_UID,
    admissionId: "adm_seat_5",
    updatedAt: now,
  };
  await assertSucceeds(
    studentDb.collection("libraries").doc("lib_01").collection("seatSlots").doc("seat_5").set(seat5)
  );

  // Student 2 can view seat map slots before booking
  await assertSucceeds(
    student2Db.collection("libraries").doc("lib_01").collection("seatSlots").get()
  );

  // Student 2 cannot overwrite or delete Student 1's booked seat
  await assertFails(
    student2Db.collection("libraries").doc("lib_01").collection("seatSlots").doc("seat_5").update({
      gender: "FEMALE",
      studentId: STUDENT2_UID,
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    student2Db.collection("libraries").doc("lib_01").collection("seatSlots").doc("seat_5").delete()
  );

  // Library Owner can reassign or release the seat
  await assertSucceeds(
    ownerDb.collection("libraries").doc("lib_01").collection("seatSlots").doc("seat_5").update({
      gender: "FEMALE",
      studentId: STUDENT2_UID,
      updatedAt: pastDate(150),
    })
  );
  await assertSucceeds(
    ownerDb.collection("libraries").doc("lib_01").collection("seatSlots").doc("seat_5").delete()
  );
});

test("Student gender, Owner referral offer config, and Student referral tracking work securely", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const student2Db = testEnv.authenticatedContext(STUDENT2_UID).firestore();
  const now = pastDate();

  // Student registers with gender and updates gender
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).set(validStudentDoc(STUDENT_UID, { gender: "MALE" }))
  );
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).update({ gender: "FEMALE", updatedAt: pastDate(200) })
  );

  // Owner creates library & configures Student Referral Program offer
  await ownerDb.collection("libraries").doc("lib_01").set(validLibraryDoc());
  await assertSucceeds(
    ownerDb.collection("libraries").doc("lib_01").update({
      referralProgramEnabled: true,
      referralRewardOffer: "Rs 100 Off Next Month Fee",
      referralRewardAmountInr: 100,
      updatedAt: pastDate(200),
    })
  );

  // Student 2 joins library using Student 1's referral code with seatNumber and gender
  await assertSucceeds(
    student2Db.collection("admissions").doc("adm_ref_1").set({
      studentId: STUDENT2_UID,
      studentName: "Priya Verma",
      studentMobile: "9876500001",
      studentGender: "FEMALE",
      seatNumber: 8,
      libraryId: "lib_01",
      libraryName: "Nalanda Reading Hub",
      ownerId: OWNER_UID,
      planId: "plan_1",
      planName: "Full-Time Monthly",
      planDurationType: "MONTHLY",
      planDurationDays: 30,
      originalFee: 1000,
      planDiscount: 0,
      referralCodeApplied: "STUDY7A2K",
      referrerUserId: STUDENT_UID,
      referredByStudentName: "Aarav Sharma",
      ownerReferralRewardStatus: "PENDING",
      referralDiscount: 0,
      finalPayableAmount: 1000,
      utrNumber: "",
      paymentScreenshotBase64: "",
      status: "PENDING_PAYMENT",
      adminNote: "",
      paymentProcessed: false,
      accountingMonth: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Referring Student 1 can list friends who joined using their code
  await assertSucceeds(
    studentDb.collection("admissions").where("referrerUserId", "==", STUDENT_UID).get()
  );

  // Owner marks referral reward given & notifies referring student
  await assertSucceeds(
    ownerDb.collection("admissions").doc("adm_ref_1").update({
      ownerReferralRewardStatus: "REWARDED",
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(STUDENT_UID).collection("notifications").doc("notif_ref_1").set({
      title: "Referral Reward Given!",
      message: "Your library owner rewarded you for referring Priya Verma.",
      category: "REFERRAL_REWARD",
      read: false,
      relatedEntityId: "adm_ref_1",
      createdAt: pastDate(100),
    })
  );
});

test("Referral Wallet: Owner credits referrer wallet on activation, Student atomically redeems 1 month & resets wallet on library switch", async () => {
  const now = pastDate(120);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(OWNER_UID).set(validOwnerDoc(OWNER_UID, { accountStatus: "ACTIVE" }));
    await db.collection("users").doc(STUDENT_UID).set(
      validStudentDoc(STUDENT_UID, {
        walletPoints: 900,
        walletLibraryId: "lib_1",
        walletLibraryName: "Nalanda Reading Hub",
        totalReferralPointsEarned: 900,
      })
    );
    await db.collection("users").doc(STUDENT2_UID).set(validStudentDoc(STUDENT2_UID, { email: "priya@example.com" }));
    await db.collection("libraries").doc("lib_1").set(
      validLibraryDoc(OWNER_UID, {
        approvalStatus: "APPROVED",
        active: true,
        monthlyFee: 1000,
        referralProgramEnabled: true,
        referralRewardAmountInr: 100,
      })
    );
  });

  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: "vikram@library.in" }).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID, { email: "aarav@example.com" }).firestore();
  const otherStudentDb = testEnv.authenticatedContext(STUDENT2_UID, { email: "priya@example.com" }).firestore();

  // Security: Student CANNOT self-inflate their own walletPoints!
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).update({
      walletPoints: 1500,
      updatedAt: pastDate(90),
    })
  );

  // Security: Unrelated student CANNOT modify another student's wallet
  await assertFails(
    otherStudentDb.collection("users").doc(STUDENT_UID).update({
      walletPoints: 1000,
      walletLibraryId: "lib_1",
      updatedAt: pastDate(90),
    })
  );

  // Owner of lib_1 CAN credit +100 Referral Points (= ₹100) to referring student's wallet
  await assertSucceeds(
    ownerDb.collection("users").doc(STUDENT_UID).update({
      walletPoints: 1000,
      totalReferralPointsEarned: 1000,
      walletLibraryId: "lib_1",
      walletLibraryName: "Nalanda Reading Hub",
      updatedAt: pastDate(80),
    })
  );

  // Security: Student CANNOT create a WALLET_REDEEM active admission without actually deducting walletPoints
  const redeemNow = pastDate(70);
  const expiry = new Date(redeemNow.getTime() + 30 * 24 * 60 * 60 * 1000);
  const validRedeemAdmission = {
    studentId: STUDENT_UID,
    studentName: "Aarav Sharma",
    studentMobile: "9876543210",
    studentEmail: "aarav@example.com",
    libraryId: "lib_1",
    libraryName: "Nalanda Reading Hub",
    ownerId: OWNER_UID,
    planId: "wallet_free_month",
    planName: "Referral Wallet Free Month",
    planDurationType: "MONTHLY",
    planDurationDays: 30,
    originalFee: 1000,
    planDiscount: 0,
    referralCodeApplied: "",
    referrerUserId: "",
    referralDiscount: 1000,
    finalPayableAmount: 0,
    paidViaWalletPoints: 1000,
    utrNumber: "WALLET_REDEEM",
    paymentScreenshotBase64: "",
    status: "ACTIVE",
    startDate: redeemNow,
    expiryDate: expiry,
    nextFeeDueDate: expiry,
    adminNote: "Redeemed via Referral Wallet (1000 pts)",
    paymentProcessed: true,
    accountingMonth: "2026-12",
    createdAt: redeemNow,
    updatedAt: redeemNow,
  };

  await assertFails(
    studentDb.collection("admissions").doc("adm_fake_redeem").set(validRedeemAdmission)
  );

  // Atomic Wallet Redemption: Student deducts 1000 pts and activates 1-Month Free Plan in one batch
  const redeemBatch = studentDb.batch();
  redeemBatch.update(studentDb.collection("users").doc(STUDENT_UID), {
    walletPoints: 0,
    updatedAt: redeemNow,
  });
  redeemBatch.set(studentDb.collection("admissions").doc("adm_wallet_redeem_1"), validRedeemAdmission);
  await assertSucceeds(redeemBatch.commit());

  // Library Switch: Student CAN reset walletPoints to 0 & clear walletLibraryId when switching libraries
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).update({
      walletPoints: 0,
      walletLibraryId: "",
      walletLibraryName: "",
      referredByLibraryId: "",
      updatedAt: pastDate(50),
    })
  );
});

test("PlatformConfig live Support WhatsApp, Email, Privacy Policy & T&C editable by Admin only", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: "naveenfarkya85@gmail.com",
      fullName: "Admin",
      createdAt: pastDate(200),
    });
    await db.collection("users").doc(STUDENT_UID).set(validStudentDoc(STUDENT_UID));
  });

  const adminDb = adminContext().firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID, { email: "aarav@example.com" }).firestore();

  // Admin can update support WhatsApp number, email, PP & T&C live
  await assertSucceeds(
    adminDb.collection("platformConfig").doc("settings").set({
      manualPaymentsEnabled: true,
      upiId: "studyspace@upi",
      payeeName: "StudySpace",
      paymentInstructions: "Scan QR and paste UTR.",
      qrCodeBase64: "",
      commissionPercent: 10,
      referralSystemEnabled: true,
      referralDiscountAmount: 100,
      referralCashbackAmount: 100,
      supportWhatsAppNumber: "919876543210",
      supportEmail: "nitinfarkya0248@gmail.com",
      privacyPolicyText: "Custom live Privacy Policy text.",
      termsText: "Custom live Terms & Conditions text.",
      privacyPolicyUrl: "https://example.com/privacy-policy.html",
      termsUrl: "https://example.com/terms.html",
      updatedAt: pastDate(40),
    })
  );

  // Student can read live config, cannot overwrite it
  await assertSucceeds(studentDb.collection("platformConfig").doc("settings").get());
  await assertFails(
    studentDb.collection("platformConfig").doc("settings").update({
      supportWhatsAppNumber: "911111111111",
      updatedAt: pastDate(30),
    })
  );
});



