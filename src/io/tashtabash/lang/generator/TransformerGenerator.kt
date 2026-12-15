package io.tashtabash.lang.generator

import io.tashtabash.lang.language.category.*
import io.tashtabash.lang.language.category.paradigm.WordChangeParadigm
import io.tashtabash.lang.language.lexis.*
import io.tashtabash.lang.language.lexis.SpeechPart.*
import io.tashtabash.lang.language.lexis.SpeechPart.PersonalPronoun
import io.tashtabash.lang.language.syntax.RandomOrder
import io.tashtabash.lang.language.syntax.SyntaxLogic
import io.tashtabash.lang.language.syntax.SyntaxRelation.*
import io.tashtabash.lang.language.syntax.WordOrder
import io.tashtabash.lang.language.syntax.clause.syntax.SyntaxNodeTag
import io.tashtabash.lang.language.syntax.transformer.*
import io.tashtabash.lang.utils.thenTake
import io.tashtabash.random.singleton.chanceOf
import io.tashtabash.random.singleton.testProbability
import io.tashtabash.random.withProb
import kotlin.collections.List


class TransformerGenerator(
    val changeParadigm: WordChangeParadigm,
    val syntaxLogic: SyntaxLogic,
    val wordOrder: WordOrder,
    val wordOrderGenerator: WordOrderGenerator,
) {
    fun generateTransformers(): List<Pair<SyntaxNodeMatcher, Transformer>> = listOfNotNull(
        // Word order
        .05.testProbability() thenTake {
            has(SemanticsTag("trans")) + Agent.matches(of(Noun)) + Patient.matches(of(PersonalPronoun)) then {
                RemapOrderTransformer(mapOf(Agent to Patient, Patient to Agent))
            }
        }
    ) +
            generateSovMovement() +
            generateTopicMarking() +
            generateDeixisSimplifier() +
            generateDefinitivenessSimplifier() +
            generateDrop() +
            generateTopicMovement()

    private fun generateSovMovement(): List<Pair<SyntaxNodeMatcher, Transformer>> {
        val mainOrder = wordOrder.sovOrder
        val exceptions = mutableMapOf<SyntaxNodeMatcher, RandomOrder>()

        val types = listOf(
            has(negationName).withProb(.1),
            has(SyntaxNodeTag.Question).withProb(.01)
        )

        for (type in types)
            type.probability.chanceOf {
                exceptions[type.value] = wordOrderGenerator
                    .generateSimpleSovOrder(mainOrder.name + " None Two") // I don't want them showing up
            }

        return exceptions.flatMap { (type, order) -> listOf(// Only those 2 types in order to not include Aux
            of(Verb.toDefault()) + type then { ChangeOrderTransformer(order) },
            of(Verb.toIntransitive()) + type then {
                ChangeOrderTransformer(order) + RemapOrderTransformer(mapOf(Agent to Argument))
            },
        ) }
    }

    private fun generateTopicMovement() = listOfNotNull(
        .9.testProbability() thenTake {
            has(SyntaxNodeTag.Topic) then {
                PutFirstTransformer(Predicate) // Assume all topics are children of Predicates
            }
        }
    )

    // The "subject is marked as a topic" rule is generated for all speech parts if at all
    // Since there are no relative clauses now, the rule doesn't check if the verb is of the main clause
    private fun generateTopicMarking(): List<Pair<SyntaxNodeMatcher, Transformer>> {
        // Simply take all nominals, no asymmetries
        val affectedNominals = changeParadigm.speechParts
            .filter(::isNominal)

        return listOfNotNull(
            // Create a rule only for simple governance systems where all nominals get the same case
            affectedNominals
                .all { syntaxLogic.resolveGovernedCategories(Verb.toDefault(), Agent, it).contains(CaseValue.Nominative) }
                    thenTake {
                        of(Verb) + Agent.matches(of(affectedNominals)) then {
                            transform(Agent) {
                                remove(caseName, adpositionName) + add(Topic) + add(SyntaxNodeTag.Topic)
                            }
                        }
                    },
            affectedNominals
                .all { syntaxLogic.resolveGovernedCategories(Verb.toDefault(), Patient, it).contains(CaseValue.Absolutive) }
                    thenTake {
                        of(Verb) + Patient.matches(of(affectedNominals)) then {
                            transform(Patient) {
                                remove(caseName, adpositionName) + add(Topic) + add(SyntaxNodeTag.Topic)
                            }
                        }
                    },
            of(Verb) + Argument.matches(of(affectedNominals)) then {
                transform(Argument) {
                    remove(caseName, adpositionName) + add(Topic) + add(SyntaxNodeTag.Topic)
                }
            }
        )
            .takeIf { .8.testProbability() }
            ?: listOf()
    }

    private fun generateDeixisSimplifier() =
        changeParadigm.speechParts
            .filter(::isNominal)
            .filter {
                changeParadigm.getParadigm(it)[deixisName]
                    ?.compulsoryData
                    ?.isCompulsory == false
            }
            .map {
                of(it) + has(deixisName) + has(Possessor) then {
                    RemoveCategoryTransformer(deixisName)
                }
            }
            .filter { .5.testProbability() }

    private fun generateDefinitivenessSimplifier() =
        changeParadigm.speechParts
            .filter(::isNominal)
            .filter {
                changeParadigm.getParadigm(it)[definitenessName]
                    ?.compulsoryData
                    ?.isCompulsory == false
            }
            .map {
                of(it) + has(definitenessName) + has(Possessor) then {
                    RemoveCategoryTransformer(definitenessName)
                }
            }
            .filter { .5.testProbability() }

    private fun generateDrop(): List<Pair<SyntaxNodeMatcher, Transformer>> {
        val transformers = mutableListOf<Pair<SyntaxNodeMatcher, Transformer>>()
        val pronounCategories = changeParadigm.getParadigm(PersonalPronoun.toDefault())
            .categories

        for (verbParadigm in changeParadigm.getParadigms(Verb)) {
            val verbalCategories = verbParadigm.categories

            for (relation in resolvePossibleArguments(verbParadigm.speechPart)) {
                val roleAgreementCategories = verbalCategories
                    .filter { it.source is CategorySource.Agreement && relation in it.source.relation }
                val unrepresentedCategoriesNumber = pronounCategories.size - roleAgreementCategories.size
                // .95 at 0, .01 at +Inf; the more categories are lost with the drop, the less is the probability
                // Yes, even patients w/o any categories on the verb can be dropped
                val dropProb = .01 + .94 / (1.0 + unrepresentedCategoriesNumber * unrepresentedCategoriesNumber)

                dropProb.chanceOf {
                    transformers += of(verbParadigm.speechPart) + relation.matches(of(PersonalPronoun)) then {
                        RelationTransformer(relation, DropTransformer)
                    }
                }
            }
        }

        return transformers
    }

    private fun resolvePossibleArguments(speechPart: TypedSpeechPart) =
        when (speechPart.subtype) {
            defaultSubtype -> listOf(Agent, Patient)
            intransitiveSubtype -> listOf(Argument)
            else -> syntaxLogic.resolvePossibleArguments(speechPart)
        }
}

infix fun SyntaxNodeMatcher.then(expr: () -> Transformer): Pair<SyntaxNodeMatcher, Transformer> =
    this to expr()
