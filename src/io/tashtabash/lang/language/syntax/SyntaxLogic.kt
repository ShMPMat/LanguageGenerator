package io.tashtabash.lang.language.syntax

import io.tashtabash.lang.language.*
import io.tashtabash.lang.language.category.*
import io.tashtabash.lang.language.category.paradigm.SourcedCategory
import io.tashtabash.lang.language.category.paradigm.SourcedCategoryValue
import io.tashtabash.lang.language.category.paradigm.SourcedCategoryValues
import io.tashtabash.lang.language.category.paradigm.SpeechPartChangeParadigm
import io.tashtabash.lang.language.category.value.CategoryValue
import io.tashtabash.lang.language.category.value.CategoryValues
import io.tashtabash.lang.language.lexis.SpeechPart
import io.tashtabash.lang.language.lexis.TypedSpeechPart
import io.tashtabash.lang.language.syntax.clause.construction.ApplyCategory
import io.tashtabash.lang.language.syntax.clause.construction.VerbConstruction
import io.tashtabash.lang.language.syntax.clause.description.ObjectType
import io.tashtabash.lang.language.syntax.clause.realization.PredicateClause
import io.tashtabash.lang.language.syntax.clause.syntax.SyntaxNode
import io.tashtabash.lang.language.syntax.context.DescriptionContext
import io.tashtabash.lang.language.syntax.context.ContextValue.*
import io.tashtabash.lang.language.syntax.matcher.MatchPayload
import io.tashtabash.lang.language.syntax.matcher.SyntaxRelationMatcher
import io.tashtabash.lang.language.syntax.transformer.SyntaxNodeMatcher
import io.tashtabash.lang.language.syntax.transformer.Transformer
import kotlin.collections.firstOrNull
import kotlin.math.abs


