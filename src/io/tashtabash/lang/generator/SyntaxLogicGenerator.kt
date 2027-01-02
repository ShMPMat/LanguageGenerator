package io.tashtabash.lang.generator

import io.tashtabash.lang.generator.supplement.additionalVerbTypes
import io.tashtabash.lang.generator.supplement.mainRolePossibilities
import io.tashtabash.lang.generator.util.GeneratorException
import io.tashtabash.lang.language.category.value.CategoryValue
import io.tashtabash.lang.language.category.value.CategoryValues
import io.tashtabash.lang.language.category.*
import io.tashtabash.lang.language.category.CaseValue.*
import io.tashtabash.lang.language.category.DeixisValue.*
import io.tashtabash.lang.language.category.NounClassValue.*
import io.tashtabash.lang.language.category.Number
import io.tashtabash.lang.language.category.NumberValue.*
import io.tashtabash.lang.language.category.paradigm.SpeechPartChangeParadigm
import io.tashtabash.lang.language.category.paradigm.WordChangeParadigm
import io.tashtabash.lang.language.lexis.*
import io.tashtabash.lang.language.lexis.SpeechPart.*
import io.tashtabash.lang.language.syntax.*
import io.tashtabash.lang.language.syntax.clause.construction.AddAdverb
import io.tashtabash.lang.language.syntax.clause.construction.AddParticle
import io.tashtabash.lang.language.syntax.clause.construction.ApplyCategory
import io.tashtabash.lang.language.syntax.clause.construction.Auxiliary
import io.tashtabash.lang.language.syntax.clause.construction.CopulaConstruction
import io.tashtabash.lang.language.syntax.clause.construction.SerialAuxiliary
import io.tashtabash.lang.language.syntax.clause.construction.VerbConstruction
import io.tashtabash.lang.language.syntax.clause.description.AdjunctType
import io.tashtabash.lang.language.syntax.clause.description.ObjectType
import io.tashtabash.lang.language.syntax.context.ContextValue.TimeContext
import io.tashtabash.lang.language.syntax.context.ContextValue.TypeContext
import io.tashtabash.lang.language.syntax.matcher.AllMatcher
import io.tashtabash.lang.language.syntax.matcher.DoubleTypedSpeechPartMatcher
import io.tashtabash.lang.language.syntax.matcher.GovernedTypedSpeechPartMatcher
import io.tashtabash.lang.language.syntax.matcher.SyntaxRelationMatcher
import io.tashtabash.lang.language.syntax.matcher.TypedSpeechPartMatcher
import io.tashtabash.lang.language.syntax.matcher.UniversalMatcher
import io.tashtabash.lang.utils.values
import io.tashtabash.random.GenericSSO
import io.tashtabash.random.singleton.*
import io.tashtabash.random.withProb
import kotlin.collections.plus
import kotlin.collections.plusAssign
import kotlin.collections.set


