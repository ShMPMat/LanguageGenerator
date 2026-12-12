package io.tashtabash.lang.language.syntax.matcher

import io.tashtabash.lang.language.lexis.TypedSpeechPart
import io.tashtabash.lang.language.syntax.SyntaxRelation


interface SyntaxRelationMatcher {
    fun match(syntaxRelation: SyntaxRelation, speechPart: TypedSpeechPart): Boolean

    fun isWider(other: SyntaxRelationMatcher): Boolean
}

object UniversalMatcher : SyntaxRelationMatcher {
    override fun match(syntaxRelation: SyntaxRelation, speechPart: TypedSpeechPart): Boolean =
        true

    override fun isWider(other: SyntaxRelationMatcher): Boolean =
        true
}

data class AllMatcher(val targetSyntaxRelation: SyntaxRelation): SyntaxRelationMatcher {
    override fun match(syntaxRelation: SyntaxRelation, speechPart: TypedSpeechPart): Boolean =
        targetSyntaxRelation == syntaxRelation

    override fun isWider(other: SyntaxRelationMatcher): Boolean =
        other is TypedSpeechPartMatcher && targetSyntaxRelation == other.targetSyntaxRelation

    override fun toString() =
        "$targetSyntaxRelation"
}

data class TypedSpeechPartMatcher(
    val targetSyntaxRelation: SyntaxRelation,
    val targetSpeechPart: TypedSpeechPart
): SyntaxRelationMatcher {
    override fun match(syntaxRelation: SyntaxRelation, speechPart: TypedSpeechPart): Boolean =
        targetSyntaxRelation == syntaxRelation && speechPart == targetSpeechPart

    override fun isWider(other: SyntaxRelationMatcher): Boolean =
        false

    override fun toString() =
        "$targetSpeechPart, $targetSyntaxRelation"
}
