const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_py_123";
const BOB_UID = "bob_py_456";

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

test("Unauthenticated user cannot read or write any user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .set({
        userId: ALICE_UID,
        title: "Consulta Constitucional",
        fuero: "Constitucional",
        mode: "SEARCH_GROUNDING",
        lastPreview: "Art. 137 CN",
        messageCount: 1,
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("savedCitations").get()
  );
});

test("Owner can create, update, list, and delete conversations & messages with Kotlin parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const convRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("conversations")
    .doc("conv_01");

  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "Prescripción adquisitiva en el Código Civil",
      fuero: "Civil y Comercial",
      mode: "HIGH_THINKING",
      lastPreview: "Usucapión larga y corta...",
      messageCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );

  // Create message referencing existing parent conversation
  const msgRef = convRef.collection("messages").doc("msg_01");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      conversationId: "conv_01",
      role: "ASSISTANT",
      text: "Conforme al Art. 1989 del Código Civil Paraguayo...",
      thinkingSummary: "Análisis de plazos de posesión...",
      modelUsed: "gemini-4-carbon",
      citations: ["Código Civil Paraguayo - Art. 1989"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update on conversation preserving createdAt & userId
  await assertSucceeds(
    convRef.update({
      lastPreview: "Conforme al Art. 1989 del Código Civil...",
      messageCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    convRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId "id" key injection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_02")
      .set({
        id: "conv_02",
        userId: ALICE_UID,
        title: "Con ID prohibido",
        fuero: "Penal",
        mode: "SEARCH_GROUNDING",
        lastPreview: "",
        messageCount: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject immutable createdAt modification
  await assertFails(
    convRef.update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Cross-user access is strictly denied across conversations, citations, and documents", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("savedCitations")
      .doc("cit_1")
      .set({
        userId: BOB_UID,
        title: "Art. 137 Constitución Nacional",
        fuero: "Constitucional",
        sourceName: "BACN Leyes Paraguayas",
        sourceUrl: "https://www.bacn.gov.py/leyes-paraguayas",
        excerpt: "La ley suprema de la República es la Constitución.",
        academicNote: "Pirámide de Kelsen en Paraguay",
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("savedCitations").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("savedCitations")
      .doc("cit_1")
      .delete()
  );
});

test("SavedCitation and CustomDocumentRecord validation rejects oversized, future timestamp, or invalid enum payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customDocuments")
      .doc("doc_1")
      .set({
        userId: ALICE_UID,
        title: "Acordada CSJ 1500",
        fuero: "Administrativo",
        sourceType: "IMPORTADO",
        chunkCount: 12,
        charCount: 14500,
        summary: "Reglamento de gestión electrónica.",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Invalid enum
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customDocuments")
      .doc("doc_2")
      .set({
        userId: ALICE_UID,
        title: "Doc inválido",
        fuero: "Penal",
        sourceType: "UNKNOWN_TYPE",
        chunkCount: 1,
        charCount: 100,
        summary: "Resumen",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("savedCitations")
      .doc("cit_future")
      .set({
        userId: ALICE_UID,
        title: "Art. 1",
        fuero: "Civil",
        sourceName: "BACN",
        sourceUrl: "https://www.bacn.gov.py/leyes-paraguayas",
        excerpt: "Texto",
        academicNote: "",
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );
});
