package io.tashtabash.lang.language.syntax.matcher

import io.tashtabash.lang.language.lexis.TypedSpeechPart
import io.tashtabash.lang.language.syntax.SyntaxRelation


interface SyntaxRelationMatcher {
    fun match(payload: MatchPayload): Boolean

    fun isWider(other: SyntaxRelationMatcher): Boolean
}

data class MatchPayload(val syntaxRelation: SyntaxRelation, val speechPart: TypedSpeechPart)

object UniversalMatcher : SyntaxRelationMatcher {
    override fun match(payload: MatchPayload): Boolean =
        true

    override fun isWider(other: SyntaxRelationMatcher): Boolean =
        true
}

data class AllMatcher(val targetSyntaxRelation: SyntaxRelation): SyntaxRelationMatcher {
    override fun match(payload: MatchPayload): Boolean =
        targetSyntaxRelation == payload.syntaxRelation

    override fun isWider(other: SyntaxRelationMatcher): Boolean =
        other is TypedSpeechPartMatcher && targetSyntaxRelation == other.targetSyntaxRelation

    override fun toString() =
        "$targetSyntaxRelation"
}

data class TypedSpeechPartMatcher(
    val targetSyntaxRelation: SyntaxRelation,
    val targetSpeechPart: TypedSpeechPart
): SyntaxRelationMatcher {
    override fun match(payload: MatchPayload): Boolean =
        targetSyntaxRelation == payload.syntaxRelation && payload.speechPart == targetSpeechPart

    override fun isWider(other: SyntaxRelationMatcher): Boolean =
        false

    override fun toString() =
        "$targetSpeechPart, $targetSyntaxRelation"
}