class SyntaxLogicGenerator(
    val changeParadigm: WordChangeParadigm,
    val syntaxParadigm: SyntaxParadigm,
    val auxGenerator: AuxGenerator
) {
    private val verbConstructionsLayer: MutableList<Pair<ContextMatcher, VerbConstruction>> = mutableListOf()
    private val additionalSyntaxRelations = mutableListOf(SyntaxRelation.Manner)

    fun generateSyntaxLogic(): Pair<SyntaxLogic, WordOrder> {
        generateVerbForms()
        val baseSyntaxLogic = SyntaxLogic(
            generateVerbArgumentSolver(),
            generateGovernanceSolver(),
            generateSyntaxRelationSolver(),
            generateNumberCategorySolver(),
            generateGenderCategorySolver(),
            generateDeixisCategorySolver(),
            changeParadigm.getParadigm(PersonalPronoun.toDefault())[inclusivityName],
            verbConstructions = VerbFormResolver(verbConstructionsLayer)
        )
        // The only Nominal Neg use
        if (syntaxParadigm.copula.copula.any { it.value in listOf(CopulaConstruction.None, CopulaConstruction.Particle) })
            additionalSyntaxRelations += SyntaxRelation.NegativeParticle
        val wordOrderGenerator = WordOrderGenerator(additionalSyntaxRelations)
        val wordOrder = wordOrderGenerator.generateWordOrder(syntaxParadigm)

        return baseSyntaxLogic.let {
            it.copy(transformers = TransformerGenerator(changeParadigm, it, wordOrder, wordOrderGenerator)
                .generateTransformers())
        } to wordOrder
    }

    private fun generateGovernanceSolver(): List<Pair<SyntaxRelationMatcher, CategoryValues>> {
        val solver = generateCopulaCaseSolver()
        solver += generateVerbCaseSolver()
        collapseSyntaxRelationSolver(solver, listOf(SyntaxRelation.Agent, SyntaxRelation.SubjectCompliment))

        return solver
    }

    private fun generateCopulaCaseSolver(): MutableList<Pair<SyntaxRelationMatcher, CategoryValues>> {
        val copulaCaseSolver: MutableList<Pair<SyntaxRelationMatcher, CategoryValues>> = mutableListOf()

        val copulas = syntaxParadigm.copula.copula.map { it.value }

        for (speechPartParadigm in changeParadigm.nominalParadigms)
            for (copula in copulas) {
                copulaCaseSolver += DoubleTypedSpeechPartMatcher(
                    SyntaxRelation.Agent,
                    copula.copulaSpeechPart,
                    speechPartParadigm.speechPart
                ) to chooseValues(
                    listOf(Nominative.withProb(.9), Absolutive.withProb(.9), Ergative.withProb(.1), Accusative.withProb(.1))
                        .filter { it.value in speechPartParadigm.getCategoryValues(caseName) }
                )

                copulaCaseSolver += DoubleTypedSpeechPartMatcher(
                    SyntaxRelation.SubjectCompliment,
                    copula.copulaSpeechPart,
                    speechPartParadigm.speechPart
                ) to chooseValues(
                    listOf(Nominative.withProb(.5), Absolutive.withProb(.5), Ergative.withProb(.5), Accusative.withProb(.5))
                        .filter { it.value in speechPartParadigm.getCategoryValues(caseName) }
                )
            }

        return copulaCaseSolver
    }

    private fun chooseValues(values: List<GenericSSO<out CaseValue>>): List<CategoryValue> =
        values.randomUnwrappedElementOrNull()
            ?.let { listOf(it) }
            ?: emptyList()

    private fun generateSyntaxRelationSolver(): List<Pair<SyntaxRelationMatcher, CategoryValues>> {
        val syntaxRelationSolver = mutableListOf<Pair<SyntaxRelationMatcher, CategoryValues>>()

        // Generate the default cases
        for (speechPartParadigm in changeParadigm.nominalParadigms) {
            for (adjunctType in AdjunctType.entries)
                syntaxRelationSolver += TypedSpeechPartMatcher(adjunctType.relation, speechPartParadigm.speechPart) to
                        CaseGenerator(speechPartParadigm).findCaseValues(adjunctType.caseValue)

            syntaxRelationSolver += TypedSpeechPartMatcher(SyntaxRelation.Possessor, speechPartParadigm.speechPart) to
                    CaseGenerator(speechPartParadigm).findCaseValues(Genitive)
        }

        collapseSyntaxRelationSolver(
            syntaxRelationSolver,
            AdjunctType.entries.map { it.relation } + SyntaxRelation.Possessor,
        )

        // Generate exceptions in the paradigm
        for (speechPartParadigm in changeParadigm.nominalParadigms)
            for ((value, probability) in additionalCasePossibilities)
                probability.chanceOf {
                    val (syntaxRelation, caseValue) = value

                    syntaxRelationSolver += TypedSpeechPartMatcher(syntaxRelation, speechPartParadigm.speechPart) to
                            CaseGenerator(speechPartParadigm).findCaseValues(caseValue)
                }

        return syntaxRelationSolver.reversed()
    }

    private fun generateVerbForms() {
        generateHabPrs()
        generateAnalyticalFut()
        generatePot()
        generateQuestion()
    }

    private fun generateHabPrs() {
        for (speechPart in changeParadigm.getSpeechParts(Verb)) {
            val tenseCategory = changeParadigm.getParadigm(speechPart)[tenseName]
                ?: continue

            tenseCategory.getOrNull(TenseValue.Present)
                ?.let { cat ->
                    .8.chanceOf {
                        verbConstructionsLayer += rule { speechPart + TimeContext.Regular be ApplyCategory(cat.categoryValue) }
                    }
                }
        }
        addAuxVerbConstruction(TimeContext.Regular) { speechPart ->
            verbConstructionsLayer.none { it.first == speechPart.toMatcher() + TimeContext.Regular.toMatcher() }
        }
        .1.chanceOf {
            addAuxVerbConstruction(TimeContext.Present) {
                .9.testProbability()
            }
        }
    }

    private fun generateAnalyticalFut() =
        .8.chanceOf {
            addAuxVerbConstruction(TimeContext.Future) { speechPart ->
                changeParadigm.getParadigm(speechPart)[tenseName]
                    ?.getActualOrNull(TenseValue.Future) == null
            }
            for (speechPart in changeParadigm.getSpeechParts(Verb)) { // Copy for FarFuture
                verbConstructionsLayer.firstOrNull { it.first == speechPart.toMatcher() + TimeContext.Future.toMatcher() }
                    ?.let {
                        verbConstructionsLayer += rule { speechPart + TimeContext.FarFuture be it.second }
                    }
                verbConstructionsLayer.firstOrNull { it.first == speechPart.toMatcher() + TimeContext.Future.toMatcher() }
                    ?.let {
                        verbConstructionsLayer += rule { speechPart + TimeContext.FarFuture be it.second }
                    }
            }
        } otherwise { // Try to use Potential for Fut if available
            for (speechPart in changeParadigm.getSpeechParts(Verb)) {
                val potentialValue = changeParadigm.getParadigm(speechPart)[moodName]
                    ?.getActualOrNull(MoodValue.Potential)
                    ?.categoryValue
                    ?: continue
                verbConstructionsLayer += rule { speechPart + TimeContext.Future be ApplyCategory(potentialValue) }
            }
        }

    private fun generatePot() {
        val defaultPotentialConstruction = listOf(
            AddAdverb("is.able").withProb(1.0),
            SerialAuxiliary(auxGenerator.order, "can").withProb(1.0),
            Auxiliary(auxGenerator.order, listOf(TenseValue.Present), auxGenerator.chooseDerivationType(), "can")
                .withProb(10.0),
        ).randomUnwrappedElement()

        for (speechPart in changeParadigm.getSpeechParts(Verb)) {
            changeParadigm.getParadigm(speechPart)[moodName]
                ?.getActualOrNull(MoodValue.Potential)
                ?.let {
                    verbConstructionsLayer += rule { speechPart + TypeContext.Potential be ApplyCategory(it.categoryValue) }
                    .95.chanceOf {
                        continue // Only a small chance to add a construction on top
                    }
                }

            verbConstructionsLayer += rule {
                speechPart + TypeContext.Potential be defaultPotentialConstruction
            }
        }
    }

    private fun generateQuestion() {
        .4.chanceOf {
            return
        }

        additionalSyntaxRelations += SyntaxRelation.QuestionMarker
        verbConstructionsLayer += rule {
            Verb + TypeContext.GeneralQuestion be AddParticle("question_marker", SyntaxRelation.QuestionMarker)
        }
    }

    private fun addAuxVerbConstruction(
        timeContext: TimeContext,
        additionPredicate: (TypedSpeechPart) -> Boolean,
    ) {
        val auxMeaning = auxMeanings.getValue(timeContext)
            .randomUnwrappedElement()
        var governedTense: TenseValue? = null
        val governedDerivation = auxGenerator.chooseDerivationType()

        for (speechPart in changeParadigm.getSpeechParts(Verb)) {
            val tenseCategory = changeParadigm.getParadigm(speechPart)[tenseName]
                ?: continue

            if (additionPredicate(speechPart)) {
                if (governedTense == null)
                    governedTense = auxCategories.getValue(timeContext)
                        .filter { c -> c.value in tenseCategory.actualSourcedValues.map { it.categoryValue } }
                        .randomUnwrappedElementOrNull()
                if (governedTense == null)
                    continue

                tenseCategory.getActualOrNull(governedTense)
                    ?.let { cat ->
                        verbConstructionsLayer += rule { speechPart + timeContext be ApplyCategory(cat.categoryValue) }
                        verbConstructionsLayer += rule {
                            speechPart + timeContext be
                                Auxiliary(auxGenerator.order, listOf(cat.categoryValue), governedDerivation, auxMeaning)
                        }
                    }
            }
        }
    }

    private fun generateVerbCaseSolver(): List<Pair<SyntaxRelationMatcher, CategoryValues>> {
        val result: MutableList<Pair<SyntaxRelationMatcher, CategoryValues>> = mutableListOf()
        val cases = changeParadigm[caseName].actualValues

        if (Ergative in cases) {
            val defaultCase = cases.first { it in listOf(Absolutive, Nominative) }
            .05.chanceOf {
                // Use Acc if present
                val patientCase = cases.first { it in listOf(Accusative, Ergative) }
                result += GovernedTypedSpeechPartMatcher(SyntaxRelation.Agent, PersonalPronoun.toDefault()) to
                        listOf(defaultCase)
                result += GovernedTypedSpeechPartMatcher(SyntaxRelation.Patient, PersonalPronoun.toDefault()) to
                        listOf(patientCase)
            }
            result += AllMatcher(SyntaxRelation.Agent) to listOf(Ergative)
            result += AllMatcher(SyntaxRelation.Patient) to listOf(defaultCase)
            result += AllMatcher(SyntaxRelation.Argument) to listOf(defaultCase)
        } else if (Nominative in cases && Accusative in cases) {
            result += AllMatcher(SyntaxRelation.Agent) to listOf(Nominative)
            result += AllMatcher(SyntaxRelation.Patient) to listOf(Accusative)
            result += AllMatcher(SyntaxRelation.Argument) to listOf(Nominative)
        } else
            result += UniversalMatcher to listOf()

        return result
    }

    private fun generateVerbArgumentSolver(): Map<Pair<TypedSpeechPart, ObjectType>, SyntaxRelation> {
        val solver = mutableMapOf<Pair<TypedSpeechPart, ObjectType>, SyntaxRelation>()

        for (verbType in changeParadigm.getSpeechParts(Verb)) {
            additionalVerbTypes.firstOrNull { it.speechPart.subtype == verbType.subtype }
                ?.let { additionalVerbType ->
                    for (mainObjectType in additionalVerbType.syntaxRelations)
                        solver[verbType to mainObjectType] = mainRolePossibilities.getValue(mainObjectType)
                            .randomUnwrappedElement()
                }
            if (verbType.subtype == auxSubtype)// Aux can still be used standalone (like "go")
                for ((type, options) in mainRolePossibilities.entries.sortedBy { it.key })
                    solver[verbType to type] = options.randomUnwrappedElement()
        }

        return solver
    }

    private fun generateNumberCategorySolver() = changeParadigm.categories
        .filterIsInstance<Number>()
        .firstOrNull()
        ?.takeIf { it.actualValues.isNotEmpty() }
        ?.let { numberCategory ->
            val values = numberCategory.actualValues

            val paucalLowerBound = if (Dual in values) 3 else 2
            val paucalUpperBound = RandomSingleton.random.nextInt(paucalLowerBound + 1, paucalLowerBound + 9)
            val paucalBound = paucalLowerBound..paucalUpperBound

            val numberCategorySolver = values.associateWith {
                when (it) {
                    Singular -> 1..1
                    Dual -> 2..2
                    Paucal -> paucalBound
                    Plural -> 2..Int.MAX_VALUE
                }
            }.toMutableMap()

            if (Dual in values)
                numberCategorySolver[Plural] = 3..Int.MAX_VALUE
            else 0.05.chanceOf {
                numberCategorySolver[Plural] = 3..Int.MAX_VALUE
                numberCategorySolver[Singular] = 1..2
                if (Paucal in values)
                    numberCategorySolver[Paucal] = 3..paucalUpperBound
            }

            if (Paucal in values)
                numberCategorySolver[Plural] = (paucalBound.last + 1)..Int.MAX_VALUE

            val allForm =
                if (Plural in values) Plural
                else Singular

            NumberCategorySolver(numberCategorySolver, allForm)
        }

    private fun generateGenderCategorySolver() = changeParadigm.categories
        .filterIsInstance<NounClass>()
        .firstOrNull()
        ?.takeIf { it.actualValues.isNotEmpty() }
        ?.let { genderCategory ->
            val genderCategorySolver = genderCategory.actualValues
                .associateWith { it }
                .toMutableMap()

            val absentGenders = genderCategory.allPossibleValues
                .filter { it !in genderCategory.actualValues }

            for (gender in absentGenders) genderCategorySolver[gender] = when (gender) {
                Female -> listOf(NounClassValue.Person, Common, Neutral)
                    .firstOrNull { it in genderCategory.actualValues }
                    ?: genderCategory.actualValues.randomElement()
                Male -> listOf(NounClassValue.Person, Common, Neutral)
                    .firstOrNull { it in genderCategory.actualValues }
                    ?: genderCategory.actualValues.randomElement()
                Neutral -> listOf(Female, Male, Common).filter { it in genderCategory.actualValues }.randomElement()
                Common -> Neutral.takeIf { it in genderCategory.actualValues }
                    ?: listOf(Female, Male).filter { it in genderCategory.actualValues }.randomElementOrNull()
                    ?: genderCategory.actualValues.randomElement()

                NounClassValue.Person -> listOf(Common, Neutral).firstOrNull { it in genderCategory.actualValues }
                    ?: listOf(Female, Male).filter { it in genderCategory.actualValues }.randomElement()

                Plant -> Neutral.takeIf { it in genderCategory.actualValues }
                    ?: listOf(Female, Male, Common).filter { it in genderCategory.actualValues }.randomElement()

                Fruit -> Neutral.takeIf { it in genderCategory.actualValues }
                    ?: listOf(Female, Male, Common).filter { it in genderCategory.actualValues }.randomElement()

                LongObject -> Neutral.takeIf { it in genderCategory.actualValues }
                    ?: listOf(Female, Male, Common).filter { it in genderCategory.actualValues }.randomElement()
            }

            genderCategorySolver
        }

    private fun generateDeixisCategorySolver(): Map<Pair<DeixisValue?, TypedSpeechPart>, CategoryValues> {
        val deixisCategorySolver: MutableMap<Pair<DeixisValue?, TypedSpeechPart>, CategoryValues> = mutableMapOf()

        for (speechPart in changeParadigm.speechParts) {
            val deixisValues = changeParadigm.getParadigm(speechPart)
                .getCategoryValues(deixisName)
            val definitenessValues = changeParadigm.getParadigm(speechPart)
                .getCategoryValues(definitenessName)

            val indefiniteArticleWrapped = definitenessValues
                .firstOrNull { it == DefinitenessValue.Indefinite }
                ?.let { setOf(it) }
            val definiteArticleWrapped = definitenessValues
                .firstOrNull { it == DefinitenessValue.Definite }
                ?.let { setOf(it) }
            val definiteArticleOrUndefined = definiteArticleWrapped ?: setOf(Undefined)

            val naiveSolver = deixisValues.map {
                it as DeixisValue
                it to setOf<CategoryValue>(it)
            }.toMap().toMutableMap<DeixisValue?, Set<CategoryValue>>()

            if (deixisValues.isNotEmpty()) {
                naiveSolver[null] = setOf()

                val absentDeixis = changeParadigm.getParadigm(speechPart)
                    .getValue(deixisName)
                    .category
                    .allPossibleValues
                    .filter { it !in deixisValues }
                    .map { it as DeixisValue }

                for (deixis in absentDeixis) naiveSolver[deixis] = when (deixis) {
                    Undefined -> definiteArticleWrapped ?: setOf()
                    Proximal -> definiteArticleOrUndefined
                    Medial -> deixisValues.randomPresent(Proximal, Distant) ?: definiteArticleOrUndefined
                    Distant -> definiteArticleOrUndefined
                    ProximalAddressee -> deixisValues.randomPresent(Proximal, Distant) ?: definiteArticleOrUndefined
                    Unseen -> deixisValues.randomPresent(Proximal, Distant) ?: definiteArticleOrUndefined
                    DistantHigher -> deixisValues.randomPresent(Distant) ?: definiteArticleOrUndefined
                    DistantLower -> deixisValues.randomPresent(Distant) ?: definiteArticleOrUndefined
                }
            }

            val definitenessNecessity = changeParadigm.getParadigm(speechPart)[definitenessName]
                ?.compulsoryData?.isCompulsory ?: false

            if (definitenessNecessity)
                for (deixis in DeixisValue::class.values() + listOf<DeixisValue?>(null)) when (deixis) {
                    null -> indefiniteArticleWrapped?.let {
                        naiveSolver[deixis] = (naiveSolver.getOrDefault(deixis, setOf()) + it).toSet()
                    }
                    else -> definiteArticleWrapped?.let {
                        naiveSolver[deixis] = (naiveSolver.getOrDefault(deixis, setOf()) + it).toSet()
                    }
                }

            for ((t, u) in naiveSolver)
                deixisCategorySolver[t to speechPart] = u.toList()
        }

        return deixisCategorySolver
    }

    private fun CategoryValues.randomPresent(vararg values: CategoryValue) = values.toList()
        .filter { it in this }
        .randomElementOrNull()
        ?.let { setOf(it) }
}

