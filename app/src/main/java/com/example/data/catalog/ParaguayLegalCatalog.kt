package com.example.data.catalog

data class OfficialLegalPortal(
    val id: String,
    val title: String,
    val institution: String,
    val category: String,
    val url: String,
    val description: String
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
}
