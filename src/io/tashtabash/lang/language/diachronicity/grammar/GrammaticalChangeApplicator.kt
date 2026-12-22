package io.tashtabash.lang.language.diachronicity.grammar

import io.tashtabash.lang.generator.CaseGenerator
import io.tashtabash.lang.generator.additionalCasePossibilities
import io.tashtabash.lang.generator.collapseSyntaxRelationSolver
import io.tashtabash.lang.language.Language
import io.tashtabash.lang.language.category.value.CategoryValue
import io.tashtabash.lang.language.syntax.ChangeParadigm
import io.tashtabash.lang.language.syntax.clause.description.AdjunctType
import io.tashtabash.lang.language.syntax.matcher.AllMatcher
import io.tashtabash.lang.language.syntax.matcher.SyntaxRelationMatcher
import io.tashtabash.lang.language.syntax.matcher.TypedSpeechPartMatcher
import io.tashtabash.lang.language.syntax.transformer.ChangeOrderTransformer
import io.tashtabash.random.singleton.chanceOf
import io.tashtabash.random.singleton.randomElement
import io.tashtabash.random.singleton.randomElementOrNull
import io.tashtabash.random.singleton.randomUnwrappedElement
import io.tashtabash.random.singleton.testProbability
import io.tashtabash.random.withProb
import kotlin.math.pow


class RandomGrammaticalChangeApplicator(
    val possibleRules: List<GrammaticalRule> = listOf(
        SimplifySandhi,
        UnifySvoOrder,
        SimplifySyntaxRelationCases,
        ShiftSyntaxRelationCases,
    )
) {
    private val _messages = mutableListOf<String>()
    val messages: List<String>
        get() = _messages

    fun apply(language: Language): Language {
        val applicator = GrammaticalChangeApplicator()
        val rule = possibleRules.randomElementOrNull { it.computeChance(language.changeParadigm) }
            ?: return language

        return applicator.apply(language, rule)
            .also { _messages += applicator.messages }
    }
}


class GrammaticalChangeApplicator {
    private val _messages = mutableListOf<String>()
    val messages: List<String>
        get() = _messages

    fun apply(language: Language, rule: GrammaticalRule): Language {
        var (changeParadigm, message) = rule.apply(language.changeParadigm)
        _messages += message

        if (changeParadigm != null) {
            val (strippedChangeParadigm, removed) = removeUnusedCases(changeParadigm)
            changeParadigm = strippedChangeParadigm
            if (removed.isNotEmpty())
                _messages += "The following cases have disappeared from the language: " +
                        removed.joinToString { (speechPart, case) -> "$case in $speechPart" }
        }

        return language.copy(
            changeParadigm = changeParadigm ?: language.changeParadigm
        )
    }
}

interface GrammaticalRule {
    fun computeChance(changeParadigm: ChangeParadigm): Double

    fun apply(changeParadigm: ChangeParadigm): ChangeResult
}

data class ChangeResult(val changeParadigm: ChangeParadigm?, val message: String)

infix fun ChangeParadigm?.withMessage(message: String) = ChangeResult(this, message)

const val MAX_RULES = 50


object SimplifySandhi: GrammaticalRule {
    override fun computeChance(changeParadigm: ChangeParadigm) =
        changeParadigm.wordChangeParadigm.sandhiRules.size.let {
            if (it > MAX_RULES)
                Double.MAX_VALUE
            else it.toDouble() / 30
        }

    override fun apply(changeParadigm: ChangeParadigm): ChangeResult {
        val index = changeParadigm.wordChangeParadigm.sandhiRules
            .indices
            .toList()
            .randomElement { 1.0 / it.toDouble().pow(.5) } // Drop sandhi rules w/ bias towards the older ones

        return changeParadigm.copy(
            wordChangeParadigm = changeParadigm.wordChangeParadigm.copy(
                sandhiRules = changeParadigm.wordChangeParadigm.sandhiRules.filterIndexed { i, _ -> i != index }
            )
        ) withMessage "Drop sandhi rule ${changeParadigm.wordChangeParadigm.sandhiRules[index]} ($index)"
    }
}

object UnifySvoOrder: GrammaticalRule {
    override fun computeChance(changeParadigm: ChangeParadigm) =
        changeParadigm.syntaxLogic.transformers
            .count { it.second is ChangeOrderTransformer }
            .toDouble()

