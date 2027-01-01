package io.tashtabash.lang.language.syntax.clause.construction

import io.tashtabash.lang.language.Language
import io.tashtabash.lang.language.lexis.SpeechPart
import io.tashtabash.lang.language.lexis.TypedSpeechPart
import io.tashtabash.lang.language.lexis.toAux
import io.tashtabash.lang.language.lexis.toDefault
import io.tashtabash.lang.language.syntax.SyntaxRelation.Agent
import io.tashtabash.lang.language.syntax.SyntaxRelation.Patient
import io.tashtabash.lang.language.syntax.clause.realization.NominalClause
import io.tashtabash.lang.language.syntax.clause.realization.NullCopulaClause
import io.tashtabash.lang.language.syntax.clause.realization.NullNegCopulaClause
import io.tashtabash.lang.language.syntax.clause.realization.ParticleCopulaClause
import io.tashtabash.lang.language.syntax.clause.realization.ParticleNegCopulaClause
import io.tashtabash.lang.language.syntax.clause.realization.SyntaxClause
import io.tashtabash.lang.language.syntax.clause.realization.VerbClause
import io.tashtabash.lang.language.syntax.context.ContextValue
import io.tashtabash.lang.language.syntax.context.DescriptionContext

abstract class ApplicableConstruction<E>: Construction {
    abstract fun apply(payload: E, language: Language, context: DescriptionContext): SyntaxClause
}

data class CopulaPayload(val subject: NominalClause, val complement: NominalClause)


abstract class CopulaConstruction : ApplicableConstruction<CopulaPayload>() {
    // Declaring it here is a bit flaky, Lexis can have a different idea about the SpeechPart
    abstract val copulaSpeechPart: TypedSpeechPart

    override fun toString(): String = this.javaClass.simpleName + " copula"

    object Verb : CopulaConstruction() {
        override fun apply(
            payload: CopulaPayload,
            language: Language,
            context: DescriptionContext
        ): VerbClause {
            val verb = language.lexis.getFunctionWord(this)

            return VerbClause(
                verb,
                language.changeParadigm.syntaxLogic.resolveCopulaForm(language, verb.semanticsCore.speechPart, context),
                mapOf(Agent to payload.complement, Patient to payload.subject)
            )
        }

        override val copulaSpeechPart = SpeechPart.Verb.toAux()
    }

    object Particle : CopulaConstruction() {
        override fun apply(
            payload: CopulaPayload,
            language: Language,
            context: DescriptionContext
        ) =
            if (context.type.any { it.first == ContextValue.TypeContext.Negative })
                ParticleNegCopulaClause(language.lexis.getFunctionWord(this), payload)
            else
                ParticleCopulaClause(language.lexis.getFunctionWord(this), payload)

        override val copulaSpeechPart = SpeechPart.Particle.toDefault()
    }

    object None : CopulaConstruction() {
        override fun apply(
            payload: CopulaPayload,
            language: Language,
            context: DescriptionContext
        ) =
            if (context.type.any { it.first == ContextValue.TypeContext.Negative })
                NullNegCopulaClause(payload)
            else
                NullCopulaClause(payload)

        override val copulaSpeechPart = SpeechPart.Noun.toDefault()
    }
}