private val auxMeanings = mapOf<TimeContext, List<GenericSSO<String>>>(
    TimeContext.Future to
            listOf("will".withProb(.1), "be".withProb(.1), "become".withProb(.1), "go".withProb(.1)),
    TimeContext.Regular to
            listOf("be".withProb(.5), "do".withProb(.1)),
    TimeContext.Present to // The same as for Regular
            listOf("be".withProb(.5), "do".withProb(.1)),
)

private val auxCategories = mapOf<TimeContext, List<GenericSSO<TenseValue>>>(
    // Past is doubtful, but I have to test it
    TimeContext.Future to listOf(TenseValue.Present.withProb(.9), TenseValue.Past.withProb(.1)),
    TimeContext.Regular to listOf(TenseValue.Present.withProb(.9)),
    TimeContext.Present to listOf(TenseValue.Present.withProb(.9)), // The same as for Regular
)

val additionalCasePossibilities = listOf(
    (SyntaxRelation.Benefactor to Dative).withProb(.5),
    (SyntaxRelation.Destination to Accusative).withProb(.25),
    (SyntaxRelation.Destination to Nominative).withProb(.25),
    (SyntaxRelation.Source to Genitive).withProb(.05),
    (SyntaxRelation.Instrument to Locative).withProb(.05),
    (SyntaxRelation.Instrument to Dative).withProb(.05),
)

