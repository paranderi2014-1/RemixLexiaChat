package com.example.data.catalog

data class OfficialLegalPortal(
    val id: String,
    val title: String,
    val institution: String,
    val category: String,
    val url: String,
    val description: String
)

data class LegalTemplateSpec(
    val key: String,
    val title: String,
    val fuero: String,
    val category: String,
    val summary: String,
    val requiredFactsHint: String,
    val normativeRefs: String,
    val skeleton: String
)

enum class DeadlineDayType(val label: String) {
    HABILES("Días hábiles judiciales"),
    CORRIDOS("Días corridos")
}

data class DeadlineRuleSpec(
    val key: String,
    val title: String,
    val fuero: String,
    val codeRef: String,
    val days: Int,
    val dayType: DeadlineDayType,
    val notes: String
)

object ParaguayLegalCatalog {

    val fueros = listOf(
        "Todos",
        "Constitucional",
        "Civil y Comercial",
        "Penal",
        "Laboral",
        "Niñez y Adolescencia",
        "Administrativo"
    )

    val vigenciaOptions = listOf(
        "Todas",
        "VIGENTE",
        "MODIFICADA",
        "REGLAMENTADA",
        "DEROGADA",
        "REQUIERE_VERIFICACION"
    )

    val sourceCategories = listOf(
        "Todas",
        "BACN",
        "CSJ",
        "Poder Judicial",
        "Propios"
    )

    val officialDomains = listOf(
        "bacn.gov.py",
        "pj.gov.py",
        "csj.gov.py",
        "apps.csj.gov.py"
    )

    val officialPortals = listOf(
        OfficialLegalPortal(
            id = "bacn",
            title = "BACN — Leyes Paraguayas",
            institution = "Biblioteca y Archivo del Congreso Nacional",
            category = "Legislación",
            url = "https://www.bacn.gov.py/leyes-paraguayas",
            description = "Repositorio oficial de leyes vigentes, Constitución Nacional y códigos de la República del Paraguay."
        ),
        OfficialLegalPortal(
            id = "pj_home",
            title = "Portal del Poder Judicial",
            institution = "Poder Judicial del Paraguay",
            category = "Institucional",
            url = "https://www.pj.gov.py/",
            description = "Portal central de noticias judiciales, circunscripciones, acordadas y servicios al ciudadano."
        ),
        OfficialLegalPortal(
            id = "csj_portal",
            title = "CSJ — Portal Ciudadano y Profesional",
            institution = "Corte Suprema de Justicia",
            category = "Gestión",
            url = "https://www.csj.gov.py/portal",
            description = "Acceso unificado a trámites en línea, consultas de causas y sistemas de la Corte Suprema."
        ),
        OfficialLegalPortal(
            id = "csj_gestion",
            title = "CSJ — Gestión Jurisdiccional",
            institution = "Corte Suprema de Justicia",
            category = "Gestión",
            url = "https://www.csj.gov.py/gestion/",
            description = "Herramientas de seguimiento de expedientes, estadísticas y gestión administrativa judicial."
        ),
        OfficialLegalPortal(
            id = "csj_jurisprudencia",
            title = "CSJ — Jurisprudencia",
            institution = "Corte Suprema de Justicia",
            category = "Jurisprudencia",
            url = "https://www.csj.gov.py/jurisprudencia/",
            description = "Buscador oficial de Acuerdos y Sentencias de las Salas Constitucional, Civil y Penal."
        ),
        OfficialLegalPortal(
            id = "csj_legislacion",
            title = "CSJ — Legislación y Acordadas",
            institution = "Corte Suprema de Justicia",
            category = "Legislación",
            url = "https://www.csj.gov.py/legislacion/",
            description = "Digesto normativo de acordadas reglamentarias, resoluciones y legislación compilada por la CSJ."
        ),
        OfficialLegalPortal(
            id = "csj_login",
            title = "Expediente Judicial Electrónico",
            institution = "Aplicaciones CSJ",
            category = "Trámites",
            url = "https://apps.csj.gov.py/login",
            description = "Acceso autenticado para abogados y auxiliares de justicia al sistema de trámites electrónicos."
        ),
        OfficialLegalPortal(
            id = "csj_ingresos",
            title = "Ingresos Judiciales CSJ",
            institution = "Aplicaciones CSJ",
            category = "Trámites",
            url = "https://apps.csj.gov.py/ingresos-judiciales",
            description = "Liquidación y pago de tasas judiciales, antecedentes y aranceles del Poder Judicial."
        )
    )

