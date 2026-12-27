package io.tashtabash.lang.language.syntax.clause.description

import io.tashtabash.lang.language.Language
import io.tashtabash.lang.language.syntax.clause.realization.*
import io.tashtabash.lang.language.syntax.context.DescriptionContext
import kotlin.random.Random


abstract class SentenceDescription : UnfoldableClauseDescription


class VerbMainClauseDescription(private val verb: VerbDescription) : SentenceDescription() {
    override fun toClause(language: Language, context: DescriptionContext, random: Random) =
        verb.toClause(language, context, random).let { predicateClause ->
            val topic = context.topic?.let { objectType ->
                language.changeParadigm
                    .syntaxLogic
                    .resolveArgumentTypes(predicateClause.head.semanticsCore.speechPart, objectType)
            }
            VerbSentenceClause(predicateClause, context.type.map { it.first }, topic)
        }
}


class CopulaMainClauseDescription(private val copulaClause: CopulaDescription) : SentenceDescription() {
    override fun toClause(language: Language, context: DescriptionContext, random: Random) =
        CopulaSentenceClause(
            copulaClause.toClause(language, context, random),
            context.type.map { it.first }
        )
}
