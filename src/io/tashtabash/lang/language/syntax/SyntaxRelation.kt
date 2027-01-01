package io.tashtabash.lang.language.syntax


enum class SyntaxRelation(val shortName: String) {
    Agent("A"), // Of trans verb
    Patient("P"),
    Argument("S"), // Of intrans verb
    SubjectCompliment("SC"),
    Predicate("PRED"),
    Auxiliary("AUX"),

    PossessorAdjunct("POS_ADJ"),
    Instrument("INSTR"),
    Addressee("ADRSEE"),
    Location("LOCATION"),
    Destination("DESTINATION"),
    Source("Source"),
    Benefactor("BENEFACTOR"),
    Manner("MANNER"), // Used for Adverbs

    Topic("TOPIC"),

    CopulaParticle("COP"),
    QuestionMarker("Q"),
    NegativeParticle("NEG"),

    Nominal("NOMINAL"),
    Definition("DEFINITION"),
    AdNumeral("NUM"),
    SumNumeral("SUM.NUM"),
    MulNumeral("MUL.NUM"),

    Possessed("POSSESED"),
    Possessor("POSSESOR");
}

typealias SyntaxRelations = List<SyntaxRelation>