    val legalTemplates: List<LegalTemplateSpec> = listOf(
        LegalTemplateSpec(
            key = "demanda_civil",
            title = "Demanda Civil Ordinaria / Ejecutiva",
            fuero = "Civil y Comercial",
            category = "Escritos Judiciales",
            summary = "Escrito inicial conforme al Art. 215 del Código Procesal Civil del Paraguay.",
            requiredFactsHint = "Actor, demandado, domicilio real y procesal, objeto/monto, hechos cronológicos, pruebas documentales y petitorio.",
            normativeRefs = "Arts. 215, 219 CPC (Ley N° 1337/88); Código Civil (Ley N° 1183/85).",
            skeleton = "OBJETO: PROMOVER DEMANDA ORDINARIA DE [OBJETO].\n\nSEÑOR JUEZ DE PRIMERA INSTANCIA EN LO CIVIL Y COMERCIAL:\n\n[NOMBRE DEL PROFESIONAL], abogado de la matrícula N° [...], en representación de [CLIENTE]...\n\nI. OBJETO\nII. HECHOS\nIII. DERECHO (Arts. 215 CPC y concordantes)\nIV. PRUEBAS\nV. PETITORIO"
        ),
        LegalTemplateSpec(
            key = "contestacion_demanda",
            title = "Contestación de Demanda y Excepciones",
            fuero = "Civil y Comercial",
            category = "Escritos Judiciales",
            summary = "Replica hechos, opone defensas y acompaña instrumental dentro del plazo de 18 días (Art. 235 CPC).",
            requiredFactsHint = "Carátula, juzgado, fecha de notificación, negativa categórica de hechos, excepciones, versión de hechos y pruebas.",
            normativeRefs = "Arts. 222, 224, 235 CPC (Ley N° 1337/88).",
            skeleton = "OBJETO: CONTESTAR DEMANDA Y OPONER DEFENSAS.\n\nSEÑOR JUEZ:\n\nI. PERSONERÍA Y DOMICILIO\nII. NEGATIVA GENERAL Y ESPECÍFICA\nIII. RELATO DEFENSIVO DE LOS HECHOS\nIV. DERECHO Y JURISPRUDENCIA CSJ\nV. OFRECIMIENTO DE PRUEBAS\nVI. PETITORIO"
        ),
        LegalTemplateSpec(
            key = "recurso_reposicion",
            title = "Recurso de Reposición (con Apelación en Subsidio)",
            fuero = "Civil y Comercial",
            category = "Recursos",
            summary = "Impugna providencia o auto interlocutorio que causa gravamen dentro de 3 días (Arts. 390–394 CPC).",
            requiredFactsHint = "Resolución impugnada, fecha de notificación, agravio concreto y solución jurídica pretendida.",
            normativeRefs = "Arts. 390, 391, 392, 394 CPC (Ley N° 1337/88).",
            skeleton = "OBJETO: INTERPONER RECURSO DE REPOSICIÓN Y APELACIÓN EN SUBSIDIO.\n\nSEÑOR JUEZ:\n\nI. TEMPORANEIDAD\nII. RESOLUCIÓN IMPUGNADA\nIII. FUNDAMENTACIÓN DEL AGRAVIO\nIV. PETITORIO"
        ),
        LegalTemplateSpec(
            key = "recurso_apelacion",
            title = "Recurso de Apelación y Expresión de Agravios",
            fuero = "Civil y Comercial",
            category = "Recursos",
            summary = "Fundamentación ante Tribunal de Apelaciones señalando errores in judicando o in procedendo.",
            requiredFactsHint = "Sentencia Definitiva o A.I. apelado, puntos agraviantes, prueba mal valorada y norma infringida.",
            normativeRefs = "Arts. 395, 396, 419, 420 CPC (Ley N° 1337/88).",
            skeleton = "OBJETO: EXPRESAR AGRAVIOS.\n\nEXCMA. CÁMARA DE APELACIONES:\n\nI. SÍNTESIS DE LA RESOLUCIÓN RECURRIDA\nII. PRIMER AGRAVIO\nIII. SEGUNDO AGRAVIO\nIV. PETITORIO (Revocatoria / Nulidad)"
        ),
        LegalTemplateSpec(
            key = "accion_amparo",
            title = "Acción de Amparo Constitucional",
            fuero = "Constitucional",
            category = "Garantías Constitucionales",
            summary = "Garantía sumaria y urgente frente a acto u omisión manifiestamente ilegítimo (Art. 134 CN).",
            requiredFactsHint = "Derecho constitucional lesionado, autoridad o particular demandado, urgencia e inexistencia de vía ordinaria idónea.",
            normativeRefs = "Art. 134 Constitución Nacional (1992); Arts. 565–588 CPC.",
            skeleton = "OBJETO: PROMOVER ACCIÓN DE AMPARO CONSTITUCIONAL.\n\nSEÑOR JUEZ:\n\nI. LEGITIMACIÓN Y COMPETENCIA\nII. ACTO U OMISIÓN MANIFIESTAMENTE ILEGÍTIMO\nIII. GRAVEDAD, INMINENCIA Y URGENCIA\nIV. DERECHO CONSTITUCIONAL VULNERADO (Art. 134 CN)\nV. MEDIDA DE URGENCIA Y PETITORIO"
        ),
        LegalTemplateSpec(
            key = "accion_inconstitucionalidad",
            title = "Acción de Inconstitucionalidad ante la CSJ",
            fuero = "Constitucional",
            category = "Garantías Constitucionales",
            summary = "Impugnación ante la Sala Constitucional de la CSJ contra normas o resoluciones (Art. 132 CN).",
            requiredFactsHint = "Ley/resolución impugnada, fecha de notificación, artículos constitucionales violados y arbitrariedad concreta.",
            normativeRefs = "Arts. 132, 260 Constitución Nacional; Arts. 550–564 CPC; Ley N° 609/95.",
            skeleton = "OBJETO: PROMOVER ACCIÓN DE INCONSTITUCIONALIDAD.\n\nEXCMA. CORTE SUPREMA DE JUSTICIA (SALA CONSTITUCIONAL):\n\nI. REQUISITOS FORMALES Y PLAZO\nII. ANTECEDENTES DEL CASO\nIII. NORMAS CONSTITUCIONALES CONCULCADAS\nIV. DOCTRINA DE LA ARBITRARIEDAD Y JURISPRUDENCIA CSJ\nV. PETITORIO"
        ),
        LegalTemplateSpec(
            key = "contrato_locacion",
            title = "Contrato de Locación / Arrendamiento Urbano",
            fuero = "Civil y Comercial",
            category = "Contratos",
            summary = "Contrato privado con cláusulas de plazo, canon en Gs., garantía, mejoras, rescisión y jurisdicción.",
            requiredFactsHint = "Locador, locatario, datos registrales del inmueble, plazo, canon mensual, reajuste y codeudor/depósito.",
            normativeRefs = "Arts. 803–844 Código Civil Paraguayo (Ley N° 1183/85).",
            skeleton = "CONTRATO DE LOCACIÓN DE INMUEBLE URBANO\n\nPRIMERA: PARTES Y OBJETO\nSEGUNDA: DESTINO Y PLAZO\nTERCERA: CANON Y MORA\nCUARTA: CONSERVACIÓN Y MEJORAS\nQUINTA: GARANTÍA Y RESCISIÓN\nSEXTA: DOMICILIO Y JURISDICCIÓN (Asunción/Circunscripción)"
        ),
        LegalTemplateSpec(
            key = "contrato_servicios",
            title = "Contrato de Prestación de Servicios Profesionales",
            fuero = "Civil y Comercial",
            category = "Contratos",
            summary = "Locación de servicios con delimitación de entregables, confidencialidad y exclusión de vínculo laboral.",
            requiredFactsHint = "Comitente, prestador, RUC, alcance del servicio, honorarios, propiedad intelectual y confidencialidad.",
            normativeRefs = "Arts. 845–851 Código Civil Paraguayo; Ley N° 6822/21 (Firma Electrónica si aplica).",
            skeleton = "CONTRATO DE PRESTACIÓN DE SERVICIOS\n\nPRIMERA: ANTECEDENTES Y OBJETO\nSEGUNDA: ALCANCE DE ENTREGABLES Y PLAZOS\nTERCERA: HONORARIOS Y FACTURACIÓN\nCUARTA: CONFIDENCIALIDAD Y PROPIEDAD INTELECTUAL\nQUINTA: NATURALEZA CIVIL Y TERMINACIÓN"
        ),
        LegalTemplateSpec(
            key = "intimacion_telegrama",
            title = "Intimación Prejudicial / Telegrama Colacionado",
            fuero = "Civil y Comercial",
            category = "Prejudicial",
            summary = "Constitución en mora fehaciente con plazo perentorio bajo apercibimiento de acciones judiciales.",
            requiredFactsHint = "Destinatario, domicilio, obligación incumplida, monto o prestación exigida y plazo otorgado (ej. 48 o 72 hs).",
            normativeRefs = "Arts. 424, 725 Código Civil Paraguayo.",
            skeleton = "INTIMACIÓN FEHACIENTE DE PAGO / CUMPLIMIENTO\n\nPor la presente intimo a usted en el plazo perentorio e improrrogable de [PLAZO] a [...], bajo apercibimiento de iniciar las acciones judiciales pertinentes con imposición de costas."
        ),
        LegalTemplateSpec(
            key = "liquidacion_laboral",
            title = "Reclamo / Liquidación de Haberes Laborales",
            fuero = "Laboral",
            category = "Laboral",
            summary = "Detalle de preaviso, indemnización por despido injustificado, aguinaldo proporcional y vacaciones.",
            requiredFactsHint = "Fecha de ingreso, fecha de salida, salario promedio últimos 6 meses, causal invocada e IPS.",
            normativeRefs = "Arts. 87, 91, 92, 218, 243 Código del Trabajo (Ley N° 213/93 y Ley N° 496/95); Art. 634 CPT.",
            skeleton = "CARTA / DEMANDA DE RECLAMO LABORAL Y LIQUIDACIÓN\n\nI. DATOS DE LA RELACIÓN LABORAL\nII. DESPIDO INJUSTIFICADO\nIII. DETALLE DE RUBROS RECLAMADOS (Preaviso, Indemnización, Vacaciones, Aguinaldo)\nIV. INTIMACIÓN / PETITORIO ANTE JUZGADO LABORAL"
        )
    )

