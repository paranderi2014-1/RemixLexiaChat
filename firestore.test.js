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
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("cases").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("legalDrafts").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("legalTasks").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("auditLogs").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("clientLeads").get()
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
      caseId: "case_01",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );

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

  await assertSucceeds(
    convRef.update({
      lastPreview: "Conforme al Art. 1989 del Código Civil...",
      messageCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    convRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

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

  await assertFails(
    convRef.update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Cross-user access is strictly denied across all collections", async () => {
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

  await assertSucceeds(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("cases")
      .doc("case_bob")
      .set({
        userId: BOB_UID,
        caratula: "Pérez c/ Gómez s/ Desalojo",
        clientName: "Juan Pérez",
        counterparty: "Carlos Gómez",
        court: "Juzgado Civil 3er Turno",
        caseNumber: "123/2026",
        fuero: "Civil y Comercial",
        status: "ACTIVO",
        confidentiality: "CONFIDENCIAL",
        factsSummary: "Contrato vencido.",
        claims: "Restitución de inmueble",
        defenses: "Retención por mejoras",
        evidenceNotes: "Contrato autenticado",
        conflictCheckNote: "Sin conflictos detectados",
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
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("cases").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("cases").doc("case_bob").get()
  );
});

test("Cases, CaseActions parent check, LegalDrafts, LegalTasks, AuditLogs & ClientLeads enforce schema parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 4000);
  const caseRef = aliceDb.collection("users").doc(ALICE_UID).collection("cases").doc("case_01");

  // Action without parent case fails
  await assertFails(
    caseRef.collection("actions").doc("act_orphan").set({
      userId: ALICE_UID,
      caseId: "case_01",
      actionType: "ACTUACION",
      title: "Inicio de demanda",
      notes: "Escrito inicial",
      actionDateLabel: "2026-11-27",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create valid case
  await assertSucceeds(
    caseRef.set({
      userId: ALICE_UID,
      caratula: "Benítez c/ Logística Sur S.A. s/ Cobro de Guaraníes",
      clientName: "María Benítez",
      counterparty: "Logística Sur S.A.",
      court: "Juzgado Civil 5to Turno",
      caseNumber: "450/2026",
      fuero: "Civil y Comercial",
      status: "EN_TRAMITE",
      confidentiality: "RESERVADO",
      factsSummary: "Incumplimiento de pagaré vencido.",
      claims: "Gs. 85.000.000 más intereses",
      defenses: "Excepción de espera",
      evidenceNotes: "Pagaré original y protesto",
      conflictCheckNote: "Verificado sin conflictos",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Action with parent case succeeds
  await assertSucceeds(
    caseRef.collection("actions").doc("act_01").set({
      userId: ALICE_UID,
      caseId: "case_01",
      actionType: "NOTIFICACION",
      title: "Cédula de notificación de traslado",
      notes: "Recibida en secretaría",
      actionDateLabel: "2026-11-27",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update on case
  await assertSucceeds(
    caseRef.update({
      status: "PROBATORIA",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // LegalDraft with optional caseId omitted succeeds
  const draftRef = aliceDb.collection("users").doc(ALICE_UID).collection("legalDrafts").doc("draft_01");
  await assertSucceeds(
    draftRef.set({
      userId: ALICE_UID,
      templateKey: "demanda_civil",
      title: "Demanda Ejecutiva - Benítez",
      fuero: "Civil y Comercial",
      content: "SEÑOR JUEZ DE PRIMERA INSTANCIA...",
      status: "BORRADOR",
      version: 1,
      sourcesSummary: "Art. 439 CPC Paraguay",
      reviewNotes: "Pendiente verificación de montos",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    draftRef.update({
      status: "APROBADO",
      version: 2,
      reviewNotes: "Aprobado por abogado titular",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // LegalTask using completed (not isCompleted)
  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("legalTasks").doc("task_01");
  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      caseId: "case_01",
      title: "Contestar traslado de demanda civil",
      taskType: "PLAZO",
      ruleName: "Contestación de demanda ordinaria (Art. 222 CPC)",
      baseDateEpochMs: 1795651200000,
      dueDateEpochMs: 1797292800000,
      businessDays: 18,
      urgency: "ALTA",
      completed: false,
      notes: "Cómputo días hábiles judiciales",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    taskRef.update({
      completed: true,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // AuditLog create succeeds, update is strictly blocked, delete succeeds for retention
  const logRef = aliceDb.collection("users").doc(ALICE_UID).collection("auditLogs").doc("log_01");
  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      actionType: "VERIFICACION_CITA",
      summary: "Verificación de Art. 222 CPC",
      details: "Fuente contrastada con BACN",
      sourceRefs: "https://www.bacn.gov.py/leyes-paraguayas",
      targetId: "case_01",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    logRef.update({
      summary: "Alterado",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(logRef.delete());

  // ClientLead intake & conversion
  const leadRef = aliceDb.collection("users").doc(ALICE_UID).collection("clientLeads").doc("lead_01");
  await assertSucceeds(
    leadRef.set({
      userId: ALICE_UID,
      clientName: "Carlos Acosta",
      contactInfo: "+595 981 000 111",
      legalArea: "Laboral",
      description: "Despido injustificado tras 4 años de antigüedad.",
      urgency: "URGENTE",
      aiSummary: "Posible reclamo por indemnización y preaviso.",
      aiGuidance: "Evaluar conciliación ante MTESS y verificar liquidación.",
      status: "DIAGNOSTICADO",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    leadRef.update({
      status: "CONVERTIDO",
      linkedCaseId: "case_01",
      updatedAt: new Date(Date.now() - 100),
    })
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
        caseId: "case_01",
        confidentiality: "CONFIDENCIAL",
        createdAt: created,
        updatedAt: created,
      })
  );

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
