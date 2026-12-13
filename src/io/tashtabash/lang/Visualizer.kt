package io.tashtabash.lang

import io.tashtabash.lang.containers.WordBase
import io.tashtabash.lang.generator.LanguageGenerator
import io.tashtabash.lang.language.Language
import io.tashtabash.lang.language.analyzer.getIdenticalWordFormFraction
import io.tashtabash.lang.language.analyzer.getIdenticalWordForms
import io.tashtabash.lang.language.category.DeixisValue
import io.tashtabash.lang.language.category.InclusivityValue
import io.tashtabash.lang.language.category.NounClassValue.*
import io.tashtabash.lang.language.category.PersonValue.*
import io.tashtabash.lang.language.diachronicity.DiachronicChangeApplicator
import io.tashtabash.lang.language.diachronicity.createDefaultRules
import io.tashtabash.lang.language.getClauseAndInfoStr
import io.tashtabash.lang.language.syntax.clause.description.*
import io.tashtabash.lang.language.syntax.clause.description.AdjunctType.*
import io.tashtabash.lang.language.syntax.clause.description.MainObjectType.*
import io.tashtabash.lang.language.syntax.context.DescriptionContext
import io.tashtabash.lang.language.syntax.context.ContextValue.*
import io.tashtabash.lang.language.syntax.context.ContextValue.Amount.*
import io.tashtabash.lang.language.syntax.context.ContextValue.TimeContext.*
import io.tashtabash.lang.language.syntax.context.ContextValue.TypeContext.*
import io.tashtabash.lang.language.syntax.context.Priority.Explicit
import io.tashtabash.lang.language.syntax.context.Priority.Implicit
import io.tashtabash.lang.language.syntax.sequence.WordSequence
import io.tashtabash.random.singleton.RandomSingleton
import kotlin.random.Random


class Visualizer(val language: Language) {
    fun visualize() {
        printTestSentences()
        print("\n\n")
        print(language)
        println()
        printAdditionalLexisInfo()
    }