    val deadlineRules: List<DeadlineRuleSpec> = listOf(
        DeadlineRuleSpec(
            key = "cpc_reposicion",
            title = "Recurso de Reposición (CPC)",
            fuero = "Civil y Comercial",
            codeRef = "Art. 391 CPC (Ley N° 1337/88)",
            days = 3,
            dayType = DeadlineDayType.HABILES,
            notes = "Se interpone dentro de los 3 días siguientes a la notificación de la providencia o auto."
        ),
        DeadlineRuleSpec(
            key = "cpc_apelacion_sentencia",
            title = "Apelación de Sentencia o A.I. (CPC)",
            fuero = "Civil y Comercial",
            codeRef = "Art. 396 CPC (Ley N° 1337/88)",
            days = 5,
            dayType = DeadlineDayType.HABILES,
            notes = "Plazo de 5 días para sentencias definitivas y 3 días para autos interlocutorios en juicio sumario."
        ),
        DeadlineRuleSpec(
            key = "cpc_excepciones_previas",
            title = "Excepciones Previas / Ejecutivas (CPC)",
            fuero = "Civil y Comercial",
            codeRef = "Arts. 223 y 460 CPC (Ley N° 1337/88)",
            days = 5,
            dayType = DeadlineDayType.HABILES,
            notes = "5 días en juicio ejecutivo (Art. 460 CPC). En ordinario, dentro del plazo para contestar (9/18 días)."
        ),
        DeadlineRuleSpec(
            key = "cpc_traslado_simple",
            title = "Traslado General / Vistas (CPC)",
            fuero = "Civil y Comercial",
            codeRef = "Art. 146 CPC (Ley N° 1337/88)",
            days = 5,
            dayType = DeadlineDayType.HABILES,
            notes = "Plazo general de 5 días hábiles cuando la ley o el juez no fijen uno distinto."
        ),
        DeadlineRuleSpec(
            key = "cpc_contestacion_ordinaria",
            title = "Contestación de Demanda Ordinaria (CPC)",
            fuero = "Civil y Comercial",
            codeRef = "Art. 222 CPC (Ley N° 1337/88)",
            days = 18,
            dayType = DeadlineDayType.HABILES,
            notes = "18 días hábiles desde la notificación del traslado (ampliable por distancia según Art. 149 CPC)."
        ),
        DeadlineRuleSpec(
            key = "cpc_expresion_agravios",
            title = "Expresión de Agravios Ordinario (CPC)",
            fuero = "Civil y Comercial",
            codeRef = "Art. 419 CPC (Ley N° 1337/88)",
            days = 18,
            dayType = DeadlineDayType.HABILES,
            notes = "18 días hábiles en recurso concedido libremente contra Sentencia Definitiva."
        ),
        DeadlineRuleSpec(
            key = "csj_inconstitucionalidad",
            title = "Acción de Inconstitucionalidad contra Resolución",
            fuero = "Constitucional",
            codeRef = "Art. 557 CPC (Ley N° 1337/88)",
            days = 9,
            dayType = DeadlineDayType.HABILES,
            notes = "9 días hábiles desde la notificación de la resolución judicial impugnada ante la Sala Constitucional CSJ."
        ),
        DeadlineRuleSpec(
            key = "cpt_contestacion_laboral",
            title = "Contestación de Demanda Laboral (CPT)",
            fuero = "Laboral",
            codeRef = "Art. 114 Código Procesal del Trabajo (Ley N° 742/61)",
            days = 6,
            dayType = DeadlineDayType.HABILES,
            notes = "6 días hábiles judiciales para contestar demanda y reconvenir en el fuero laboral."
        ),
        DeadlineRuleSpec(
            key = "cpp_apelacion_general",
            title = "Apelación General Penal (CPP)",
            fuero = "Penal",
            codeRef = "Art. 462 Código Procesal Penal (Ley N° 1286/98)",
            days = 5,
            dayType = DeadlineDayType.HABILES,
            notes = "5 días desde la notificación del auto interlocutorio en el proceso penal (10 días para sentencia definitiva, Art. 468)."
        ),
        DeadlineRuleSpec(
            key = "cpp_apelacion_sentencia",
            title = "Apelación Especial de Sentencia Penal (CPP)",
            fuero = "Penal",
            codeRef = "Art. 468 Código Procesal Penal (Ley N° 1286/98)",
            days = 10,
            dayType = DeadlineDayType.HABILES,
            notes = "10 días desde la notificación de la sentencia definitiva fundada."
        ),
        DeadlineRuleSpec(
            key = "cna_apelacion",
            title = "Apelación en Niñez y Adolescencia (CNA)",
            fuero = "Niñez y Adolescencia",
            codeRef = "Art. 179 Código de la Niñez y Adolescencia (Ley N° 1680/01)",
            days = 3,
            dayType = DeadlineDayType.HABILES,
            notes = "Plazo abreviado de 3 días en tutela especial de niñez y adolescencia."
        ),
        DeadlineRuleSpec(
            key = "contencioso_adm",
            title = "Demanda Contencioso-Administrativa",
            fuero = "Administrativo",
            codeRef = "Art. 4 Ley N° 1462/35 (y mod. Ley N° 4046/10)",
            days = 18,
            dayType = DeadlineDayType.HABILES,
            notes = "18 días hábiles desde la notificación de la resolución administrativa definitiva que agota la vía."
        )
    )
}
