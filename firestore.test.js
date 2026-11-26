const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user cannot read or write events or school_schedule", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("events").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("events")
      .doc("evt_1")
      .set({
        userId: ALICE_UID,
        title: "Verifica di Matematica",
        category: "EXAM",
        startDate: "2026-11-25",
        endDate: "2026-11-25",
        allDay: false,
        startTime: "09:00",
        endTime: "11:00",
        completed: false,
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("school_schedule")
      .get()
  );
});

test("Owner can create, list, update, and delete CalendarEvent matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const eventsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("events");
  const now = new Date(Date.now() - 2000);

  // 1. Create birthday all-day event (optional startTime/endTime omitted via filterValues)
  await assertSucceeds(
    eventsCol.doc("evt_bday").set({
      userId: ALICE_UID,
      title: "Compleanno di Marco",
      category: "BIRTHDAY",
      startDate: "2026-11-24",
      endDate: "2026-11-24",
      allDay: true,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Create timed exam event (dalle 09:00 alle 11:00)
  await assertSucceeds(
    eventsCol.doc("evt_exam").set({
      userId: ALICE_UID,
      title: "Verifica di Storia",
      category: "EXAM",
      startDate: "2026-11-27",
      endDate: "2026-11-27",
      allDay: false,
      startTime: "09:00",
      endTime: "11:00",
      notes: "Capitoli 4-6",
      recurrenceLabel: "Ogni mercoledì · 1/3",
      customAlerts: "d:7@15:30|d:1@18:00|at:2026-11-26@20:00",
      attachments: '[{"id":"a1","n":"appunti.pdf","m":"application/pdf","p":"att_1.pdf","s":2048}]',
      checklist: '[{"id":"c1","t":"Ripassa capitolo 4","d":false}]',
      subject: "Storia",
      grade: 8.5,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. List user events
  await assertSucceeds(eventsCol.get());

  // 4. Partial update: toggle completed, update checklist, grade, customAlerts and attachments
  await assertSucceeds(
    eventsCol.doc("evt_exam").update({
      completed: true,
      checklist: '[{"id":"c1","t":"Ripassa capitolo 4","d":true}]',
      grade: 9.0,
      customAlerts: "NONE",
      attachments: '[{"id":"a1","n":"appunti.pdf","m":"application/pdf","p":"att_1.pdf","s":2048},{"id":"a2","n":"lavagna.jpg","m":"image/jpeg","p":"att_2.jpg","s":4096}]',
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 4b. Reject out-of-range grade
  await assertFails(
    eventsCol.doc("evt_exam").update({
      grade: 11.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 5. Reject immutable createdAt / userId modification
  await assertFails(
    eventsCol.doc("evt_exam").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // 6. Reject ghost field or @DocumentId 'id' leakage
  await assertFails(
    eventsCol.doc("evt_ghost").set({
      id: "evt_ghost",
      userId: ALICE_UID,
      title: "Bad event",
      category: "GENERAL",
      startDate: "2026-11-20",
      endDate: "2026-11-20",
      allDay: true,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 7. Reject endDate < startDate or invalid category
  await assertFails(
    eventsCol.doc("evt_bad_dates").set({
      userId: ALICE_UID,
      title: "Gita",
      category: "GENERAL",
      startDate: "2026-11-25",
      endDate: "2026-11-20",
      allDay: true,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 8. Delete own event
  await assertSucceeds(eventsCol.doc("evt_bday").delete());
});

test("Cross-user isolation: Bob cannot read, write, or delete Alice events or schedule", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const now = new Date(Date.now() - 5000);
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("events")
      .doc("alice_hw")
      .set({
        userId: ALICE_UID,
        title: "Compiti di Inglese",
        category: "HOMEWORK",
        startDate: "2026-11-21",
        endDate: "2026-11-21",
        allDay: true,
        completed: false,
        createdAt: now,
        updatedAt: now,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("events").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("events")
      .doc("alice_hw")
      .update({ completed: true, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("events")
      .doc("alice_hw")
      .delete()
  );
});

test("Owner can create and update SchoolScheduleSettings; invalid docId or bounds fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const scheduleRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("settings")
    .doc("school_schedule");
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    scheduleRef.set({
      userId: ALICE_UID,
      monEnabled: true,
      monStart: "08:15",
      monEnd: "13:20",
      tueEnabled: true,
      tueStart: "08:15",
      tueEnd: "14:15",
      wedEnabled: true,
      wedStart: "08:15",
      wedEnd: "14:15",
      thuEnabled: true,
      thuStart: "08:15",
      thuEnd: "13:20",
      friEnabled: true,
      friStart: "08:15",
      friEnd: "12:15",
      satEnabled: false,
      satStart: "08:15",
      satEnd: "12:15",
      sunEnabled: false,
      sunStart: "08:15",
      sunEnd: "12:15",
      dailyCheckInEnabled: true,
      lastCheckInDate: "",
      reminderHour: 15,
      reminderMinute: 30,
      examNotifyDays: "7,3,1",
      examNotifyHour: 15,
      examNotifyMinute: 30,
      homeworkNotifyDays: "1",
      homeworkNotifyHour: 15,
      homeworkNotifyMinute: 30,
      birthdayNotifyDays: "0",
      birthdayNotifyHour: 8,
      birthdayNotifyMinute: 30,
      generalNotifyDays: "0",
      generalNotifyHour: 8,
      generalNotifyMinute: 30,
      generalTimedMinutesBefore: 30,
      examAlertRules: "",
      homeworkAlertRules: "",
      birthdayAlertRules: "",
      generalDateAlertRules: "",
      generalTimedAlertRules: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update Friday end time, lastCheckInDate, and many custom notification defaults
  await assertSucceeds(
    scheduleRef.update({
      friEnd: "13:15",
      lastCheckInDate: "2026-11-18",
      examNotifyDays: "30,28,21,14,10,7,5,4,3,2,1,0",
      birthdayNotifyDays: "1,0",
      birthdayNotifyHour: 9,
      birthdayNotifyMinute: 0,
      generalTimedMinutesBefore: 60,
      examAlertRules: "d:30@08:00|d:14@15:30|d:7@15:30|d:7@20:00|d:1@09:00",
      generalTimedAlertRules: "m:1440|m:120|m:60|m:30|m:15|m:5|m:0",
      skippedSchoolDates: "2026-11-20,2026-11-21",
      weeklyTimetable: '[{"id":"l1","d":1,"s":"08:15","e":"09:15","sub":"Matematica","r":"2B","m":"Quaderno"}]',
      subjectTargets: '[{"sub":"Matematica","t":8.0}]',
      eveningDigestEnabled: true,
      eveningDigestHour: 20,
      eveningDigestMinute: 45,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid eveningDigestHour bounds
  await assertFails(
    scheduleRef.update({
      eveningDigestHour: 25,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject wrong setting doc ID
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("other_doc")
      .get()
  );

  // Reject invalid time format
  await assertFails(
    scheduleRef.update({
      monEnd: "25:99",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid examNotifyDays format
  await assertFails(
    scheduleRef.update({
      examNotifyDays: "abc",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid skippedSchoolDates format
  await assertFails(
    scheduleRef.update({
      skippedSchoolDates: "not-a-date",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
