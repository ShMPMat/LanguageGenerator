package io.tashtabash.lang.generator

import io.tashtabash.lang.containers.*
import io.tashtabash.lang.generator.supplement.additionalVerbTypes
import io.tashtabash.lang.generator.util.DataConsistencyException
import io.tashtabash.lang.generator.util.GeneratorException
import io.tashtabash.lang.generator.util.SyllablePosition
import io.tashtabash.lang.generator.util.SyllableRestrictions
import io.tashtabash.lang.generator.util.readWordClusters
import io.tashtabash.lang.language.category.CategoryPool
import io.tashtabash.lang.language.category.paradigm.WordChangeParadigm
import io.tashtabash.lang.language.category.value.CategoryValue
import io.tashtabash.lang.language.lexis.*
import io.tashtabash.lang.language.phonology.PhonemeType
import io.tashtabash.lang.language.phonology.RestrictionsParadigm
import io.tashtabash.lang.language.phonology.Syllable
import io.tashtabash.lang.language.phonology.Syllables
import io.tashtabash.lang.language.phonology.prosody.StressType
import io.tashtabash.lang.language.phonology.prosody.generateStress
import io.tashtabash.lang.language.syntax.ChangeParadigm
import io.tashtabash.lang.language.syntax.SyntaxLogic
import io.tashtabash.lang.language.syntax.SyntaxParadigm
import io.tashtabash.lang.language.syntax.clause.construction.AddAdverb
import io.tashtabash.lang.language.syntax.clause.construction.AddParticle
import io.tashtabash.lang.language.syntax.clause.construction.Construction
import io.tashtabash.lang.language.syntax.clause.construction.CopulaConstruction
import io.tashtabash.lang.language.syntax.clause.construction.VerbConstruction
import io.tashtabash.lang.language.syntax.clause.construction.defaultAuxName
import io.tashtabash.random.randomSublist
import io.tashtabash.random.singleton.randomElement
import io.tashtabash.random.singleton.randomUnwrappedElement
import io.tashtabash.random.singleton.testProbability
import io.tashtabash.random.toSampleSpaceObject
import io.tashtabash.random.withProb
import java.io.File
import kotlin.math.abs
import kotlin.math.pow
import kotlin.random.Random