    private fun printTestSentences() {
        val light = NominalDescription("light", ActorComplimentValue(1))
        val mothers = NominalDescription(
            "mother",
            ActorComplimentValue(4, DeixisValue.Proximal),
            listOf(
                AdjectiveDescription("new"),
                PossessorDescription(light)
            )
        )
        val fathers = NominalDescription(
            "father",
            ActorComplimentValue(2, DeixisValue.Undefined),
            listOf(
                AdjectiveDescription("new"),
                AdjectiveDescription("high")
            )
        )
        val i = PronounDescription(
            "_personal_pronoun",
            ActorValue(First, Female, AmountValue(1), DeixisValue.Proximal, null),
        )
        val we = PronounDescription(
            "_personal_pronoun",
            ActorValue(First, Female, AmountValue(4), DeixisValue.Proximal, InclusivityValue.Inclusive),
        )
        val time = NominalDescription(
            "time",
            ActorComplimentValue(1, DeixisValue.Medial),
            listOf(AdjectiveDescription("small"))
        )
        val youDu = PronounDescription(
            "_personal_pronoun",
            ActorValue(Second, Neutral, AmountValue(2), DeixisValue.ProximalAddressee, null),
        )
        val these = PronounDescription(
            "_deixis_pronoun",
            ActorValue(Third, Neutral, AmountValue(10), DeixisValue.ProximalAddressee, null),
        )
        val hands = NominalDescription(
            "hand",
            ActorComplimentValue(2, DeixisValue.Proximal),
            listOf(PossessorDescription(i))
        )
        val home = NominalDescription("home", ActorComplimentValue(1))
        val river = NominalDescription("river", ActorComplimentValue(1))
        val firstSeeVerb = VerbDescription("see", mapOf(Experiencer to mothers, Stimulus to time))
        val secondSeeVerb = VerbDescription("see", mapOf(Experiencer to fathers, Stimulus to time))
        val thirdSeeVerb = VerbDescription("see", mapOf(Experiencer to i, Stimulus to time))
        val fourthSeeVerb = VerbDescription("see", mapOf(Experiencer to i, Stimulus to these, Location to home))
        val hearVerb = VerbDescription("hear", mapOf(Experiencer to i, Stimulus to youDu))
        val knowVerb = VerbDescription("know", mapOf(Experiencer to fathers, Stimulus to i))
        val feelVerb = VerbDescription("feel", mapOf(Experiencer to youDu, Stimulus to light))
        val sleepVerb = VerbDescription("sleep", mapOf(Argument to i))
        val buildVerb = VerbDescription("build", mapOf(Agent to i, Patient to home, Instrument to hands))
        val benBuildVerb = VerbDescription(
            "build",
            mapOf(Agent to we, Patient to home, Instrument to these, Benefactor to youDu)
        )
        val nounBenBuildVerb = VerbDescription(
            "build",
            mapOf(Agent to we, Patient to home, Instrument to these, Benefactor to fathers)
        )
        val allNounBuildVerb = VerbDescription("build", mapOf(Agent to fathers, Patient to home))
        val allPronounBuildVerb = VerbDescription("build", mapOf(Agent to i, Patient to we))
        val goHomeVerb = VerbDescription("go", mapOf(Argument to we, Destination to home, Source to river))

        val testSentencesMain = listOf(
            VerbMainClauseDescription(sleepVerb),
            VerbMainClauseDescription(firstSeeVerb),
            VerbMainClauseDescription(secondSeeVerb),
            VerbMainClauseDescription(thirdSeeVerb),
            VerbMainClauseDescription(fourthSeeVerb),
            VerbMainClauseDescription(hearVerb),
            VerbMainClauseDescription(knowVerb),
            VerbMainClauseDescription(feelVerb),
            VerbMainClauseDescription(buildVerb),
            VerbMainClauseDescription(benBuildVerb),
            VerbMainClauseDescription(nounBenBuildVerb),
            VerbMainClauseDescription(allNounBuildVerb),
            VerbMainClauseDescription(allPronounBuildVerb),
            VerbMainClauseDescription(goHomeVerb),
        )
        val testSentencesConstructions = listOf(
            CopulaMainClauseDescription(CopulaDescription(mothers, time)),
            CopulaMainClauseDescription(CopulaDescription(fathers, time)),
            CopulaMainClauseDescription(CopulaDescription(i, time)),
            PredicatePossessionDescription(i, these),
            PredicatePossessionDescription(mothers, time),
        )

        val indicativeContext = DescriptionContext(
            LongGonePast to Implicit,
            topic = Instrument // Topicalize the Instrument if present
        )
        val questionContext = DescriptionContext(
            FarFuture to Implicit,
            listOf(GeneralQuestion to Explicit)
        )
        val negationContext = DescriptionContext(
            Regular to Implicit,
            listOf(Negative to Explicit)
        )
        val potentialContext = DescriptionContext(
            Future to Implicit,
            listOf(Potential to Explicit)
        )
        val negationQuestionContext = DescriptionContext(
            Present to Implicit,
            listOf(GeneralQuestion to Explicit, Negative to Explicit)
        )

        printSampleClause(
            listOf(
                "I slept",
                "These light's new mothers saw that small time",
                "New high fathers saw that small time",
                "I saw that small time",
                "I saw these at home",
                "I heard you two",
                "New high fathers knew me",
                "You two felt light",
                "It was with these hands that I built a house",
                "It was with these that we built a house for you two",
                "It was with these that we built a house for new high fathers",
                "New high fathers built a house",
                "I built us",
                "We went home from a river",
            ).zip(testSentencesMain),
            indicativeContext,
            "Long Gone Past"
        )
        printSampleClause(
            listOf(
                "Will I sleep?",
                "Will these light's new mothers see that small time?",
                "Will new high fathers see that small time?",
                "Will I see that small time?",
                "Will I see these at home?",
                "Will I hear you two?",
                "Will new high fathers know me?",
                "Will you two feel light?",
                "Will I build a house with these hands?",
                "Will we build a house with these for you two?",
                "Will we build a house with these for new high fathers?",
                "Will new high fathers build a house?",
                "Will I build us?",
                "Will we go home from a river?",
            ).zip(testSentencesMain),
            questionContext,
            "General question"
        )
        printSampleClause(
            listOf(
                "I don't sleep",
                "These light's new mothers don't see that small time",
                "New high fathers don't see that small time",
                "I don't see that small time",
                "I don't see these at home",
                "I don't hear you two",
                "New high fathers don't know me",
                "You two don't feel light",
                "I don't build a house with these hands",
                "We don't build a house with these for you two",
                "We don't build a house with these for new high fathers",
                "New high fathers don't build a house",
                "I don't build us",
                "We don't go home from a river",
            ).zip(testSentencesMain),
            negationContext,
            "Negative (regular)"
        )
        printSampleClause(
            listOf(
                "I will be able to sleep",
                "These light's new mothers will be able to see that small time",
                "New high fathers will be able to see that small time",
                "I will be able to see that small time",
                "I will be able to see these at home",
                "I will be able to hear you two",
                "New high fathers will be able to know me",
                "You two will be able to feel light",
                "I will be able to build a house with these hands",
                "We will be able to build a house with these for you two",
                "We will be able to build a house with these for new high fathers",
                "New high fathers will be able to build a house",
                "I will be able to build us",
                "We will be able to go home from a river",
            ).zip(testSentencesMain),
            potentialContext,
            "Potential"
        )
        printSampleClause(
            listOf(
                "Am I not sleeping?",
                "Don't these light's new mothers see that small time?",
                "Don't new high fathers see that small time?",
                "Don't I see that small time?",
                "Don't I see these at home?",
                "Don't I hear you two?",
                "Don't new high fathers know me?",
                "Don't you two feel light?",
                "Am I not building a house with these hands?",
                "Aren't we building a house with these for you two?",
                "Aren't we building a house with these for new high fathers?",
                "Aren't new high fathers building a house?",
                "Am I not building us?",
                "Aren't we going home from a river?",
            ).zip(testSentencesMain),
            negationQuestionContext,
            "Negative question (present)"
        )
        printSampleClause(
            listOf(
                "These light's new mothers were that small time",
                "New high fathers were that small time",
                "I was that small time",
                "These were mine",
                "I belonged to these light's new mothers",
            ).zip(testSentencesConstructions),
            indicativeContext,
            "Constructions"
        )
        printSampleClause(
            listOf(
                "Will these light's new mothers be that small time?",
                "Will new high fathers be that small time?",
                "Will I be that small time?",
                "Will these be mine?",
                "Will I belong to these light's new mothers?",
            ).zip(testSentencesConstructions),
            questionContext,
            "Construction question"
        )
        printSampleClause(
            listOf(
                "These light's new mothers aren't that small time",
                "New high fathers aren't that small time",
                "I'm not that small time",
                "These aren't mine",
                "I don't belong to these light's new mothers",
            ).zip(testSentencesConstructions),
            negationContext,
            "Construction negation (regular)"
        )
        printSampleClause(
            listOf(
                "Aren't these light's new mothers that small time?",
                "Aren't new high fathers that small time?",
                "Aren't I that small time?",
                "Aren't these mine?",
                "Don't I belong to these light's new mothers?",
            ).zip(testSentencesConstructions),
            questionContext,
            "Construction negative question (present)"
        )
        printSampleClause(
            listOf(
                "I'm sleeping",
                "These light's new mothers see that small time",
                "New high fathers see that small time",
                "I see that small time",
                "I see these at home",
                "I hear you two",
                "New high fathers know me",
                "You two feel light",
                "I'm building a house with these hands",
                "We are building a house for you two with these",
                "We are building a house for new high fathers with these",
                "New high fathers are building a house",
                "I'm building us",
                "We are going home from a river",
            ).zip(testSentencesMain),
            DescriptionContext(Present to Implicit),
            "Present"
        )
    }

