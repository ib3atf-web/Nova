const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_ibrahim";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function baseProfile(uid, extra = {}) {
  const now = pastDate(10000);
  return {
    userId: uid,
    displayName: "User " + uid,
    preferredDialect: "LEBANESE",
    selectedVoice: "Sulafat",
    personalityMode: "BALANCED",
    proactiveEnabled: true,
    proactiveFrequency: "MEDIUM",
    afterDarkEnabled: false,
    afterDarkLevel: "OFF",
    ageVerified: false,
    themePalette: "COSMIC_VIOLET",
    speechRate: 1.0,
    memoryEnabled: true,
    createdAt: now,
    updatedAt: now,
    ...extra,
  };
}

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: "ib3atf@gmail.com",
    email_verified: true,
  });
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("app_config").doc("platform").get());
  await assertFails(unauthDb.collection("support_tickets").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get());
});

test("UserProfile: owner create, partial update, anti-escalation, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Regular user cannot self-assign ADMIN or PRO or bonusTokens on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(baseProfile(ALICE_UID, { role: "ADMIN" }))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(baseProfile(ALICE_UID, { plan: "PRO" }))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(baseProfile(ALICE_UID, { bonusTokens: 50000 }))
  );

  // Regular user can create valid FREE USER profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      baseProfile(ALICE_UID, {
        email: "alice@example.com",
        role: "USER",
        plan: "FREE",
        subscriptionStatus: "ACTIVE",
        subscriptionExpiresAtMillis: 0,
        bonusTokens: 0,
        requestsToday: 1,
        requestsDayKey: "2026-12-18",
        requestsTotal: 1,
        tokensUsedTotal: 120,
        imagesGeneratedTotal: 0,
        conversationsCount: 1,
        messagesCount: 2,
        estimatedDataBytes: 512,
        suspended: false,
        lastActiveAtMillis: Date.now() - 1000,
      })
    )
  );

  // Owner can update preferences & usage telemetry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      personalityMode: "ENERGETIC",
      requestsToday: 2,
      tokensUsedTotal: 300,
      estimatedDataBytes: 1024,
      updatedAt: pastDate(1000),
    })
  );

  // Owner CANNOT self-upgrade plan, role, bonusTokens, or unsuspend
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ plan: "ULTRA", updatedAt: pastDate(1000) })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ role: "ADMIN", updatedAt: pastDate(1000) })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ bonusTokens: 99999, updatedAt: pastDate(1000) })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ suspended: true, updatedAt: pastDate(1000) })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ isAdmin: true, updatedAt: pastDate(1000) })
  );

  // Regular user cannot list all users or read Bob
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("Admin: can bootstrap self, list users, renew PRO/ULTRA, grant bonus tokens, decrement safely by owner, and manage content", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Bootstrap admin creates ADMIN ULTRA profile
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set(
      baseProfile(ADMIN_UID, {
        email: "ib3atf@gmail.com",
        role: "ADMIN",
        plan: "ULTRA",
        subscriptionStatus: "ACTIVE",
        bonusTokens: 0,
      })
    )
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      baseProfile(ALICE_UID, {
        email: "alice@example.com",
        role: "USER",
        plan: "FREE",
        subscriptionStatus: "ACTIVE",
        subscriptionExpiresAtMillis: 0,
        bonusTokens: 0,
        suspended: false,
      })
    )
  );

  // Admin can list all users
  await assertSucceeds(adminDb.collection("users").get());

  // Admin upgrades Alice to PRO and grants 50,000 bonus tokens
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      plan: "PRO",
      subscriptionStatus: "ACTIVE",
      subscriptionExpiresAtMillis: Date.now() + 30 * 86400000,
      bonusTokens: 50000,
      updatedAt: pastDate(500),
    })
  );

  // Owner can spend (decrement) bonusTokens, NOT increase them
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bonusTokens: 49500,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bonusTokens: 60000,
      updatedAt: pastDate(300),
    })
  );

  // Admin can inspect and delete Alice's conversation for content management
  const convNow = pastDate(8000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Test Chat",
      dialect: "LEBANESE",
      lastMessagePreview: "Hi",
      messageCount: 1,
      archived: false,
      createdAt: convNow,
      updatedAt: convNow,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").delete()
  );
});