data class SyntaxLogic(
    // Maps Description-level semantic roles to Clause-level syntactic relations
    private val verbArgumentSolver: Map<Pair<TypedSpeechPart, ObjectType>, SyntaxRelation> = mapOf(),
    // Maps Clause-level syntactic relations to specific category values (cases/adpositions)
    val governanceSolver: List<Pair<SyntaxRelationMatcher, CategoryValues>> = listOf(),
    val syntaxRelationSolver: List<Pair<SyntaxRelationMatcher, CategoryValues>> = listOf(),
    private val numberCategorySolver: NumberCategorySolver? = null,
    private val nounClassCategorySolver: Map<NounClassValue, NounClassValue>? = null,
    private val deixisDefinitenessCategorySolver: Map<Pair<DeixisValue?, TypedSpeechPart>, CategoryValues> = mapOf(),
    private val personalPronounInclusivity: SourcedCategory? = null, // WALS only knows about separate inclusive
    val transformers: List<Pair<SyntaxNodeMatcher, Transformer>> = listOf(),
    val verbConstructions: VerbFormResolver<VerbConstruction> = VerbFormResolver(),
) {
    fun resolvePronounCategories(actorValue: ActorValue, speechPart: TypedSpeechPart): CategoryValues {
        val resultCategories = mutableListOf<CategoryValue>()
        val (person, gender, amount, deixis, inclusivity) = actorValue

        resultCategories += person
        resultCategories += deixisDefinitenessCategorySolver.getOrDefault(deixis to speechPart, listOf())
        resultCategories.addNumber(amount)

        if (nounClassCategorySolver != null)
            resultCategories += nounClassCategorySolver.getValue(gender)

        inclusivity?.let { resultCategories += it } ?: run {
            if (personalPronounInclusivity?.compulsoryData?.isApplicable(resultCategories) == true)
                resultCategories += InclusivityValue.Exclusive
        }

        return resultCategories
    }

    fun resolveComplimentCategories(
        actorCompliment: ActorComplimentValue,
        speechPart: TypedSpeechPart
    ): CategoryValues {
        val resultCategories = mutableListOf<CategoryValue>()
        val (amount, deixis) = actorCompliment

        resultCategories += deixisDefinitenessCategorySolver.getOrDefault(deixis to speechPart, listOf())
        resultCategories.addNumber(amount)

        return resultCategories
    }

    private fun MutableList<CategoryValue>.addNumber(amount: Amount) {
        if (numberCategorySolver != null) {
            val number = when (amount) {
                is Amount.All -> numberCategorySolver.allForm
                is Amount.AmountValue -> numberCategorySolver.amountMap.entries
                    .firstOrNull { it.value.contains(amount.amount) }
                    ?.key
                    ?: throw LanguageException("No handler for amount ${amount.amount}")
            }
            add(number)
        }
    }

    fun resolveGovernedCategories(
        speechPart: TypedSpeechPart,
        syntaxRelation: SyntaxRelation,
        governedSpeechPart: TypedSpeechPart
    ): CategoryValues =
        governanceSolver.firstOrNull { (m) -> m.match(MatchPayload(syntaxRelation, speechPart, governedSpeechPart)) }
            ?.second
            ?: throw LanguageException("No handler for syntax relation ${syntaxRelation.name}")

    fun resolveSyntaxRelationToCase(syntaxRelation: SyntaxRelation, speechPart: TypedSpeechPart): CategoryValues =
        syntaxRelationSolver.firstOrNull { (m) -> m.match(MatchPayload(syntaxRelation, speechPart)) }
            ?.second
            ?: throw LanguageException("No handler for syntax relation ${syntaxRelation.name} $speechPart")

    fun resolveCopulaForm(language: Language, verbType: TypedSpeechPart, context: DescriptionContext): List<SourcedCategoryValue> =
        resolveTime(language, verbType, context)

    fun applyConstruction(clause: PredicateClause, context: DescriptionContext, language: Language): PredicateClause =
        resolveConstruction(clause.head.semanticsCore.speechPart, context, language)
            .fold(clause) { clause: PredicateClause, construction ->
                construction.apply(clause, language)
            }

    fun resolveConstruction(verbType: TypedSpeechPart, context: DescriptionContext, language: Language): List<VerbConstruction> =
        verbConstructions.resolveAll(verbType to (context.time.first to context.type.map { it.first }))
            .let { list ->
                val result = list.toMutableList()
                val paradigm = language.changeParadigm.wordChangeParadigm
                    .getParadigm(verbType)

                // Additional ApplyCategories are applied 1st, otherwise a construction (i.e. Aux) will take them
                if (result.filterIsInstance<ApplyCategory>().none { moodName in it.parentClassNames })
                    paradigm.getValueOrEmpty(moodName, MoodValue.Indicative)
                        .takeIf { it.isNotEmpty() }
                        ?.let {
                            result.addFirst(ApplyCategory(it.map { it.categoryValue }))
                        }
                if (result.filterIsInstance<ApplyCategory>().none { tenseName in it.parentClassNames })
                    result.addFirst(
                        ApplyCategory(chooseClosestTense(paradigm, context.time.first).map { it.categoryValue })
                    )

                result
            }

    fun applyTransformers(node: SyntaxNode) {
        for ((condition, transformer) in transformers)
            if (condition.match(node))
                transformer.apply(node, this)

        for ((_, child) in node.children)
            applyTransformers(child)
    }

    fun resolveTime(language: Language, speechPart: TypedSpeechPart, context: DescriptionContext): SourcedCategoryValues {
        val (timeValue) = context.time
        return chooseClosestTense(language.changeParadigm.wordChangeParadigm.getParadigm(speechPart), timeValue)
    }

    fun resolveArgumentTypes(speechPart: TypedSpeechPart, objectType: ObjectType): SyntaxRelation =
        verbArgumentSolver.getOrDefault(speechPart to objectType, objectType.relation)

    fun resolvePossibleArguments(speechPart: TypedSpeechPart): List<SyntaxRelation> =
        verbArgumentSolver.filter { (k) -> k.first == speechPart }
            .map { it.value }

    override fun toString() = """
        |Syntax:
        |
        |Verb governance:
        |${
        verbArgumentSolver.map { (context, objectType) ->
            listOf(
                "${context.first} ",
                "treats ${context.second} ",
                "as ",
                objectType.toString()
            )
        }
            .lineUpAll()
            .joinToString("\n")
    }
        |
        |Governance for verbs & copulas:
        |
        |${
        governanceSolver.map { (context, categories) ->
            listOf(
                "$context ",
                " used cases are: ",
                categories.joinToString(", ")
            )
        }
            .lineUpAll()
            .joinToString("\n")
    }
        |
        |${
        numberCategorySolver?.amountMap?.map { (number, range) ->
            listOf("$number ", "is used for amounts $range")
        }
            ?.lineUpAll()
            ?.joinToString("\n")
            ?: ""
    }
        |All instances - ${numberCategorySolver?.allForm}
        |
        |${
        nounClassCategorySolver?.map { (g1, g2) ->
            listOf("$g1", " is seen as $g2")
        }
            ?.lineUpAll()
            ?.joinToString("\n")
            ?: ""
    }
        | 
        |${
        deixisDefinitenessCategorySolver.map { (g1, g2) ->
            listOf("${g1.first}, ", "${g1.second} ", " is expressed as $g2")
        }
            .lineUpAll()
            .joinToString("\n")
    }
        |
        |${
        syntaxRelationSolver.map { (context, categories) ->
            listOf(
                "For ${context}, ",
                " used cases are: " + categories.joinToString(", ")
            )
        }
            .lineUpAll()
            .joinToString("\n")
    }
        |
        |Analytic constructions:
        |${
        verbConstructions.rules.map { (context, construction) ->
                listOf(
                    "For ${context}, ",
                    "use: $construction",
                )
            }
                .lineUpAll()
                .joinToString("\n")
    }
        |
        |Additional rules:
        |${
            transformers.joinToString("\n") { (condition, change) ->
                "If a node $condition, then $change"
            }
    }
    """.trimMargin()
}