class CaseGenerator(val speechPartParadigms: List<SpeechPartChangeParadigm>) {
    constructor(speechPartParadigm: SpeechPartChangeParadigm) : this(listOf(speechPartParadigm))

    fun isPossible(caseValue: CaseValue): Boolean {
        try {
            findCaseValues(caseValue)
            return true
        } catch (e: GeneratorException) {
            return false
        }
    }

    fun findCaseValues(caseValue: CaseValue): CategoryValues {
        val caseValues = getPresentValues(caseName)
        val adpositionValues = getPresentValues(adpositionName)
        val governedCase = generateAdpositionGovernanceCase()

        return findCaseWrapped(caseValues, caseValue)
            ?: (governedCase + findAdpositionForCase(adpositionValues, caseValue))
    }

    private fun generateAdpositionGovernanceCase(): CategoryValues {
        val isAnyCompulsory = speechPartParadigms.any { it[caseName]?.compulsoryData?.isCompulsory == true }
        // Adposition governs no case when it isn't compulsory
        if (!isAnyCompulsory) .5.chanceOf {
            return listOf()
        }

        val caseValues = getPresentValues(caseName)
        val possibleCases = listOf(Oblique, Absolutive) +
                listOf(Accusative, Dative, Nominative).shuffled(RandomSingleton.random)

        return possibleCases.firstNotNullOfOrNull { findCaseWrapped(caseValues, it) }
            ?: if (isAnyCompulsory)
                throw GeneratorException("Can't generate compulsory governed case")
            else emptyList()
    }