test("PlatformConfig: signed-in users can read, only admin can update with valid supportEmail", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  const validConfig = {
    supportEmail: "ib3atf@gmail.com",
    freeDailyQuestions: 5,
    freeDailyImages: 1,
    freeMonthlyTokens: 10000,
    freeMaxDataMb: 5,
    proDailyQuestions: 100,
    proDailyImages: 25,
    proMonthlyTokens: 300000,
    proMaxDataMb: 100,
    ultraDailyQuestions: 0,
    ultraDailyImages: 0,
    ultraMonthlyTokens: 2000000,
    ultraMaxDataMb: 1024,
    creatorSignature: "إنشاء ibrahim abdalfatah",
    maintenanceMessage: "",
    updatedBy: "ib3atf@gmail.com",
    updatedAt: pastDate(1000),
  };

  // Alice cannot write config
  await assertFails(aliceDb.collection("app_config").doc("platform").set(validConfig));

  // Admin cannot write invalid email
  await assertFails(
    adminDb.collection("app_config").doc("platform").set({ ...validConfig, supportEmail: "not-an-email" })
  );

  // Admin writes valid config
  await assertSucceeds(adminDb.collection("app_config").doc("platform").set(validConfig));

  // Signed-in Alice can read platform config, cannot list collection
  await assertSucceeds(aliceDb.collection("app_config").doc("platform").get());
  await assertFails(aliceDb.collection("app_config").get());
});

test("SupportTickets: user creates own ticket and queries own only; admin lists, replies, and resolves", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  const ticket = {
    userId: ALICE_UID,
    userEmail: "alice@example.com",
    userDisplayName: "Alice",
    userPlan: "FREE",
    category: "SUBSCRIPTION",
    subject: "Upgrade to PRO",
    message: "Please activate my PRO plan",
    targetEmail: "ib3atf@gmail.com",
    status: "OPEN",
    createdAt: now,
    updatedAt: now,
  };

  // Reject creating resolved or spoofed ticket
  await assertFails(
    aliceDb.collection("support_tickets").doc("t_bad1").set({ ...ticket, userId: BOB_UID })
  );
  await assertFails(
    aliceDb.collection("support_tickets").doc("t_bad2").set({ ...ticket, status: "RESOLVED" })
  );

  // Alice creates valid OPEN ticket
  await assertSucceeds(
    aliceDb.collection("support_tickets").doc("ticket_1").set(ticket)
  );

  // Alice can read own ticket via filtered query, NOT unfiltered list
  await assertSucceeds(
    aliceDb.collection("support_tickets").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("support_tickets").get());
  await assertFails(bobDb.collection("support_tickets").doc("ticket_1").get());

  // Alice cannot reply or resolve own ticket
  await assertFails(
    aliceDb.collection("support_tickets").doc("ticket_1").update({
      status: "RESOLVED",
      adminReply: "Self approved",
      updatedAt: pastDate(500),
    })
  );

  // Admin can list all tickets and reply/resolve
  await assertSucceeds(adminDb.collection("support_tickets").get());
  await assertSucceeds(
    adminDb.collection("support_tickets").doc("ticket_1").update({
      status: "RESOLVED",
      adminReply: "تم تفعيل اشتراك برو بنجاح.",
      updatedAt: pastDate(500),
    })
  );
});

test("Conversations, Memories & Reminders: owner CRUD, @DocumentId rejection, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Morning Chat",
      dialect: "LEBANESE",
      lastMessagePreview: "Ahla kifak?",
      messageCount: 1,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_2").set({
      id: "conv_2",
      userId: ALICE_UID,
      title: "Bad Payload",
      dialect: "LEBANESE",
      lastMessagePreview: "",
      messageCount: 0,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      category: "INTEREST",
      content: "Loves coffee and Kotlin",
      source: "USER_REQUEST",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_bad").set({
      userId: ALICE_UID,
      title: "Future tampered",
      dueAtMillis: Date.now() + 3600000,
      repeatRule: "NONE",
      completed: false,
      calendarSynced: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").get());
});
