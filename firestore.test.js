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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validNote(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Indian Polity - Fundamental Rights",
    subject: "Polity",
    examTag: "UPSC",
    language: "EN",
    style: "HANDBOOK",
    sourceUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
    sourceChannel: "Study Hub",
    thumbnailUrl: "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
    summary: "Overview of Articles 12 to 35 in the Indian Constitution.",
    sections: [
      {
        heading: "Right to Equality",
        content: "Articles 14 to 18 guarantee equality before the law.",
        keyTerms: ["Article 14", "Rule of Law"],
        examTip: "Distinguish between equality before law and equal protection.",
        exampleTitle: "Article 15 Exception",
        exampleSteps: ["State may make special provisions"],
        exampleAnswer: "Constitutional under Article 15(4)."
      }
    ],
    flashcards: [{ question: "Which article abolishes untouchability?", answer: "Article 17" }],
    readMinutes: 6,
    bookmarked: false,
    revised: false,
    createdAt: past,
    updatedAt: past,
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

test("UserProfile allows owner create/update with PII isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("details");

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      fullName: "Aarav Sharma",
      email: "aarav@example.com",
      phoneNumber: "+919876543210",
      targetExam: "UPSC",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update phone + name succeeds
  await assertSucceeds(
    profileRef.update({
      fullName: "Aarav K. Sharma",
      phoneNumber: "+919811112222",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("profile").doc("details").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("profile").doc("details").update({
      fullName: "Hacker",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("QuizAttempt enforces bounds, rating enum, and user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("quizAttempts").doc("q1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      noteId: "note_1",
      noteTitle: "Fundamental Rights",
      totalQuestions: 10,
      correctCount: 9,
      rating: "EXCELLENT",
      createdAt: past,
    })
  );

  // Reject impossible score > totalQuestions
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quizAttempts").doc("q2").set({
      userId: ALICE_UID,
      noteId: "note_1",
      noteTitle: "Fundamental Rights",
      totalQuestions: 5,
      correctCount: 7,
      rating: "EXCELLENT",
      createdAt: past,
    })
  );

  // Reject invalid rating
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quizAttempts").doc("q3").set({
      userId: ALICE_UID,
      noteId: "note_1",
      noteTitle: "Fundamental Rights",
      totalQuestions: 5,
      correctCount: 3,
      rating: "PERFECT",
      createdAt: past,
    })
  );

  // Reject update (immutable record)
  await assertFails(ref.update({ correctCount: 10 }));

  // Reject cross-user list
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("quizAttempts").get());
});

test("StudyNote and DoubtMessage rules remain intact", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const noteRef = aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1");
  await assertSucceeds(noteRef.set(validNote(ALICE_UID)));
  await assertSucceeds(
    noteRef.update({
      bookmarked: true,
      revised: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    noteRef.collection("messages").doc("m1").set({
      role: "user",
      text: "Give MCQ",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    noteRef.collection("messages").doc("m2").set({
      role: "admin",
      text: "Hack",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("StudyTask allows owner CRUD, validates priority, blocks cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("studyTasks").doc("t1");

  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      title: "Revise Fundamental Rights",
      subject: "Polity",
      dueLabel: "Today",
      priority: "HIGH",
      done: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    taskRef.update({
      done: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("studyTasks").doc("t2").set({
      userId: ALICE_UID,
      title: "Invalid priority task",
      subject: "Maths",
      dueLabel: "Today",
      priority: "URGENT",
      done: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("studyTasks").get());
  await assertSucceeds(taskRef.delete());
});

test("ExamGoal enforces owner isolation and valid fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const goalRef = aliceDb.collection("users").doc(ALICE_UID).collection("examGoals").doc("g1");

  await assertSucceeds(
    goalRef.set({
      userId: ALICE_UID,
      examName: "UPSC Prelims",
      examDateMillis: Date.now() + 90 * 24 * 60 * 60 * 1000,
      targetScore: "120+ / 200",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("examGoals").doc("g2").set({
      userId: ALICE_UID,
      examName: "Negative date",
      examDateMillis: -1,
      targetScore: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("examGoals").doc("g1").get());
});

test("TutorMessage enforces role/mode enums and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const msgRef = aliceDb.collection("users").doc(ALICE_UID).collection("tutorMessages").doc("tm1");

  await assertSucceeds(
    msgRef.set({
      role: "user",
      mode: "HOMEWORK",
      text: "Explain Newton's second law step by step.",
      createdAt: past,
    })
  );

  await assertFails(msgRef.update({ text: "Tampered" }));

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tutorMessages").doc("tm2").set({
      role: "model",
      mode: "INVALID",
      text: "Nope",
      createdAt: past,
    })
  );
});

test("UsageQuota enforces monotonic owner counters", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const usageRef = aliceDb.collection("users").doc(ALICE_UID).collection("usage").doc("2026_12");

  await assertSucceeds(
    usageRef.set({
      userId: ALICE_UID,
      periodMonth: "2026_12",
      aiRequestsCount: 1,
      notesGenerated: 1,
      quizzesGenerated: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    usageRef.update({
      aiRequestsCount: 2,
      quizzesGenerated: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject counter decrease
  await assertFails(
    usageRef.update({
      aiRequestsCount: 0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("usage").doc("2026_12").get());
});

test("FlashcardState enforces owner isolation, parent note existence, and valid fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const noteRef = aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_fc");
  await assertSucceeds(noteRef.set(validNote(ALICE_UID)));

  const cardRef = noteRef.collection("flashcardStates").doc("card_0");
  await assertSucceeds(
    cardRef.set({
      userId: ALICE_UID,
      cardIndex: 0,
      favorite: true,
      mastered: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    cardRef.update({
      mastered: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject orphan flashcardState when parent note does not exist
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("missing_note")
      .collection("flashcardStates")
      .doc("card_0")
      .set({
        userId: ALICE_UID,
        cardIndex: 0,
        favorite: false,
        mastered: true,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject cross-user read & write
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_fc")
      .collection("flashcardStates")
      .get()
  );

  // Reject out-of-range cardIndex
  await assertFails(
    noteRef.collection("flashcardStates").doc("card_99").set({
      userId: ALICE_UID,
      cardIndex: 99,
      favorite: false,
      mastered: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(cardRef.delete());
});


