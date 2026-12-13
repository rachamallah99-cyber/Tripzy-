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
const CHARLIE_UID = "charlie_789";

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

test("Unauthenticated users cannot read or write any Yatra collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("trips").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("error_reports").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("trip_invites").doc("YATRA99").get());
});

test("User profile and passport entries enforce strict owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      visitedStates: ["TN"],
      wishlistStates: ["KL", "KA"],
      wishlistPlaceIds: ["tn_meenakshi"],
      preferredLanguage: "EN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      visitedStates: ["TN", "KL"],
      preferredLanguage: "TE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: now }));

  // Passport entries subcollection: owner create & list succeed, cross-user fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("passport_entries").doc("entry_1").set({
      userId: ALICE_UID,
      placeId: "tn_meenakshi",
      placeName: "Meenakshi Amman Temple",
      stateCode: "TN",
      visitDate: "2026-11-10",
      note: "Golden lotus tank at dawn",
      photoLabel: "Gopuram sunrise",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("passport_entries").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("passport_entries").get());

  // Ghost field & future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("passport_entries").doc("entry_2").set({
      id: "entry_2",
      userId: ALICE_UID,
      placeId: "tn_ooty",
      placeName: "Ooty Botanical Gardens",
      stateCode: "TN",
      visitDate: "2026-11-12",
      note: "Cool mist",
      photoLabel: "",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );
});

test("Collaborative trip lifecycle, invite join, place voting, and expense splitting", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  const tripPayload = {
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    memberNames: ["Alice"],
    inviteCode: "TN2026",
    title: "Chennai to Madurai Heritage",
    fromCity: "Chennai",
    toCity: "Madurai",
    toStateCode: "TN",
    startDate: "2026-12-20",
    days: 3,
    adults: 2,
    kids: 0,
    seniors: 1,
    budgetInr: 18000,
    travelMode: "Train",
    routePreference: "Most Scenic",
    status: "upcoming",
    interests: ["Temples", "Heritage", "Food"],
    itineraryBlocks: [
      { day: 1, timeRange: "06:30 - 08:30", title: "Meenakshi Temple Darshan", type: "place", durationMins: 120 }
    ],
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(aliceDb.collection("trips").doc("trip_1").set(tripPayload));
  await assertSucceeds(
    aliceDb.collection("trip_invites").doc("TN2026").set({
      inviteCode: "TN2026",
      tripId: "trip_1",
      ownerId: ALICE_UID,
      tripTitle: "Chennai to Madurai Heritage",
      createdAt: now,
    })
  );

  // Filtered query succeeds, unfiltered fails
  await assertSucceeds(aliceDb.collection("trips").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(aliceDb.collection("trips").get());

  // Non-member Bob cannot read trip directly, but can look up invite code and join
  await assertFails(bobDb.collection("trips").doc("trip_1").get());
  await assertSucceeds(bobDb.collection("trip_invites").doc("TN2026").get());
  await assertFails(bobDb.collection("trip_invites").get());

  await assertSucceeds(
    bobDb.collection("trips").doc("trip_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: ["Alice", "Bob"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Now Bob can read trip, vote on places, and log shared expenses
  await assertSucceeds(bobDb.collection("trips").doc("trip_1").get());
  await assertSucceeds(
    bobDb.collection("trips").doc("trip_1").collection("place_votes").doc("tn_meenakshi").set({
      tripId: "trip_1",
      placeId: "tn_meenakshi",
      placeName: "Meenakshi Amman Temple",
      memberUids: [ALICE_UID, BOB_UID],
      upvoterUids: [BOB_UID],
      downvoterUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("trips").doc("trip_1").collection("place_votes").where("memberUids", "array-contains", BOB_UID).get()
  );

  await assertSucceeds(
    bobDb.collection("trips").doc("trip_1").collection("expenses").doc("exp_1").set({
      tripId: "trip_1",
      memberUids: [ALICE_UID, BOB_UID],
      paidByUid: BOB_UID,
      paidByName: "Bob",
      title: "Madurai Filter Coffee & Tiffin",
      category: "Food",
      amountInr: 480,
      splitCount: 2,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("trips").doc("trip_1").collection("expenses").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Non-member Charlie cannot vote or add expenses
  await assertFails(
    charlieDb.collection("trips").doc("trip_1").collection("expenses").doc("exp_2").set({
      tripId: "trip_1",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      paidByUid: CHARLIE_UID,
      paidByName: "Charlie",
      title: "Fake expense",
      category: "Food",
      amountInr: 100,
      splitCount: 2,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Error reports allow owner create/read and restrict status updates to verified admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: "rachamalla.h99@gmail.com",
    email_verified: true,
  }).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: "rachamalla.h99@gmail.com",
    email_verified: false,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("error_reports").doc("rep_1").set({
      userId: ALICE_UID,
      targetType: "place",
      targetId: "tn_ooty_garden",
      targetName: "Government Botanical Garden",
      issueType: "Wrong Timing",
      details: "Gates close at 6:30 PM on weekdays during winter.",
      status: "open",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner list succeeds; unfiltered list by Bob fails
  await assertSucceeds(aliceDb.collection("error_reports").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("error_reports").get());
  await assertFails(bobDb.collection("error_reports").doc("rep_1").get());

  // Spoofed unverified admin email rejected; verified admin update succeeds
  await assertFails(
    spoofedAdminDb.collection("error_reports").doc("rep_1").update({
      status: "resolved",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("error_reports").doc("rep_1").update({
      status: "resolved",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Community places allow signed-in users to add/query public spots and restrict edits to author", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("community_places").doc("cp_1").set({
      authorUid: ALICE_UID,
      authorName: "Alice",
      visibility: "public",
      name: "Mettur Dam & Ellis Park",
      city: "Salem",
      stateCode: "TN",
      category: "Dams",
      lat: 11.7863,
      lng: 77.8008,
      timings: "09:00 AM – 06:00 PM",
      bestTimeToVisit: "Evening 04:30 PM – 06:00 PM for sunset & park breeze",
      howToReach: "52 km from Salem Junction by TNSTC bus or cab",
      historySummary: "Built across the Kaveri river in 1934, one of India's largest dams.",
      entryFeeInr: 15,
      safetyTips: "Stay inside fenced park walkways during reservoir discharge.",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered public list query succeeds; unfiltered query rejected
  await assertSucceeds(
    bobDb.collection("community_places").where("visibility", "==", "public").get()
  );
  await assertFails(bobDb.collection("community_places").get());

  // Author Alice can edit; Bob cannot edit Alice's entry
  await assertSucceeds(
    aliceDb.collection("community_places").doc("cp_1").update({
      timings: "08:30 AM – 06:00 PM",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("community_places").doc("cp_1").update({
      timings: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

