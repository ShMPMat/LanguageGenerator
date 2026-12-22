package io.tashtabash.lang.language.diachronicity.grammar

import io.tashtabash.lang.language.category.AbstractCategory
import io.tashtabash.lang.language.category.Case
import io.tashtabash.lang.language.category.CaseValue
import io.tashtabash.lang.language.category.Category
import io.tashtabash.lang.language.category.adpositionName
import io.tashtabash.lang.language.category.caseName
import io.tashtabash.lang.language.category.paradigm.ExponenceCluster
import io.tashtabash.lang.language.category.value.CategoryValue
import io.tashtabash.lang.language.lexis.SpeechPart
import io.tashtabash.lang.language.lexis.TypedSpeechPart
import io.tashtabash.lang.language.syntax.ChangeParadigm
import io.tashtabash.lang.language.syntax.matcher.AllMatcher
import io.tashtabash.lang.language.syntax.matcher.TypedSpeechPartMatcher


fun removeUnusedCases(changeParadigm: ChangeParadigm): Pair<ChangeParadigm, List<Pair<TypedSpeechPart, CategoryValue>>> {
    val removed = mutableListOf<Pair<TypedSpeechPart, CategoryValue>>()
    val speechPartChangeParadigms = changeParadigm.wordChangeParadigm.speechPartChangeParadigms
        .toMutableMap()

    val adjParadigms = changeParadigm.wordChangeParadigm.getParadigms(SpeechPart.Adjective)
    for (speechPartChangeParadigm in changeParadigm.wordChangeParadigm.nominalParadigms + adjParadigms) {
        val speechPart = speechPartChangeParadigm.speechPart
        val possibleCases = speechPartChangeParadigm[caseName]?.category
            ?.actualValues
            ?.filterIsInstance<CaseValue>() // Just to type cast
            ?: listOf()
        val possibleAdpositions = speechPartChangeParadigm[adpositionName]?.category
            ?.actualValues
            ?: listOf()

        val usedVerbCasesSolverCases = changeParadigm.syntaxLogic.governanceSolver
            .flatMap { it.second }
            .filterIsInstance<CaseValue>()
        val usedSyntaxRelationSolverCases = changeParadigm.syntaxLogic.syntaxRelationSolver
            // Here's an opportunity to delete a case if it has an irregularity, but then the irregularity may be
            // removed and everything will break
            .filter { (m) -> m is TypedSpeechPartMatcher && m.targetSpeechPart == speechPart || m is AllMatcher }
            .flatMap { it.second }
            .filterIsInstance<CaseValue>()// Filters out adpositions
        val usedSyntaxRelationSolverAdpositions = changeParadigm.syntaxLogic.syntaxRelationSolver
            .filter { (m) -> m is TypedSpeechPartMatcher && m.targetSpeechPart == speechPart || m is AllMatcher }
            .flatMap { it.second }
            .filter { it !is CaseValue } // Leaves adpositions

        val usedCases = usedVerbCasesSolverCases + usedSyntaxRelationSolverCases
        val removedCases = possibleCases - usedCases
        val removedAdpositions = possibleAdpositions - usedSyntaxRelationSolverAdpositions
        removed += removedCases.map { speechPart to it }
        removed += removedAdpositions.map { speechPart to it }

        speechPartChangeParadigms[speechPart] = speechPartChangeParadigm.copy(
            applicators = speechPartChangeParadigm.applicators.map { (cluster, handler) ->
                val newPossibleValues = cluster.possibleValues
                    .map { v ->
                        v.categoryValues.filter { it.categoryValue !in removedCases + removedAdpositions }
                            .map { // Kick out the removed values from the SourcedCategories
                                it.copy(
                                    parent = it.parent.copy(
                                        category = removeCasesFromCategory(it.parent.category, removed)
                                    )
                                )
                            }
                    }
                    .filter { cluster.isValidValueList(it) } // I.e. filter out "3Sg Acc" if Acc is no longer a case
                    .toSet()
                ExponenceCluster(
                    cluster.categories.map { it.copy(category = removeCasesFromCategory(it.category, removed)) },
                    newPossibleValues
                ) to handler.mapApplicators { value, applicator ->
                    if (value.categoryValues in newPossibleValues)
                        applicator
                    else null
                }
            }
        )
    }

    val newChangeParadigm = changeParadigm.copy(
        wordChangeParadigm = changeParadigm.wordChangeParadigm.copy(
            categories = changeParadigm.wordChangeParadigm.categories.map { removeCasesFromCategory(it, removed) },
            speechPartChangeParadigms = speechPartChangeParadigms
        )
    )
    return newChangeParadigm to removed
}

private fun removeCasesFromCategory(
    category: Category<*>,
    removed: MutableList<Pair<TypedSpeechPart, CategoryValue>>
): Category<out CategoryValue> =
    if (category is Case)
        Case(
            category.actualValues.filter { v -> v !in removed.map { it.second } },
            category.affected,
            category.staticSpeechParts,
            category.outType
        )
    else if (category.outType == adpositionName)
        AbstractCategory(
            category.actualValues.filter { v -> v !in removed.map { it.second } },
            category.allPossibleValues,
            category.affected,
            category.staticSpeechParts,
            category.outType
        )
    else category // No other category is relevant