    private fun printSampleClause(
        clauses: List<Pair<String, UnfoldableClauseDescription>>,
        context: DescriptionContext,
        comment: String
    ) {
        println("$comment:")

        for ((description, clause) in clauses) {
            printSampleClause(clause, context)
            println(description)
            println("=")
        }

        println()
        println()
    }

    private fun printSampleClause(clause: UnfoldableClauseDescription, context: DescriptionContext) {
        val wordSequence = clause.toClause(language, context, Random(10))
            .unfold(language, Random(10))

        println(getClauseAndInfoStr(wordSequence))
    }

    private fun printAdditionalLexisInfo() {
        val synonyms = language.lexis.words
            .groupBy { it.semanticsCore.toString() }
            .map { it.value }
            .filter { it.size > 1 }
        val homophoneStats = getIdenticalWordFormFraction(language)

        print(
            """
        |Synonyms:
        |${
                synonyms.joinToString("\n") { words ->
                    "${words.joinToString { "${it.getPhoneticRepresentation()} (${it.semanticsCore.connotations})" }} - ${words[0].semanticsCore}"
                }
            }
        |
        |Lexis size - ${language.lexis.size} words
        |
        |Derivations:
        |${
                language.lexis.words
                    .filter { it.semanticsCore.changeHistory != null }
                    .sortedBy { it.semanticsCore.computeChangeDepth(language.lexis) }
                    .joinToString("\n\n") { language.lexis.computeHistory(it) }
            }
        |
        |Collapsed meanings:
        |${
                language.lexis.words
                    .filter { it.semanticsCore.meaningCluster.size > 1 }
                    .joinToString("\n") {
                        "${it.getPhoneticRepresentation()} - ${it.semanticsCore.meaningCluster}"
                    }
            }
        |
        |Identical forms for all words (%.2f): ${homophoneStats.homophoneFormsCount}/${homophoneStats.allWordFormsCount}
        |${
                getIdenticalWordForms(language)
                    .sortedBy { -it.size }
                    .joinToString("\n\n") { words ->
                        val joinedWords = words.map { it.first }
                            .reduce(WordSequence::plus)
                        getClauseAndInfoStr(joinedWords)
                    }
            }
    """.trimMargin().format(homophoneStats.homophoneFraction)
        )
    }
}