fun chooseClosestTense(changeParadigm: SpeechPartChangeParadigm, timeContext: TimeContext): SourcedCategoryValues {
    val timeValueNumber = timeContext.toNumber()

    val tense = changeParadigm.categories
        .firstOrNull { it.category is Tense }
        ?.actualSourcedValues
        ?.minByOrNull {
            val tenseNumber = (it.categoryValue as TenseValue).toNumber()

            abs(tenseNumber - timeValueNumber)
        }
        ?: return emptyList()

    return listOf(tense)
}

private fun TenseValue.toNumber() = when (this) {
    TenseValue.Present -> 0
    TenseValue.Future -> 10
    TenseValue.Past -> -100
    TenseValue.DayPast -> -60
    TenseValue.SomeDaysPast -> -70
    TenseValue.MonthPast -> -80
    TenseValue.YearPast -> -90
}

private fun TimeContext.toNumber() = when (this) {
    TimeContext.Present -> .0
    TimeContext.ImmediateFuture -> 7.0
    TimeContext.ImmediatePast -> -97.0
    TimeContext.Future -> 10.0
    TimeContext.FarFuture -> 20.0
    TimeContext.Past -> -100.0
    TimeContext.DayPast -> -60.0
    TimeContext.SomeDaysPast -> -70.0
    TimeContext.MonthPast -> -80.0
    TimeContext.YearPast -> -90.0
    TimeContext.LongGonePast -> -1000.0
    TimeContext.Regular -> Double.NaN
}

data class NumberCategorySolver(val amountMap: Map<NumberValue, IntRange>, val allForm: NumberValue)

typealias VerbContextInfo = Pair<TypedSpeechPart, Pair<TimeContext, List<TypeContext>>>

class VerbFormResolver<V>(val rules: List<Pair<ContextMatcher, V>> = listOf()) {
    constructor(vararg rules: Pair<ContextMatcher, V>) : this(rules.toList())

    fun resolveAll(context: VerbContextInfo): List<V> {
        val result = mutableListOf<V>()

        for ((matcher, value) in rules)
            if (matcher.match(context))
                result += value

        return result
    }
}

sealed class ContextMatcher {
    abstract fun match(context: VerbContextInfo): Boolean

    data class TimeContextMatcher(val timeContext: TimeContext) : ContextMatcher() {
        override fun match(context: VerbContextInfo) =
            context.second.first == timeContext

        override fun toString() = timeContext.toString()
    }

    data class TypeContextMatcher(val typeContext: TypeContext) : ContextMatcher() {
        override fun match(context: VerbContextInfo) =
            typeContext in context.second.second

        override fun toString() = typeContext.toString()
    }

    data class TypedSpeechPartContextMatcher(val speechPart: TypedSpeechPart) : ContextMatcher() {
        override fun match(context: VerbContextInfo) =
            context.first == speechPart

        override fun toString() = speechPart.toString()
    }

    data class SpeechPartContextMatcher(val speechPart: SpeechPart) : ContextMatcher() {
        override fun match(context: VerbContextInfo) =
            context.first.type == speechPart

        override fun toString() = speechPart.toString()
    }

    data class SumContextMatcher(val matchers: List<ContextMatcher>) : ContextMatcher() {
        override fun match(context: VerbContextInfo) =
            matchers.all { it.match(context) }

        override fun toString() = matchers.joinToString(", ")
    }
}
fun TypedSpeechPart.toMatcher() = ContextMatcher.TypedSpeechPartContextMatcher(this)
fun TimeContext.toMatcher() = ContextMatcher.TimeContextMatcher(this)
fun TypeContext.toMatcher() = ContextMatcher.TypeContextMatcher(this)
fun SpeechPart.toMatcher() = ContextMatcher.SpeechPartContextMatcher(this)

operator fun ContextMatcher.plus(other: ContextMatcher): ContextMatcher {
    val matchers = mutableListOf<ContextMatcher>()
    if (this is ContextMatcher.SumContextMatcher)
        matchers += this.matchers
    else
        matchers += this
    if (other is ContextMatcher.SumContextMatcher)
        matchers += other.matchers
    else
        matchers += other
    return ContextMatcher.SumContextMatcher(matchers)
}

class ContextResolverScope<E> {
    infix fun <E> ContextMatcher.be(value: E): Pair<ContextMatcher, E> = this to value

    private val TypedSpeechPart.matcher get() = ContextMatcher.TypedSpeechPartContextMatcher(this)
    private val SpeechPart.matcher get() = ContextMatcher.SpeechPartContextMatcher(this)
    private val TimeContext.matcher get() = ContextMatcher.TimeContextMatcher(this)
    private val TypeContext.matcher get() = ContextMatcher.TypeContextMatcher(this)

    // Convenience extensions
    operator fun TypedSpeechPart.plus(other: TimeContext) = this.matcher + other.matcher
    operator fun TypedSpeechPart.plus(other: TypeContext) = this.matcher + other.matcher
    operator fun SpeechPart.plus(other: TimeContext) = this.matcher + other.matcher
    operator fun SpeechPart.plus(other: TypeContext) = this.matcher + other.matcher
}

fun <E> rule(block: ContextResolverScope<E>.() -> Pair<ContextMatcher, E>): Pair<ContextMatcher, E> {
    return ContextResolverScope<E>().block()
}
