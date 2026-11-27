package com.example.domain

enum class PhraseCategory(val title: String) {
    TRIAGE("Triaje y Urgencias"),
    LABOR("Dilatación y Parto"),
    PAIN("Alivio del Dolor"),
    POSTPARTUM("Posparto y Lactancia"),
    PARTNER("Para la Pareja")
}

data class ClinicalPhrase(
    val id: String,
    val category: PhraseCategory,
    val spanishText: String
)

object ClinicalPhrasesCatalog {
    val phrases: List<ClinicalPhrase> = listOf(
        // Triaje y Urgencias
        ClinicalPhrase("t1", PhraseCategory.TRIAGE, "Hola, soy su matrona. Estoy aquí para ayudarle."),
        ClinicalPhrase("t2", PhraseCategory.TRIAGE, "¿Tiene dolor o contracciones ahora mismo?"),
        ClinicalPhrase("t3", PhraseCategory.TRIAGE, "¿Desde qué hora han empezado las contracciones?"),
        ClinicalPhrase("t4", PhraseCategory.TRIAGE, "¿Ha roto aguas? ¿De qué color era el líquido?"),
        ClinicalPhrase("t5", PhraseCategory.TRIAGE, "¿Ha notado moverse al bebé hoy con normalidad?"),
        ClinicalPhrase("t6", PhraseCategory.TRIAGE, "¿Tiene alguna alergia a medicamentos?"),
        ClinicalPhrase("t7", PhraseCategory.TRIAGE, "Voy a escuchar el latido del corazón del bebé."),
        ClinicalPhrase("t8", PhraseCategory.TRIAGE, "Necesito tomarle la tensión y la temperatura."),

        // Dilatación y Parto
        ClinicalPhrase("l1", PhraseCategory.LABOR, "Con su permiso, voy a hacer un tacto para ver la dilatación."),
        ClinicalPhrase("l2", PhraseCategory.LABOR, "Todo va muy bien, el bebé está perfecto."),
        ClinicalPhrase("l3", PhraseCategory.LABOR, "Respire hondo por la nariz y suelte el aire despacio."),
        ClinicalPhrase("l4", PhraseCategory.LABOR, "Relaje los hombros y las piernas entre contracciones."),
        ClinicalPhrase("l5", PhraseCategory.LABOR, "Puede cambiar de postura o caminar si se siente más cómoda."),
        ClinicalPhrase("l6", PhraseCategory.LABOR, "Ya está en dilatación completa, pronto conocerá a su bebé."),
        ClinicalPhrase("l7", PhraseCategory.LABOR, "Cuando venga la contracción, empuje fuerte hacia abajo."),
        ClinicalPhrase("l8", PhraseCategory.LABOR, "Deje de empujar ahora y jadee suavemente."),

        // Alivio del Dolor
        ClinicalPhrase("p1", PhraseCategory.PAIN, "Del 1 al 10, ¿qué intensidad tiene el dolor ahora?"),
        ClinicalPhrase("p2", PhraseCategory.PAIN, "¿Desea ponerse la anestesia epidural?"),
        ClinicalPhrase("p3", PhraseCategory.PAIN, "El anestesista viene en unos minutos para poner la epidural."),
        ClinicalPhrase("p4", PhraseCategory.PAIN, "Para la epidural debe quedarse muy quieta y doblar la espalda."),
        ClinicalPhrase("p5", PhraseCategory.PAIN, "Podemos probar calor local o la pelota de parto para aliviarle."),

        // Posparto y Lactancia
        ClinicalPhrase("pp1", PhraseCategory.POSTPARTUM, "¡Enhorabuena! El bebé está sano y aquí con usted."),
        ClinicalPhrase("pp2", PhraseCategory.POSTPARTUM, "Vamos a poner al bebé piel con piel sobre su pecho."),
        ClinicalPhrase("pp3", PhraseCategory.POSTPARTUM, "¿Quiere darle el pecho? Le ayudo a colocar al bebé."),
        ClinicalPhrase("pp4", PhraseCategory.POSTPARTUM, "Avíseme si siente mareo o un sangrado muy abundante."),
        ClinicalPhrase("pp5", PhraseCategory.POSTPARTUM, "Es importante que intente orinar en las próximas horas."),

        // Para la Pareja / Acompañante
        ClinicalPhrase("pa1", PhraseCategory.PARTNER, "Puede quedarse con ella todo el tiempo y darle la mano."),
        ClinicalPhrase("pa2", PhraseCategory.PARTNER, "Ayúdele a respirar despacio y ofrézcale sorbos pequeños de agua."),
        ClinicalPhrase("pa3", PhraseCategory.PARTNER, "Ahora mismo todo está bajo control, no se preocupe."),
        ClinicalPhrase("pa4", PhraseCategory.PARTNER, "¿Quiere cortar el cordón umbilical cuando nazca el bebé?"),
        ClinicalPhrase("pa5", PhraseCategory.PARTNER, "Por favor, espere un momento fuera mientras preparamos la sala.")
    )

    val quickStarters: List<ClinicalPhrase> = listOf(
        phrases[0],
        phrases[1],
        phrases[6],
        phrases[9]
    )
}
