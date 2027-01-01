package io.tashtabash.lang.generator

import io.tashtabash.lang.language.syntax.*
import io.tashtabash.lang.language.syntax.SyntaxRelation.*
import io.tashtabash.lang.language.syntax.arranger.Arranger
import io.tashtabash.lang.language.syntax.arranger.RelationArranger
import io.tashtabash.lang.language.syntax.clause.construction.CopulaConstruction
import io.tashtabash.lang.language.syntax.clause.description.AdjunctType
import io.tashtabash.random.GenericSSO
import io.tashtabash.random.randomSublist
import io.tashtabash.random.singleton.RandomSingleton
import io.tashtabash.random.singleton.randomElement
import io.tashtabash.random.withProb


class WordOrderGenerator(val additionalSyntaxRelations: List<SyntaxRelation> = listOf()) {
    internal fun generateWordOrder(syntaxParadigm: SyntaxParadigm): WordOrder {
        val sovOrder = generateSimpleSovOrder()
        val nominalGroupOrder = generateNominalGroupOrder()
        val copulaOrder = generateCopulaOrder(
            syntaxParadigm,
            sovOrder,
            nominalGroupOrder
        )

        return WordOrder(sovOrder, copulaOrder, nominalGroupOrder)
    }

    private fun generateNominalGroupOrder(): RelationOrder {
        val result = NominalGroupOrder.entries.randomElement()

        if (NegativeParticle in additionalSyntaxRelations) {// Assume that NegativeParticle can be adnominal
            val negOrder = listOf(StaticOrder(NegativeParticle, Nominal), StaticOrder(Nominal, NegativeParticle))
                .randomElement()
            return NestedOrder(negOrder, result, Nominal)
        }

        return result
    }

    private fun generateCopulaOrder(
        syntaxParadigm: SyntaxParadigm,
        sovOrder: RandomOrder,
        nominalGroupOrder: RelationOrder
    ): Map<CopulaConstruction, Arranger> {
        val result = mutableMapOf<CopulaConstruction, Arranger>()

        for (copulaType in syntaxParadigm.copula.copula.map { it.value })
            when (copulaType) {
                CopulaConstruction.Verb -> {
                    // Nothing, will be handled by the main verbal arranger
                }
                CopulaConstruction.Particle ->
                    result[CopulaConstruction.Particle] = createParticleCopulaOrder(createDefaultCopulaOrder(sovOrder))
                CopulaConstruction.None ->
                    result[CopulaConstruction.None] =
                        swapCopulaObject(createNoCopulaOrder(createDefaultCopulaOrder(sovOrder), nominalGroupOrder))
            }

        return result
    }

    private fun createParticleCopulaOrder(it: RelationArranger) = RelationArranger(
        SubstitutingOrder(it.relationOrder, mapOf(Predicate to CopulaParticle, Patient to SubjectCompliment))
    )

    private fun createNoCopulaOrder(
        arranger: RelationArranger,
        nominalGroupOrder: RelationOrder
    ) = RelationArranger(
        NestedOrder(
            StaticOrder(
                arranger.relationOrder
                    .chooseReferenceOrder()
                    .filter { it != Predicate }
            ),
            nominalGroupOrder,// nominalGroupOrder is needed because the head of the sentence is a noun phrase
            Agent
        )
    )

    private fun createDefaultCopulaOrder(sovOrder: RandomOrder): RelationArranger =
        RelationArranger(sovOrder)

    private fun swapCopulaObject(arranger: RelationArranger) = RelationArranger(
        SubstitutingOrder(arranger.relationOrder, mapOf(Patient to SubjectCompliment))
    )

    /**
     * excludeName is used because I filter only during the additional word order creation, and the main order
     * is expected to be created by this fun, meaning that it would contain the orders comprising it in its name.
     */
    fun generateSimpleSovOrder(excludeName: String = ""): RandomOrder {
        val basicTemplate = BasicSovOrder.entries.filter { it.name !in excludeName }.randomElement()

        val (references, name) = when (basicTemplate) {
            BasicSovOrder.Two -> {
                val (t1, t2) = randomSublist(
                    BasicSovOrder.entries.take(6),
                    { it.probability },
                    RandomSingleton.random,
                    2,
                    3
                )
                val references = t1.references + t2.references
                references to "$t1 or $t2"
            }
            else -> basicTemplate.references to basicTemplate.name
        }

        return RandomOrder(injectAdditionalRelations(references), name)
    }

    private fun injectAdditionalRelations(
        references: List<GenericSSO<SyntaxRelations>>
    ): List<GenericSSO<SyntaxRelations>> {
        // All cases + Manner
        val orderedObjects = (AdjunctType.entries.map { it.relation } + additionalSyntaxRelations)
            .shuffled(RandomSingleton.random)

        return insertAtRandom(references, orderedObjects)
    }

    private fun insertAtRandom(
        references: List<GenericSSO<SyntaxRelations>>,
        elements: SyntaxRelations
    ): List<GenericSSO<SyntaxRelations>> {
        val position = RandomSingleton.random.nextInt(references.size + 1)

        return references.map {
            (it.value.take(position) + elements + it.value.drop(position))
                .withProb(it.probability)
        }
    }
}
