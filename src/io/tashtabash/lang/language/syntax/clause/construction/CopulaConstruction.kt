package io.tashtabash.lang.language.syntax.clause.construction

import io.tashtabash.lang.language.Language
import io.tashtabash.lang.language.lexis.SpeechPart
import io.tashtabash.lang.language.lexis.TypedSpeechPart
import io.tashtabash.lang.language.lexis.toAux
import io.tashtabash.lang.language.lexis.toDefault
import io.tashtabash.lang.language.syntax.clause.realization.CopulaClause
import io.tashtabash.lang.language.syntax.clause.realization.NominalClause
import io.tashtabash.lang.language.syntax.clause.realization.NullCopulaClause
import io.tashtabash.lang.language.syntax.clause.realization.ParticleCopulaClause
import io.tashtabash.lang.language.syntax.clause.realization.VerbalCopulaClause
import io.tashtabash.lang.language.syntax.context.DescriptionContext


abstract class CopulaConstruction : Construction {
    abstract fun apply(
        subject: NominalClause,
        complement: NominalClause,
        language: Language,
        context: DescriptionContext
    ): CopulaClause

    // Declaring it here is a bit flaky, Lexis can have a different idea about the SpeechPart
    abstract val copulaSpeechPart: TypedSpeechPart

    override fun toString(): String = this.javaClass.simpleName + " copula"

    object Verb : CopulaConstruction() {
        override fun apply(
            subject: NominalClause,
            complement: NominalClause,
            language: Language,
            context: DescriptionContext
        ): VerbalCopulaClause {
            val verb = language.lexis.getFunctionWord(this)

            return VerbalCopulaClause(
                verb,
                language.changeParadigm.syntaxLogic.resolveVerbForm(
                    language,
                    verb.semanticsCore.speechPart,
                    context
                ),
                subject,
                complement
            )
        }

        override val copulaSpeechPart = SpeechPart.Verb.toAux()
    }

    object Particle : CopulaConstruction() {
        override fun apply(
            subject: NominalClause,
            complement: NominalClause,
            language: Language,
            context: DescriptionContext
        ) = ParticleCopulaClause(
            language.lexis.getFunctionWord(this),
            subject,
            complement
        )

        override val copulaSpeechPart = SpeechPart.Particle.toDefault()
    }

    object None : CopulaConstruction() {
        override fun apply(
            subject: NominalClause,
            complement: NominalClause,
            language: Language,
            context: DescriptionContext
        ) = NullCopulaClause(subject, complement)

        override val copulaSpeechPart = SpeechPart.Noun.toDefault()
    }
}