    override fun apply(changeParadigm: ChangeParadigm): ChangeResult {
        val transformers = changeParadigm.syntaxLogic.transformers
        val ids = transformers.indices.filter { transformers[it].second is ChangeOrderTransformer }
        if (ids.isEmpty())
            return null withMessage "The SOV order is already unified"

        (ids.size / 30.0).chanceOf {
            val removedIdx = ids.randomElement()

            return changeParadigm.copy(
                syntaxLogic = changeParadigm.syntaxLogic.copy(
                    transformers = transformers.filterIndexed { i, _ -> i != removedIdx }
                )
            ) withMessage "Simplified SOV order: removed ${transformers[removedIdx]}"
        }

        return null withMessage "No SOV order change happened"
    }
}

object SimplifySyntaxRelationCases: GrammaticalRule {
    override fun computeChance(changeParadigm: ChangeParadigm): Double {
        val syntaxRelationSolver = changeParadigm.syntaxLogic.syntaxRelationSolver

        return syntaxRelationSolver
            .count { (m) -> m is TypedSpeechPartMatcher && syntaxRelationSolver.any { (other) -> other.isWider(m) } }
            .toDouble() / 10
    }

    override fun apply(changeParadigm: ChangeParadigm): ChangeResult {
        val syntaxRelationSolver = changeParadigm.syntaxLogic.syntaxRelationSolver
        val removedOption = syntaxRelationSolver
            .filter { (m) -> m is TypedSpeechPartMatcher && syntaxRelationSolver.any { (other) -> other.isWider(m) } }
            .randomElement()
        // It's assumed that an overarching rule exists (only such languages are generated rn)
        val syntaxLogic = changeParadigm.syntaxLogic.copy(
            syntaxRelationSolver = syntaxRelationSolver.filter { it != removedOption }
        )

        return changeParadigm.copy(syntaxLogic = syntaxLogic) withMessage
                "Removed Syntax relation exception: $removedOption"
    }
}

object ShiftSyntaxRelationCases: GrammaticalRule {
    override fun computeChance(changeParadigm: ChangeParadigm): Double =
        1.0

    override fun apply(changeParadigm: ChangeParadigm): ChangeResult {
        val syntaxRelationSolver = changeParadigm.syntaxLogic.syntaxRelationSolver
        val (matcher: SyntaxRelationMatcher, values: List<CategoryValue>) = generateNewMatcher(changeParadigm)

        val oldMatcherIdx = syntaxRelationSolver
            .indexOfFirst { (m) -> m == matcher || m.isWider(matcher) }
        val (oldMatcher, oldValues) = syntaxRelationSolver.getOrNull(oldMatcherIdx)
            ?: (null to null)

        if (oldValues == values)
            return null withMessage "No syntax relation rule change happened"

        val newSyntaxRelationSolver =
            if (oldMatcherIdx == -1) {
                if (matcher is AllMatcher) // Put them last to trigger them only if no irregularities are present
                    syntaxRelationSolver + listOf(matcher to values)
                else
                    listOf(matcher to values) + syntaxRelationSolver
            } else
                syntaxRelationSolver.mapIndexed { i, m -> if (i == oldMatcherIdx) matcher to values else m }

        val newSyntaxRelationSolverMut = newSyntaxRelationSolver.toMutableList()
            .also { collapseSyntaxRelationSolver(it) }

        val syntaxLogic = changeParadigm.syntaxLogic.copy(syntaxRelationSolver = newSyntaxRelationSolverMut)

        return changeParadigm.copy(syntaxLogic = syntaxLogic) withMessage
                "Add a new syntax relation rule: for $matcher use $values" +
                if (oldMatcher != null)
                    "; the old rule was for $oldMatcher use $oldValues"
                else ""
    }

    private fun generateNewMatcher(changeParadigm: ChangeParadigm): Pair<SyntaxRelationMatcher, List<CategoryValue>> {
        val defaultOptions = AdjunctType.entries.map { (it.relation to it.caseValue).withProb(.5) }
        val (syntaxRelation, case) = (additionalCasePossibilities + defaultOptions)
            .randomUnwrappedElement()

        if (CaseGenerator(changeParadigm.wordChangeParadigm.nominalParadigms).isPossible(case) && .8.testProbability())
            return AllMatcher(syntaxRelation) to
                    CaseGenerator(changeParadigm.wordChangeParadigm.nominalParadigms).findCaseValues(case)

        val speechPartParadigm = changeParadigm.wordChangeParadigm.nominalParadigms.randomElement()
        return TypedSpeechPartMatcher(syntaxRelation, speechPartParadigm.speechPart) to
                CaseGenerator(speechPartParadigm).findCaseValues(case)
    }
}
