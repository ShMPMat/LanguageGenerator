package io.tashtabash.lang.generator.supplement

import io.tashtabash.lang.language.lexis.*
import io.tashtabash.lang.language.lexis.SpeechPart.*
import io.tashtabash.lang.language.syntax.SyntaxRelation
import io.tashtabash.lang.language.syntax.clause.description.MainObjectType
import io.tashtabash.lang.language.syntax.clause.description.MainObjectType.*
import io.tashtabash.random.withProb

data class AdditionalVerbType(
    val speechPart: TypedSpeechPart,
    val tag: SemanticsTag, // The tag with which verbs which **may** be this type are marked
    val syntaxRelations: List<MainObjectType>,
    val probability: Double
)

// Flow:
//     ChangeParadigmGenerator creates the paradigms
//  -> LexisGenerator creates the words if a paradigm exists
//  -> SyntaxLogicGenerator creates the argument mappings
val additionalVerbTypes = listOf(// For now all of them are "intransitive"
    AdditionalVerbType(TypedSpeechPart(Verb, "Perception"), SemanticsTag("perception"), listOf(Experiencer, Stimulus), .05),
    AdditionalVerbType(TypedSpeechPart(Verb, "Mental Activity"), SemanticsTag("mentalActivity"), listOf(Experiencer, Stimulus), .05),
    AdditionalVerbType(TypedSpeechPart(Verb, "Feeling"), SemanticsTag("feeling"), listOf(Experiencer, Stimulus), .05),
    AdditionalVerbType(TypedSpeechPart(Verb, "Movement"), SemanticsTag("movement"), listOf(), .0), // Always Trans
)


val mainRolePossibilities = mapOf(
    Experiencer to listOf(
        SyntaxRelation.Addressee.withProb(1.0),
        SyntaxRelation.Location.withProb(.1),
        SyntaxRelation.Instrument.withProb(.1),
    ),
    Stimulus to listOf(SyntaxRelation.Argument.withProb(1.0)),
)
