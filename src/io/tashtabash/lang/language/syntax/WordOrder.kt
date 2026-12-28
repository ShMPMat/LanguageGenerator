package io.tashtabash.lang.language.syntax

import io.tashtabash.lang.language.syntax.arranger.Arranger
import io.tashtabash.lang.language.syntax.clause.construction.CopulaConstruction


data class WordOrder(
    val sovOrder: RandomOrder,
    val copulaOrder: Map<CopulaConstruction, Arranger>,
    val nominalGroupOrder: NominalGroupOrder
) {
    override fun toString() = """
        |Verb:
        |$sovOrder
        |
        |Copula:
        |${copulaOrder.entries.joinToString("\n")}
        |
        |Noun Group: $nominalGroupOrder
    """.trimMargin()
}
