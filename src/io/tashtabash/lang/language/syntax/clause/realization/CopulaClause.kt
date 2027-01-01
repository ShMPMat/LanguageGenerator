package io.tashtabash.lang.language.syntax.clause.realization

import io.tashtabash.lang.language.Language
import io.tashtabash.lang.language.lexis.SpeechPart
import io.tashtabash.lang.language.lexis.Word
import io.tashtabash.lang.language.lexis.toDefault
import io.tashtabash.lang.language.syntax.SyntaxException
import io.tashtabash.lang.language.syntax.SyntaxRelation.*
import io.tashtabash.lang.language.syntax.arranger.PassingSingletonArranger
import io.tashtabash.lang.language.syntax.clause.syntax.SyntaxNode
import io.tashtabash.lang.language.syntax.clause.construction.CopulaConstruction
import kotlin.random.Random


abstract class CopulaClause(val copulaType: CopulaConstruction) : SyntaxClause


class ParticleCopulaClause(
    val copula: Word,
    val subject: NominalClause,
    val complement: NominalClause
) : CopulaClause(CopulaConstruction.Particle) {
    init {
        if (copula.semanticsCore.speechPart.type != SpeechPart.Particle)
            throw SyntaxException("$copula is not a particle")
    }

    override fun toNode(language: Language, random: Random): SyntaxNode {
        val obj = complement.toNode(language, random).addThirdPerson().apply {
            categoryValues += language.changeParadigm.syntaxLogic.resolveGovernedCategories(
                copula.semanticsCore.speechPart,
                Agent,
                word.semanticsCore.speechPart
            )
        }
        val subj = subject.toNode(language, random).addThirdPerson().apply {
            categoryValues += language.changeParadigm.syntaxLogic.resolveGovernedCategories(
                copula.semanticsCore.speechPart,
                SubjectCompliment,
                word.semanticsCore.speechPart
            )
        }
        val node = copula.toNode(CopulaParticle, listOf(), PassingSingletonArranger)

        node.setRelationChild(Agent, subj)
        node.setRelationChild(SubjectCompliment, obj)

        node.arranger = language.changeParadigm.wordOrder.copulaOrder
            .getValue(copulaType)

        return node
    }
}

class ParticleNegCopulaClause(
    val copula: Word,
    val subject: NominalClause,
    val complement: NominalClause
) : CopulaClause(CopulaConstruction.Particle) {
    override fun toNode(language: Language, random: Random): SyntaxNode {
        val clause = ParticleCopulaClause(copula, subject, complement).toNode(language, random)

        negateSubjectCompliment(language, clause)

        return clause
    }
}


class NullCopulaClause(val subject: NominalClause, val complement: NominalClause) : CopulaClause(CopulaConstruction.None) {
    override fun toNode(language: Language, random: Random): SyntaxNode {
        val obj = complement.toNode(language, random).addThirdPerson().apply {
            categoryValues += language.changeParadigm.syntaxLogic.resolveGovernedCategories(
                SpeechPart.Noun.toDefault(), // Doesn't make a lot of sense other than it's 2 nominals in adposition
                SubjectCompliment,
                word.semanticsCore.speechPart
            )
        }
        val subj = subject.toNode(language, random).addThirdPerson().apply {
            categoryValues += language.changeParadigm.syntaxLogic.resolveGovernedCategories(
                SpeechPart.Noun.toDefault(),
                Agent,
                word.semanticsCore.speechPart
            )
        }

        subj.setRelationChild(SubjectCompliment, obj)

        subj.arranger = language.changeParadigm.wordOrder.copulaOrder
            .getValue(copulaType)

        return subj
    }
}

class NullNegCopulaClause(val subject: NominalClause, val complement: NominalClause) : CopulaClause(CopulaConstruction.None) {
    override fun toNode(language: Language, random: Random): SyntaxNode {
        val clause = NullCopulaClause(subject, complement).toNode(language, random)

        negateSubjectCompliment(language, clause)

        return clause
    }
}

private fun negateSubjectCompliment(language: Language, clause: SyntaxNode) {
    val negParticle = language.lexis.getFunctionWord(CopulaConstruction.None).toNode(CopulaParticle)
    clause.relations.getValue(SubjectCompliment).setRelationChild(NegativeParticle, negParticle)
}
