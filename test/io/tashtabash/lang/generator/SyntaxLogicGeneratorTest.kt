package io.tashtabash.lang.generator

import io.tashtabash.lang.language.category.CaseValue
import io.tashtabash.lang.language.category.value.CategoryValues
import io.tashtabash.lang.language.lexis.SpeechPart.*
import io.tashtabash.lang.language.lexis.toAux
import io.tashtabash.lang.language.lexis.toDefault
import io.tashtabash.lang.language.lexis.toIntransitive
import io.tashtabash.lang.language.syntax.SyntaxRelation.*
import io.tashtabash.lang.language.syntax.matcher.AllMatcher
import io.tashtabash.lang.language.syntax.matcher.DoubleTypedSpeechPartMatcher
import io.tashtabash.lang.language.syntax.matcher.GovernedTypedSpeechPartMatcher
import io.tashtabash.lang.language.syntax.matcher.SyntaxRelationMatcher
import io.tashtabash.lang.language.syntax.matcher.TypedSpeechPartMatcher
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test


class SyntaxLogicGeneratorTest {
    @Test
    fun `collapseSyntaxRelationSolver collapses syntax relations into AllMatcher is all values are the same`() {
        val syntaxRelationMatchers: MutableList<Pair<SyntaxRelationMatcher, CategoryValues>> = mutableListOf(
            DoubleTypedSpeechPartMatcher(Agent, Verb.toDefault(), Noun.toDefault()) to listOf(CaseValue.Nominative),
            TypedSpeechPartMatcher(Agent, Verb.toDefault()) to listOf(CaseValue.Nominative),
            TypedSpeechPartMatcher(Agent, Verb.toAux()) to listOf(CaseValue.Nominative),
            GovernedTypedSpeechPartMatcher(Agent, Verb.toIntransitive()) to listOf(CaseValue.Nominative),
            //Paradigms can be of different sizes
            TypedSpeechPartMatcher(Patient, Noun.toDefault()) to listOf(CaseValue.Instrumental),
            TypedSpeechPartMatcher(Patient, PersonalPronoun.toDefault()) to listOf(CaseValue.Nominative),
        )

        collapseSyntaxRelationSolver(syntaxRelationMatchers)

        assertEquals(
            mutableListOf(
                TypedSpeechPartMatcher(Patient, Noun.toDefault()) to listOf(CaseValue.Instrumental),
                TypedSpeechPartMatcher(Patient, PersonalPronoun.toDefault()) to listOf(CaseValue.Nominative),
                AllMatcher(Agent) to listOf(CaseValue.Nominative),
            ),
            syntaxRelationMatchers
        )
    }
}