private const val DEFAULT_SEED = 216
private fun extractSeed(args: Array<String>): Int =
    args.getOrNull(0)
        ?.toIntOrNull()
        ?: run {
            println("No generation seed provided, Using the default seed $DEFAULT_SEED")

            DEFAULT_SEED
        }

val CHANGES_NUMBER = 10
val visualizeBeforeChanges = false

/**
 * One parameter expected: a generator seed in the Int range
 */
fun main(args: Array<String>) {
    val seed = extractSeed(args)
    RandomSingleton.safeRandom = Random(seed)

    val generator = LanguageGenerator("SupplementFiles")
    val wordAmount = WordBase("SupplementFiles").baseWords.size
    var language = generator.generateLanguage(wordAmount)

    if (visualizeBeforeChanges) {
        Visualizer(language).visualize()
        println("\n\n\n\n\n\n\n\n\n\n\n\n\n")
    }

    val phonologicalRulesContainer = createDefaultRules(generator.phonemeGenerator.allPossiblePhonemes)
    val ruleApplicator = DiachronicChangeApplicator(generator.phonemeGenerator.allPossiblePhonemes, phonologicalRulesContainer)
    var messagesSize = 0
    for (i in 0 until CHANGES_NUMBER) {
        language = ruleApplicator.apply(language)
        println(ruleApplicator.messages.drop(messagesSize).joinToString("\n"))
        messagesSize = ruleApplicator.messages.size
    }
    print("\n\n")

    Visualizer(language).visualize()
}
