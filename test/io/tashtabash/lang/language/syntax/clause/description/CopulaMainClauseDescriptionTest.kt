package io.tashtabash.lang.language.syntax.clause.description

import io.tashtabash.lang.language.category.paradigm.*
import io.tashtabash.lang.language.lexis.IndexWordPointer
import io.tashtabash.lang.language.lexis.Lexis
import io.tashtabash.lang.language.lexis.SemanticsTag
import io.tashtabash.lang.language.lexis.SpeechPart.Noun
import io.tashtabash.lang.language.lexis.SpeechPart.Particle
import io.tashtabash.lang.language.lexis.SpeechPart.Verb
import io.tashtabash.lang.language.lexis.toDefault
import io.tashtabash.lang.language.syntax.*
import io.tashtabash.lang.language.syntax.SyntaxRelation.Agent
import io.tashtabash.lang.language.syntax.SyntaxRelation.Patient
import io.tashtabash.lang.language.syntax.arranger.RelationArranger
import io.tashtabash.lang.language.syntax.clause.construction.CopulaConstruction
import io.tashtabash.lang.language.syntax.clause.realization.CopulaSentenceClause
import io.tashtabash.lang.language.syntax.clause.realization.NominalClause
import io.tashtabash.lang.language.syntax.clause.realization.ParticleCopulaClause
import io.tashtabash.lang.language.syntax.clause.syntax.SyntaxNodeTag
import io.tashtabash.lang.language.syntax.context.DescriptionContext
import io.tashtabash.lang.language.syntax.context.ContextValue
import io.tashtabash.lang.language.syntax.context.ContextValue.TimeContext.Past
import io.tashtabash.lang.language.syntax.context.ContextValue.TypeContext.GeneralQuestion
import io.tashtabash.lang.language.syntax.context.Priority.Explicit
import io.tashtabash.lang.language.syntax.context.Priority.Implicit
import io.tashtabash.lang.language.syntax.features.CopulaPresence
import io.tashtabash.lang.language.syntax.features.PredicatePossessionPresence
import io.tashtabash.lang.language.syntax.matcher.UniversalMatcher
import io.tashtabash.lang.language.syntax.transformer.RemapOrderTransformer
import io.tashtabash.lang.language.syntax.transformer.has
import io.tashtabash.lang.language.syntax.transformer.plus
import io.tashtabash.lang.language.util.*
import io.tashtabash.random.singleton.RandomSingleton
import io.tashtabash.random.withProb
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.random.Random


internal class CopulaDescriptionTest {
    @Test
    fun `No copula set-up works`() {
        RandomSingleton.safeRandom = Random(Random.nextInt())
        // Set up WordChangeParadigm
        val wordChangeParadigm = WordChangeParadigm(
            listOf(),
            mapOf(Noun.toDefault() to SpeechPartChangeParadigm(Noun.toDefault()))
        )
        val language = makeDefLang(
            Lexis(
                listOf(
                    createNoun("i") withMeaning "dog",
                    createNoun("o") withMeaning "cat"
                )
            ),
            wordChangeParadigm,
            syntaxLogic = SyntaxLogic(
                governanceSolver = listOf(UniversalMatcher to listOf())
            ),
            syntaxParadigm = SyntaxParadigm(
                CopulaPresence(listOf(CopulaConstruction.None.withProb(1.0))),
                PredicatePossessionPresence(emptyList())
            ),
            copulaOrder = mapOf(
                CopulaConstruction.None to
                    RelationArranger(
                        SubstitutingOrder(
                            NestedOrder(defOrder, NominalGroupOrder.DNP, Agent),
                            mapOf(Patient to SyntaxRelation.SubjectCompliment)
                        )
                    )
            )
        )
        val sentenceDescription = CopulaMainClauseDescription(
            CopulaDescription(
                NominalDescription("dog", ContextValue.ActorComplimentValue(1)),
                NominalDescription("cat", ContextValue.ActorComplimentValue(1))
            )
        )
        val context = DescriptionContext(Past to Implicit)

        assertEquals(
            listOf(
                createNoun("i") withMeaning "dog",
                createNoun("o") withMeaning "cat"
            ),
            sentenceDescription.toClause(language, context, Random(Random.nextInt()))
                .unfold(language, Random(Random.nextInt()))
                .words
        )
    }

