package io.tashtabash.lang.language.syntax.matcher

import io.tashtabash.lang.language.lexis.TypedSpeechPart
import io.tashtabash.lang.language.syntax.SyntaxRelation


interface SyntaxRelationMatcher {
    val targetSyntaxRelation: SyntaxRelation?

    fun match(payload: MatchPayload): Boolean

    fun isWider(other: SyntaxRelationMatcher): Boolean
}

data class MatchPayload(
    val syntaxRelation: SyntaxRelation,
    val speechPart: TypedSpeechPart,
    val governedSpeechPart: TypedSpeechPart? = null
)

object UniversalMatcher : SyntaxRelationMatcher {
    override val targetSyntaxRelation: SyntaxRelation? = null

    override fun match(payload: MatchPayload): Boolean =
        true

    override fun isWider(other: SyntaxRelationMatcher): Boolean =
        true

    override fun toString() =
        "All cases"
}

data class AllMatcher(override val targetSyntaxRelation: SyntaxRelation): SyntaxRelationMatcher {
    override fun match(payload: MatchPayload): Boolean =
        targetSyntaxRelation == payload.syntaxRelation

    override fun isWider(other: SyntaxRelationMatcher): Boolean =
        other !is AllMatcher && targetSyntaxRelation == other.targetSyntaxRelation

    override fun toString() =
        "$targetSyntaxRelation"
}

data class TypedSpeechPartMatcher(
    override val targetSyntaxRelation: SyntaxRelation,
    val targetSpeechPart: TypedSpeechPart
): SyntaxRelationMatcher {
    override fun match(payload: MatchPayload): Boolean =
        targetSyntaxRelation == payload.syntaxRelation && payload.speechPart == targetSpeechPart

    override fun isWider(other: SyntaxRelationMatcher): Boolean =
        other is DoubleTypedSpeechPartMatcher
                && targetSyntaxRelation == other.targetSyntaxRelation && targetSpeechPart == other.targetSpeechPart

    override fun toString() =
        "$targetSpeechPart, $targetSyntaxRelation"
}

data class GovernedTypedSpeechPartMatcher(
    override val targetSyntaxRelation: SyntaxRelation,
    val governedSpeechPart: TypedSpeechPart
): SyntaxRelationMatcher {
    override fun match(payload: MatchPayload): Boolean =
        targetSyntaxRelation == payload.syntaxRelation && payload.governedSpeechPart == governedSpeechPart

    override fun isWider(other: SyntaxRelationMatcher): Boolean =
        other is DoubleTypedSpeechPartMatcher
                && targetSyntaxRelation == other.targetSyntaxRelation && governedSpeechPart == other.governedSpeechPart

    override fun toString() =
        "Governs $governedSpeechPart, $targetSyntaxRelation"
}

data class DoubleTypedSpeechPartMatcher(
    override val targetSyntaxRelation: SyntaxRelation,
    val targetSpeechPart: TypedSpeechPart,
    val governedSpeechPart: TypedSpeechPart
): SyntaxRelationMatcher {
    override fun match(payload: MatchPayload): Boolean =
        targetSyntaxRelation == payload.syntaxRelation && payload.speechPart == targetSpeechPart
                && payload.governedSpeechPart == governedSpeechPart

    override fun isWider(other: SyntaxRelationMatcher): Boolean =
        false

    override fun toString() =
        "$targetSpeechPart, governs $governedSpeechPart, $targetSyntaxRelation"
}
