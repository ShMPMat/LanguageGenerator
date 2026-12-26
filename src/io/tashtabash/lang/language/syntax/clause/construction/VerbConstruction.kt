package io.tashtabash.lang.language.syntax.clause.construction

import io.tashtabash.lang.language.Language
import io.tashtabash.lang.language.category.value.CategoryValue
import io.tashtabash.lang.language.syntax.SyntaxRelation
import io.tashtabash.lang.language.syntax.clause.realization.AdverbClause
import io.tashtabash.lang.language.syntax.clause.realization.PredicateClause
import io.tashtabash.lang.language.syntax.clause.realization.SimpleAdjunctClause


interface VerbConstruction: Construction {
    val name: String

    fun apply(predicate: PredicateClause, language: Language): PredicateClause
}

data class ApplyCategory(val values: List<CategoryValue>): VerbConstruction {
    constructor(vararg values: CategoryValue): this(values.toList())

    override val name = values.joinToString()

    val parentClassNames by lazy {
        values.map { it.parentClassName }
    }

    override fun apply(predicate: PredicateClause, language: Language): PredicateClause {
        val paradigm = language.changeParadigm.wordChangeParadigm
            .getParadigm(predicate.head.semanticsCore.speechPart)
        val sourcedValues = values.map { value -> paradigm.getValue(value.parentClassName)[value] }
        val keptValues = predicate.additionalCategories
            .filter { it.categoryValue.parentClassName !in parentClassNames }

        return predicate.withCategories(keptValues + sourcedValues)
    }

    override fun toString() = "Category " + values.joinToString()
}

data class AddAdverb(override val name: String): VerbConstruction {
    override fun apply(predicate: PredicateClause, language: Language): PredicateClause {
        val adverb = language.lexis.getFunctionWord(this)

        return predicate.addAdjunct(AdverbClause(adverb))
    }

    override fun toString() = "Adverb '$name'"
}

data class AddParticle(override val name: String, val syntaxRelation: SyntaxRelation): VerbConstruction {
    override fun apply(predicate: PredicateClause, language: Language): PredicateClause {
        val particle = language.lexis.getFunctionWord(this)

        return predicate.addAdjunct(SimpleAdjunctClause(particle, syntaxRelation))
    }

    override fun toString() = "Particle '$name'"
}