    @Test
    fun `Particle copula orders the subject and complement around the particle`() {
        val random = Random(0)
        RandomSingleton.safeRandom = random
        val subject = createNoun("i") withMeaning "dog"
        val complement = createNoun("o") withMeaning "cat"
        val particle = createWord("a", Particle) withMeaning "be"
        val order = StaticOrder(listOf(SyntaxRelation.SubjectCompliment, SyntaxRelation.CopulaParticle, Agent))
        val language = makeDefLang(
            listOf(subject, complement, particle),
            WordChangeParadigm(
                listOf(),
                mapOf(
                    Noun.toDefault() to SpeechPartChangeParadigm(Noun.toDefault()),
                    Particle.toDefault() to SpeechPartChangeParadigm(Particle.toDefault())
                )
            ),
            syntaxLogic = SyntaxLogic(governanceSolver = listOf(UniversalMatcher to listOf())),
            copulaOrder = mapOf(CopulaConstruction.Particle to RelationArranger(order))
        )
        val clause = ParticleCopulaClause(
            particle,
            NominalClause(subject, listOf()),
            NominalClause(complement, listOf())
        )

        assertEquals(
            listOf(complement, particle, subject),
            CopulaSentenceClause(clause, listOf()).unfold(language, random).words
        )
    }

    @Test
    fun `Verbal copula is affected by the default word order transformers`() {
        RandomSingleton.safeRandom = Random(Random.nextInt())
        // Set up WordChangeParadigm
        val wordChangeParadigm = WordChangeParadigm(
            listOf(),
            mapOf(
                Noun.toDefault() to SpeechPartChangeParadigm(Noun.toDefault()),
                Verb.toDefault() to SpeechPartChangeParadigm(Verb.toDefault()),
            )
        )
        val language = makeDefLang(
            Lexis(
                listOf(
                    createNoun("i") withMeaning "dog",
                    createNoun("o") withMeaning "cat",
                    createTransVerb("o") withMeaning "be"
                ),
                mapOf(CopulaConstruction.Verb to IndexWordPointer(2))
            ),
            wordChangeParadigm,
            syntaxLogic = SyntaxLogic(
                governanceSolver = listOf(UniversalMatcher to listOf()),
                transformers = listOf(
                    has(SemanticsTag("trans")) + has(SyntaxNodeTag.Question)
                            to RemapOrderTransformer(mapOf(Agent to Patient, Patient to Agent))
                )
            ),
            syntaxParadigm = SyntaxParadigm(
                CopulaPresence(listOf(CopulaConstruction.Verb.withProb(1.0))),
                PredicatePossessionPresence(emptyList())
            ),
        )
        val sentenceDescription = CopulaMainClauseDescription(
            CopulaDescription(
                NominalDescription("dog", ContextValue.ActorComplimentValue(1)),
                NominalDescription("cat", ContextValue.ActorComplimentValue(1))
            )
        )
        val context = DescriptionContext(Past to Implicit)
        val questionContext = DescriptionContext(Past to Implicit, listOf(GeneralQuestion to Explicit))

        assertEquals(
            listOf(
                createNoun("o") withMeaning "cat",
                createNoun("i") withMeaning "dog",
                createTransVerb("o") withMeaning "be"
            ),
            sentenceDescription.toClause(language, context, Random(Random.nextInt()))
                .unfold(language, Random(Random.nextInt()))
                .words
        )
        assertEquals(
            listOf(
                createNoun("i") withMeaning "dog",
                createNoun("o") withMeaning "cat",
                createTransVerb("o") withMeaning "be"
            ),
            sentenceDescription.toClause(language, questionContext, Random(Random.nextInt()))
                .unfold(language, Random(Random.nextInt()))
                .words
        )
    }
}