    private fun getPresentValues(paradigmName: String): CategoryValues =
        speechPartParadigms.map { it.getCategoryValues(paradigmName) }
            .reduce { acc, c -> acc.intersect(c).toList() }

    private fun findCaseWrapped(caseValues: List<CategoryValue>, caseValue: CaseValue): List<CategoryValue>? =
        caseValues.firstOrNull { it == caseValue }
            ?.let { listOf(it) }

    private fun findAdpositionForCase(adpositionValues: List<CategoryValue>, caseValue: CaseValue): List<CategoryValue> {
        return adpositionValues.firstOrNull { it.semanticsCore.meaningCluster == caseValue.semanticsCore.meaningCluster }
            ?.let { listOf(it) }
            ?: emptyList()
    }
}


fun collapseSyntaxRelationSolver(
    solver: MutableList<Pair<SyntaxRelationMatcher, CategoryValues>>,
    relations: List<SyntaxRelation> = solver.mapNotNull { it.first.targetSyntaxRelation }.distinct(),
) {
    // Remove duplicates
    var i = 0
    while (i < solver.size - 1) {
        val (matcher, values) = solver[i]
        val isDuplicate = (i + 1 until solver.size)
            .any { j -> solver[j].first.isWider(matcher) && solver[j].second == values }

        if (isDuplicate)
            solver.removeAt(i)
        else i++
    }

    // Unite rules
    for (relation in relations) {
        val generalMatcher = AllMatcher(relation)
        val relevantEntries = solver.filter {
            it.first.let { m -> generalMatcher.isWider(m) }
        }

        if (relevantEntries.isEmpty())
            continue
        val firstCategories = relevantEntries[0].second
        if (relevantEntries.any { it.second != firstCategories })
            continue // The matchers result in different categories
        if (solver.any { (m, vs) -> m.isWider(relevantEntries[0].first) && vs != firstCategories })
            continue // There are wider matchers w/ diff values, so `relevantEntries` probably don't cover all cases

        solver.removeIf {
            it.first.let { m -> generalMatcher.isWider(m) }
        }
        solver += generalMatcher to firstCategories
    }
}