class LexisGenerator(
    supplementPath: String,
    val syllableGenerator: SyllableValenceGenerator,
    val restrictionsParadigm: RestrictionsParadigm,
    val phonemeContainer: PhonemeContainer,
    private val stressType: StressType,
    private val random: Random,
    private val wordDoubleProbability: Double = 0.75
) {
    internal val derivationGenerator = DerivationGenerator(restrictionsParadigm, random)
    private val wordBase = WordBase(supplementPath)

    init {
        validateConnotations(supplementPath)

        val newWords = derivationGenerator.injectDerivationOptions(wordBase.baseWords)
        wordBase.allWords += newWords
    }

    private fun validateConnotations(supplementPath: String) {
        val allConnotations = parseConnotations("$supplementPath/Connotations")

        for (template in wordBase.allWords)
            for (it in template.connotations.values)
                if (it.name[0] == 'T') {
                    it.name = it.name.drop(1)

                    allConnotations[it.name]
                        ?: throw DataConsistencyException("Unknown connotation '$it' in word - ${template.word}")
                } else
                    it.isGlobal = allConnotations[it.name]
                        ?: throw DataConsistencyException("Unknown connotation '$it' in word - ${template.word}")
    }

    private val wordClusters = readWordClusters(supplementPath)

    init {
        val allMeanings = wordBase.allWords.map { it.word }

        val unknownClusterMeaning = wordClusters.clusters
            .flatMap { it.meanings }
            .firstOrNull { it.meaning !in allMeanings }
        if (unknownClusterMeaning != null)
            throw DataConsistencyException("Unknown meaning in cluster - $unknownClusterMeaning")

        val unknownCompoundMeaning = wordBase.allWords
            .flatMap { it.derivationClusterTemplate.possibleCompounds }
            .mapNotNull { it.templates }
            .flatten()
            .firstOrNull { it !in allMeanings }
        if (unknownCompoundMeaning != null)
            throw DataConsistencyException("Unknown meaning in compound - $unknownCompoundMeaning")

        val unknownDerivationMeaning = wordBase.allWords
            .flatMap { it.derivationClusterTemplate.typeToCore.values }
            .flatten()
            .mapNotNull { it.template }
            .firstOrNull { it !in allMeanings }
        if (unknownDerivationMeaning != null)
            throw DataConsistencyException("Unknown meaning in derivation - $unknownDerivationMeaning")
    }

    private val words = SimpleMutableLexis()
    private val functionWords = mutableMapOf<Construction, WordPointer>()

    private val syllableTests = 10

    internal fun generateLexis(
        wordAmount: Int,
        categoryPool: CategoryPool,
        changeParadigm: ChangeParadigm,
        additionalWords: List<SemanticsCoreTemplate>
    ): Lexis {
        injectTagsFromChangeParadigm(changeParadigm)
        wordBase.addWords(additionalWords)

        for (coreTemplate in randomSublist(wordBase.baseWords, random, wordAmount, wordAmount + 1)) {
            if (!isWordNeeded(coreTemplate))
                continue

            val staticCategories = makeStaticCategories(coreTemplate, categoryPool)
            var core = coreTemplate.toSemanticsCore(staticCategories)
            core = extendCore(core)
            core = injectCustomVerbSubtypes(core, changeParadigm.wordChangeParadigm)
            words += generateWord(core)

            derivationGenerator.makeDerivations(words.words.last(), words, wordBase)
        }

        derivationGenerator.makeCompounds(wordBase.allWords, words)

        return generateFunctionWords(changeParadigm.syntaxParadigm, changeParadigm.syntaxLogic)
    }

    private fun injectCustomVerbSubtypes(core: SemanticsCore, wordChangeParadigm: WordChangeParadigm): SemanticsCore {
        for ((speechPart, tag) in additionalVerbTypes)
            if (wordChangeParadigm.speechPartChangeParadigms.containsKey(speechPart) && core.tags.contains(tag))
                return core.copy(speechPart = speechPart)

        return core
    }

    private fun injectTagsFromChangeParadigm(changeParadigm: ChangeParadigm) {
        resolveVerbTypeTags()

        for (verbType in additionalVerbTypes) {
            val existingVerbs = wordBase.allWords
                .filter { w ->
                    w.tagClusters.any { c -> c.type == "verbType" && c.hasTag(verbType.tag.name) }
                }
            val isVerbTypePresent = changeParadigm.wordChangeParadigm
                .speechPartChangeParadigms
                .containsKey(verbType.speechPart)
            val tagName = if (isVerbTypePresent) "intrans" else verbType.defaultTag // Assume the paradigm is intransitive
            for (template in existingVerbs)
                tagTemplate(template, tagName, "transitivity")
        }
    }

    // Determine verbType tags in advance to make them available when verb subtypes injection is happening
    private fun resolveVerbTypeTags() {
        val typedVerbs = wordBase.allWords
            .filter { t -> t.tagClusters.any { it.type == "verbType" } }

        for (coreTemplate in typedVerbs)
            coreTemplate.tagClusters
                .first { it.type == "verbType" }
                .getTag()
                ?.let { tagTemplate(coreTemplate, it.name, "verbType") }
                ?: run { coreTemplate.tagClusters.removeIf { it.type == "verbType" } } // No type generated, remove
    }

    private fun tagTemplate(template: SemanticsCoreTemplate, name: String, type: String) {
        template.tagClusters.removeIf { it.type == type }
        template.tagClusters += SemanticsTagCluster(listOf(name.withProb(1.0)), type, true)
    }

    private fun generateFunctionWords(syntaxParadigm: SyntaxParadigm, syntaxLogic: SyntaxLogic): Lexis {
        if (syntaxParadigm.copula.copula.any { it.value == CopulaConstruction.Particle })
            generateFunctionWord(
                SemanticsCore("copula_particle", SpeechPart.Particle.toDefault()),
                CopulaConstruction.Particle
            )
        if (syntaxParadigm.copula.copula.any { it.value in listOf(CopulaConstruction.None, CopulaConstruction.Particle) })
            generateFunctionWord(
                SemanticsCore("negative_copula_particle", SpeechPart.Particle.toDefault()),
                CopulaConstruction.None
            )

        for ((_, verbConstruction) in syntaxLogic.verbConstructions.rules) {
            if (verbConstruction.name == defaultAuxName)
                throw GeneratorException("default names for verb constructions are not supported")

            val speechPart = determineFunctionWordType(verbConstruction)
            val tagClusters = if (speechPart.type == SpeechPart.Verb)
                mutableSetOf(SemanticsTagCluster(listOf("aux".withProb(1.0)), "transitivity", true))
            else mutableSetOf()
            val template = SemanticsCoreTemplate(verbConstruction.name, speechPart.type, tagClusters = tagClusters)
            wordBase.allWords += derivationGenerator.injectDerivationOptions(listOf(template))

            generateFunctionWord(template.toSemanticsCore(), verbConstruction)
        }

        if (syntaxParadigm.copula.copula.any { it.value == CopulaConstruction.Verb })
            functionWords[CopulaConstruction.Verb] = SimpleWordPointer(
                words.getWord("be")
            )

        return Lexis(words.words, functionWords)
            .reifyPointers()
    }

    private fun determineFunctionWordType(verbConstruction: VerbConstruction) =
        when (verbConstruction) {
            is AddAdverb -> SpeechPart.Adverb.toDefault()
            is AddParticle -> SpeechPart.Particle.toDefault()
            else -> SpeechPart.Verb.toAux()
        }

    private fun generateFunctionWord(core: SemanticsCore, construction: Construction) {
        words.getWordOrNull(core.meaningCluster.meanings[0])
            ?.let {
                if (core.speechPart.subtype == auxSubtype && it.semanticsCore.speechPart.subtype != auxSubtype) {
                    // Otherwise the verb won't be able to agree with both Agents and Arguments
                    // I'm not the biggest fan of changing the word's subtype, but well oh well.
                    val fixedWord = it.copy(semanticsCore = it.semanticsCore.copy(speechPart = core.speechPart))
                    words.swap(core.meaningCluster.meanings[0], fixedWord)
                    functionWords[construction] = SimpleWordPointer(fixedWord)
                    return
                }
                functionWords[construction] = SimpleWordPointer(it)
                return
            }

        words += generateWord(core)
        // The added word may have new tags, that's why `.last()` is added instead of the generated word itself
        functionWords[construction] = SimpleWordPointer(words.words.last())
        derivationGenerator.makeDerivations(words.words.last(), words, wordBase)
    }

    private fun extendCore(core: SemanticsCore): SemanticsCore {
        var resultCore = core
        val applicableClusters = wordClusters.clusters.filter { it.main in core.meaningCluster }

        for (cluster in applicableClusters) {
            val chosenCores = cluster.chooseMeanings(random)
                .filter { it !in core.meaningCluster }
                .map { wordBase.allWords.first { w -> w.word == it } }

            for (c in chosenCores)
                resultCore = c.merge(resultCore, random)
        }

        return resultCore
    }

    private fun isWordNeeded(core: SemanticsCoreTemplate): Boolean {
        val doubles = words.words
            .sumOf { getMeaningDistance(it.semanticsCore.meaningCluster, core.word) }
        val successProbability = core.probability * wordDoubleProbability.pow(doubles)
        return successProbability.testProbability()
    }

    private fun makeStaticCategories(core: SemanticsCoreTemplate, categoryPool: CategoryPool): Set<CategoryValue> {
        val resultCategories = mutableSetOf<CategoryValue>()

        for (category in categoryPool.getStatic(core.speechPart)) {
            val values = core.tagClusters
                .firstOrNull { it.type == category.outType }
                ?.tags
                ?.map { n ->
                    category.allPossibleValues.first { it.toString() == n.value }.toSampleSpaceObject(n.probability)
                }
                ?.filter { category.actualValues.contains(it.value) }
                ?.toMutableList()
                ?: mutableListOf()

            for (value in category.actualValues)
                if (values.none { it.value == value })
                    values += value.toSampleSpaceObject(10.0)

            resultCategories += values.randomUnwrappedElement()
        }
        return resultCategories
    }

    internal fun generateWord(core: SemanticsCore): Word {
        val syllables = mutableListOf<Syllable>()
        val avgWordLength = restrictionsParadigm.restrictionsMapper
            .getValue(core.speechPart)
            .avgWordLength
            .toDouble()
        val length = (1..10).toList()
            .randomElement { 1 / (1 + abs(it - avgWordLength).pow(4)) }

        fun makeSyllable(syllablePosition: SyllablePosition): Syllable {
            var syllable = Syllable(listOf(), 0)
            for (i in 1..syllableTests) {
                syllable = syllableGenerator.generateSyllable(
                    SyllableRestrictions(
                        phonemeContainer,
                        restrictionsParadigm.restrictionsMapper.getValue(core.speechPart),
                        syllablePosition,
                        prefix = syllables
                    )
                )
                if (checkSyllable(syllable, syllables))
                    break
            }
            return syllable
        }

        syllables += makeSyllable(SyllablePosition.Start)
        for (i in 1..length) {
            if (syllables.sumOf { it.size } >= length)
                break

            syllables += makeSyllable(SyllablePosition.Middle)
        }
        syllables.removeLast()
        syllables += makeSyllable(SyllablePosition.End)

        return generateStress(stressType, Word(syllables, syllableGenerator.template, core), random)
    }

    private fun checkSyllable(syllable: Syllable, prefix: Syllables) =
        checkBorderCoherency(syllable, prefix)

    private fun checkBorderCoherency(syllable: Syllable, prefix: Syllables): Boolean {
        if (prefix.isEmpty())
            return true

        val leftBorder = prefix.last().phonemes.last()
        val rightBorder = syllable[0]
        return leftBorder != rightBorder
                && (leftBorder.type != PhonemeType.Vowel || rightBorder.type != PhonemeType.Vowel)
    }
}

typealias Connotations = Map<String, Boolean>

private fun parseConnotations(filePath: String): Connotations = File(filePath)
    .readLines()
    .filter { it.isNotBlank() }
    .associate {
        if (it[0] == '-')
            it.drop(1) to true
        else
            it to false
    }
