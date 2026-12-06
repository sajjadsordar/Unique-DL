package com.example.util

import kotlin.math.abs
import kotlin.math.roundToInt

enum class VoicePacePreset(
    val labelBn: String,
    val wpm: Double,
    val subtitleBn: String
) {
    SLOW_115("ধীর", 115.0, "115 শব্দ/মি."),
    NORMAL_130("স্বাভাবিক", 130.0, "130 শব্দ/মি."),
    FAST_145("দ্রুত", 145.0, "145 শব্দ/মি.")
}

enum class NotepadSpacingStyle(
    val labelBn: String,
    val blankLinesBeforePart: Int,
    val blankLinesAfterHeader: Int
) {
    STANDARD_4("৪ লাইন ফাঁকা", 4, 2),
    WIDE_6("৬ লাইন ফাঁকা", 6, 2),
    ULTRA_9("৯ লাইন ফাঁকা", 9, 3)
}

enum class PartHeaderStyle(
    val labelBn: String,
    val sample: String
) {
    SIMPLE_EN("Part 1, Part 2", "Part 2"),
    BANNER_LINE("ব্যানার স্টাইল", "━━━ PART 2 ━━━"),
    BENGALI_PARBO("পর্ব ১, পর্ব ২", "পর্ব ২")
}

enum class CutQuality {
    STRONG_TRANSITION,
    SOFT_TRANSITION,
    PARAGRAPH_BREAK,
    AI_SCENE_SHIFT,
    SENTENCE_END
}

data class ScriptSentence(
    val index: Int,
    val text: String,
    val wordCount: Int,
    val startsNewParagraph: Boolean,
    val estimatedSecondsAt130: Double
)

data class ScriptPartItem(
    val partNumber: Int,
    val startSentenceIndex: Int,
    val endSentenceIndexExclusive: Int,
    val text: String,
    val wordCount: Int,
    val estimatedSeconds: Int,
    val openingTransitionPhrase: String?,
    val cutReasonBn: String,
    val cutQuality: CutQuality,
    val isDone: Boolean = false
)

data class AiCutDecision(
    val startSentenceIndex: Int,
    val reasonBn: String
)

/**
 * Smart Bengali Movie-Explanation Script Splitter tuned for Google AI Studio TTS.
 *
 * Splits long scripts into ~2:00 minute parts (flexible up to 2:30–2:40, strictly under 3:00)
 * while preferring natural Bengali scene/time transition openers ("এরপর", "কিছুক্ষণ পর",
 * "অন্যদিকে", "পরের দিন", "হঠাৎ", etc.) so minor AI TTS voice variations between parts
 * sound completely natural and imperceptible to listeners.
 *
 * Preserves 100% of the user's original script wording verbatim.
 */
object ScriptSplitterEngine {

    const val TARGET_SECONDS = 120
    const val HARD_NEVER_THREE_MIN_SECONDS = 165

    // Tier 1: Strong scene, time, or perspective transition phrases (sorted longest-first at match time)
    private val STRONG_TRANSITION_PHRASES = listOf(
        "পরের দিন সকালে",
        "পরদিন সকালে",
        "পরদিন রাতে",
        "পরের দিন রাতে",
        "বেশ কিছুক্ষণ পর",
        "এর কিছুক্ষণ পর",
        "তার কিছুক্ষণ পর",
        "অল্প কিছুক্ষণ পর",
        "এই ঘটনার পর",
        "ঠিক সেই মুহূর্তে",
        "ঠিক এমন সময়",
        "ঠিক এমন সময়ে",
        "আরেকটি দৃশ্যে",
        "পরবর্তী দৃশ্যে",
        "পরের দৃশ্যে",
        "অন্য দৃশ্যে",
        "দৃশ্য পাল্টে",
        "পরের মুহূর্তে",
        "কয়েক মিনিট পর",
        "কয়েক ঘণ্টা পর",
        "কয়েক দিন পর",
        "কয়েকদিন পর",
        "কয়েক সপ্তাহ পর",
        "কয়েক মাস পর",
        "কয়েক বছর পর",
        "কিছু সময় পর",
        "কিছুদিন পর",
        "অনেকক্ষণ পর",
        "কিছুক্ষণ পর",
        "কিছুক্ষণ পরে",
        "একটু পরেই",
        "একটু পরে",
        "একটু পর",
        "পরের দিন",
        "পরদিন",
        "সেদিন রাতে",
        "পরের রাতে",
        "গভীর রাতে",
        "মাঝরাতে",
        "রাত নামলে",
        "সকাল হতেই",
        "সকালবেলা",
        "ভোরবেলা",
        "ঠিক তখনই",
        "ঠিক তখনি",
        "কিন্তু হঠাৎ",
        "হঠাৎ করেই",
        "হঠাৎ করে",
        "হঠাৎই",
        "হঠাৎ",
        "অন্যদিকে",
        "আরেকদিকে",
        "অপরদিকে",
        "অন্য পাশে",
        "এদিকে আবার",
        "এদিকে",
        "এরই মধ্যে",
        "এরই মাঝে",
        "এর মধ্যে",
        "এর মাঝে",
        "ইতিমধ্যেই",
        "ইতিমধ্যে",
        "এর পরেই",
        "এর পরে",
        "এর পর",
        "এরপরই",
        "এরপর",
        "তারপরেই",
        "তারপরে",
        "তার পর",
        "তারপর",
        "ঘটনার পর",
        "সেই মুহূর্তে",
        "এমন সময়",
        "এমন সময়ে",
        "সেই সময়",
        "একদিন",
        "এক রাতে",
        "এক সকালে",
        "সকালে",
        "রাতে",
        "বিকেলে",
        "সন্ধ্যায়",
        "দুপুরে",
        "অবশেষে",
        "শেষ পর্যন্ত",
        "পরিশেষে",
        "সবার শেষে",
        "ফ্ল্যাশব্যাকে",
        "সিন চেঞ্জ",
        "যাই হোক",
        "যাহোক"
    ).sortedByDescending { it.length }

    // Tier 2: Softer narrative pivot openers
    private val SOFT_TRANSITION_PHRASES = listOf(
        "এক পর্যায়ে",
        "একটা সময়",
        "ধীরে ধীরে",
        "আস্তে আস্তে",
        "এভাবেই",
        "এভাবে",
        "একসময়",
        "তখনই",
        "তখন",
        "এবার",
        "এখন",
        "পরে",
        "আবার",
        "আসলে",
        "মূলত",
        "কিন্তু",
        "তবে",
        "অথচ",
        "যদিও",
        "তবুও",
        "তাই"
    ).sortedByDescending { it.length }

    // Weak continuation starters that feel jarring if used as the start of a new audio generation
    private val AWKWARD_CONTINUATION_STARTERS = listOf(
        "এবং", "আর ", "বা ", "ও ", "কারণ", "কেননা", "যাতে", "ফলে",
        "বলে ", "বলল", "বলেছে", "বলেন", "করে ", "করল", "হয়ে ", "ছিল"
    )

    private val BENGALI_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun toBengaliDigits(number: Int): String {
        return number.toString().map { ch ->
            if (ch in '0'..'9') BENGALI_DIGITS[ch - '0'] else ch
        }.joinToString("")
    }

    fun formatDurationMmSs(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format("%02d:%02d", mins, secs)
    }

    fun countWords(text: String): Int {
        if (text.isBlank()) return 0
        var count = 0
        var inWord = false
        for (ch in text) {
            if (ch.isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                count++
            }
        }
        return count
    }

    fun estimateSeconds(
        text: String,
        wordCount: Int,
        wpm: Double,
        startsNewParagraph: Boolean = false
    ): Double {
        if (wordCount <= 0) return 0.0
        val baseSpeechSec = (wordCount.toDouble() / wpm.coerceAtLeast(80.0)) * 60.0
        var pauseBonus = 0.0
        for (ch in text) {
            when (ch) {
                '।', '?', '!' -> pauseBonus += 0.34
                ',', ';', ':', '—', '–' -> pauseBonus += 0.14
            }
        }
        if (startsNewParagraph) {
            pauseBonus += 0.55
        }
        return baseSpeechSec + pauseBonus
    }

    /**
     * Tokenizes raw Bengali/mixed script into ordered sentences while preserving
     * exact user text and paragraph boundary metadata.
     */
    fun tokenizeIntoSentences(rawScript: String): List<ScriptSentence> {
        val normalized = rawScript
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()
        if (normalized.isEmpty()) return emptyList()

        val rawParagraphs = normalized.split(Regex("\n\\s*\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val result = mutableListOf<ScriptSentence>()
        var sentenceIdx = 0

        for (pIndex in rawParagraphs.indices) {
            val paragraph = rawParagraphs[pIndex]
            // Preserve single line breaks within a paragraph if the user wrote each line separately
            val lines = paragraph.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            var isFirstInParagraph = true

            for (line in lines) {
                val pieces = splitLineIntoSentences(line)
                for (piece in pieces) {
                    val trimmed = piece.trim()
                    if (trimmed.isEmpty()) continue
                    val words = countWords(trimmed)
                    if (words == 0) continue

                    // If a single sentence has no punctuation and is extremely long (> 85 words),
                    // softly split on commas/clauses so we can still keep every part under 2:40.
                    if (words > 85) {
                        val subClauses = splitOversizedSentence(trimmed, maxWordsPerClause = 45)
                        for ((subIdx, clause) in subClauses.withIndex()) {
                            val cw = countWords(clause)
                            if (cw <= 0) continue
                            val startsPara = isFirstInParagraph && subIdx == 0 && pIndex > 0
                            result.add(
                                ScriptSentence(
                                    index = sentenceIdx++,
                                    text = clause,
                                    wordCount = cw,
                                    startsNewParagraph = startsPara,
                                    estimatedSecondsAt130 = estimateSeconds(clause, cw, 130.0, startsPara)
                                )
                            )
                        }
                    } else {
                        val startsPara = isFirstInParagraph && pIndex > 0
                        result.add(
                            ScriptSentence(
                                index = sentenceIdx++,
                                text = trimmed,
                                wordCount = words,
                                startsNewParagraph = startsPara,
                                estimatedSecondsAt130 = estimateSeconds(trimmed, words, 130.0, startsPara)
                            )
                        )
                    }
                    isFirstInParagraph = false
                }
            }
        }
        return result
    }

    private fun splitLineIntoSentences(line: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            current.append(ch)
            val isSentenceEnd = ch == '।' || ch == '?' || ch == '!' ||
                (ch == '.' && isRealEnglishPeriod(line, i))

            if (isSentenceEnd) {
                // Consume consecutive punctuation or closing quotes right after sentence end
                while (i + 1 < line.length && line[i + 1] in charArrayOf('।', '?', '!', '.', '"', '\'', '”', '’', ')', ']', '…')) {
                    i++
                    current.append(line[i])
                }
                val chunk = current.toString().trim()
                if (chunk.isNotEmpty()) {
                    out.add(chunk)
                }
                current.setLength(0)
            }
            i++
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) {
            out.add(tail)
        }
        return out
    }

    private fun isRealEnglishPeriod(text: String, dotIndex: Int): Boolean {
        // Avoid splitting inside ellipsis "..." or decimal numbers like "2.5"
        val prev = text.getOrNull(dotIndex - 1)
        val next = text.getOrNull(dotIndex + 1)
        if (prev == '.' || next == '.') return false
        if (prev != null && prev.isDigit() && next != null && next.isDigit()) return false
        return next == null || next.isWhitespace()
    }

    private fun splitOversizedSentence(sentence: String, maxWordsPerClause: Int): List<String> {
        val tokens = sentence.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.size <= maxWordsPerClause) return listOf(sentence)
        val out = mutableListOf<String>()
        val buf = mutableListOf<String>()
        for (tok in tokens) {
            buf.add(tok)
            val endsWithComma = tok.endsWith(",") || tok.endsWith(";") || tok.endsWith("—")
            if (buf.size >= maxWordsPerClause || (buf.size >= 25 && endsWithComma)) {
                out.add(buf.joinToString(" "))
                buf.clear()
            }
        }
        if (buf.isNotEmpty()) {
            out.add(buf.joinToString(" "))
        }
        return out
    }

    fun estimateSentenceSeconds(sentence: ScriptSentence, pace: VoicePacePreset): Double {
        return estimateSeconds(
            text = sentence.text,
            wordCount = sentence.wordCount,
            wpm = pace.wpm,
            startsNewParagraph = sentence.startsNewParagraph
        )
    }

    data class TransitionMatch(
        val phrase: String?,
        val tierScore: Double,
        val quality: CutQuality,
        val reasonBn: String
    )

    fun detectOpeningTransition(
        sentence: ScriptSentence,
        customCues: List<String> = emptyList()
    ): TransitionMatch {
        val cleaned = sentence.text
            .trimStart(' ', '\t', '"', '\'', '“', '‘', '(', '[', '-', '—', '–', '•', '*')
            .trim()

        // 1. User custom cue words (highest priority)
        val sortedCustom = customCues
            .map { it.trim() }
            .filter { it.length >= 2 }
            .sortedByDescending { it.length }
        for (cue in sortedCustom) {
            if (startsWithPhraseBoundary(cleaned, cue)) {
                val paraBonus = if (sentence.startsNewParagraph) 24.0 else 0.0
                return TransitionMatch(
                    phrase = cue,
                    tierScore = 125.0 + paraBonus,
                    quality = CutQuality.STRONG_TRANSITION,
                    reasonBn = "\"$cue...\" (কাস্টম ট্রানজিশন) দিয়ে স্মুথ শুরু"
                )
            }
        }

        // 2. Built-in Tier 1 strong Bengali scene/time transitions
        for (phrase in STRONG_TRANSITION_PHRASES) {
            if (startsWithPhraseBoundary(cleaned, phrase)) {
                val paraBonus = if (sentence.startsNewParagraph) 25.0 else 0.0
                val label = if (sentence.startsNewParagraph) {
                    "নতুন প্যারাগ্রাফ + \"$phrase...\" দিয়ে স্মুথ শুরু"
                } else {
                    "\"$phrase...\" সিন ট্রানজিশন থেকে স্মুথ শুরু"
                }
                return TransitionMatch(
                    phrase = phrase,
                    tierScore = 110.0 + paraBonus,
                    quality = CutQuality.STRONG_TRANSITION,
                    reasonBn = label
                )
            }
        }

        // 3. Built-in Tier 2 softer narrative pivots
        for (phrase in SOFT_TRANSITION_PHRASES) {
            if (startsWithPhraseBoundary(cleaned, phrase)) {
                val paraBonus = if (sentence.startsNewParagraph) 22.0 else 0.0
                return TransitionMatch(
                    phrase = phrase,
                    tierScore = 68.0 + paraBonus,
                    quality = CutQuality.SOFT_TRANSITION,
                    reasonBn = "\"$phrase...\" দিয়ে স্বাভাবিক শুরু"
                )
            }
        }

        // 4. Paragraph break without explicit keyword
        if (sentence.startsNewParagraph) {
            return TransitionMatch(
                phrase = null,
                tierScore = 50.0,
                quality = CutQuality.PARAGRAPH_BREAK,
                reasonBn = "নতুন প্যারাগ্রাফ বিরতি থেকে স্মুথ শুরু"
            )
        }

        // 5. Penalize awkward mid-thought continuations
        val isAwkward = AWKWARD_CONTINUATION_STARTERS.any { cleaned.startsWith(it) }
        if (isAwkward) {
            return TransitionMatch(
                phrase = null,
                tierScore = -75.0,
                quality = CutQuality.SENTENCE_END,
                reasonBn = "সময়সীমা রক্ষায় বাক্যের শেষে ভাগ করা হয়েছে"
            )
        }

        return TransitionMatch(
            phrase = null,
            tierScore = 14.0,
            quality = CutQuality.SENTENCE_END,
            reasonBn = "পূর্ণ বাক্যের শেষে (দাড়ি/বিরতিতে) স্মুথ শুরু"
        )
    }

    private fun startsWithPhraseBoundary(sentence: String, phrase: String): Boolean {
        if (!sentence.startsWith(phrase, ignoreCase = true)) return false
        if (sentence.length == phrase.length) return true
        val nextChar = sentence[phrase.length]
        // Ensure we didn't match a prefix of an unrelated longer word
        return nextChar.isWhitespace() ||
            nextChar in charArrayOf(',', '।', '?', '!', ':', ';', '—', '–', '-', '"', '\'', '”', '’')
    }

    /**
     * Offline Smart Transition Splitter:
     * Targets ~2:00 (120s), flexible up to maxAllowedSeconds (e.g., 150s = 2:30 or 160s = 2:40),
     * strictly NEVER reaching 3:00 (180s), while hunting for natural Bengali transition words.
     */
    fun splitScriptSmartly(
        sentences: List<ScriptSentence>,
        pace: VoicePacePreset = VoicePacePreset.NORMAL_130,
        targetSeconds: Int = TARGET_SECONDS,
        maxAllowedSeconds: Int = 160,
        customCues: List<String> = emptyList()
    ): List<ScriptPartItem> {
        if (sentences.isEmpty()) return emptyList()

        val safeMaxSec = maxAllowedSeconds.coerceIn(135, HARD_NEVER_THREE_MIN_SECONDS)
        val safeTargetSec = targetSeconds.coerceIn(95, safeMaxSec - 15)
        val minCutSec = (safeTargetSec - 28).coerceAtLeast(80)

        val durations = DoubleArray(sentences.size) { i ->
            estimateSentenceSeconds(sentences[i], pace)
        }
        val prefixSec = DoubleArray(sentences.size + 1)
        for (i in sentences.indices) {
            prefixSec[i + 1] = prefixSec[i] + durations[i]
        }

        val cutStarts = mutableListOf(0)
        var startIdx = 0
        val n = sentences.size

        while (startIdx < n) {
            val remainingSec = prefixSec[n] - prefixSec[startIdx]
            // Everything remaining fits safely within our max ceiling (e.g., <= 2:40)
            if (remainingSec <= safeMaxSec.toDouble()) {
                break
            }

            // If remaining script is just slightly over max (e.g., 2:45 to 3:40),
            // aim near half of remainingSec so the last two parts are nicely balanced instead of 2:35 + 0:20!
            val desiredTarget = if (remainingSec <= (safeMaxSec * 1.65)) {
                (remainingSec / 2.0).coerceIn(minCutSec.toDouble(), safeTargetSec.toDouble())
            } else {
                safeTargetSec.toDouble()
            }

            var bestCut = -1
            var bestScore = Double.NEGATIVE_INFINITY
            var fallbackCutBeforeCeiling = -1

            for (cand in (startIdx + 1) until n) {
                val chunkSec = prefixSec[cand] - prefixSec[startIdx]
                if (chunkSec <= safeMaxSec.toDouble()) {
                    fallbackCutBeforeCeiling = cand
                }
                if (chunkSec > safeMaxSec.toDouble()) {
                    break
                }
                if (chunkSec < minCutSec.toDouble()) {
                    continue
                }

                val tailSec = prefixSec[n] - prefixSec[cand]
                // Avoid leaving a tiny awkward tail (< 28s) when we still have room before ceiling
                val tinyTailPenalty = if (tailSec < 28.0) -90.0 else if (tailSec < 45.0) -30.0 else 0.0

                val transition = detectOpeningTransition(sentences[cand], customCues)

                // Distance from ideal 2:00 target:
                // Slight preference for staying close to 2:00, gentle penalty up to 2:30-2:40
                // so a strong transition word at 2:18 or 2:32 beats a blind cut at 2:00!
                val diff = chunkSec - desiredTarget
                val timeScore = when {
                    abs(diff) <= 12.0 -> 32.0 - abs(diff) * 0.6
                    diff > 0.0 -> 24.0 - diff * 0.75 // Gentle decay between 2:12 and 2:40
                    else -> 22.0 - abs(diff) * 1.1
                }

                val totalScore = transition.tierScore + timeScore + tinyTailPenalty
                if (totalScore > bestScore) {
                    bestScore = totalScore
                    bestCut = cand
                }
            }

            val chosenCut = when {
                bestCut > startIdx -> bestCut
                fallbackCutBeforeCeiling > startIdx -> fallbackCutBeforeCeiling
                else -> (startIdx + 1).coerceAtMost(n)
            }

            if (chosenCut >= n) break
            cutStarts.add(chosenCut)
            startIdx = chosenCut
        }

        return buildPartsFromCutIndices(
            sentences = sentences,
            cutStartIndices = cutStarts,
            pace = pace,
            customCues = customCues,
            aiReasons = emptyMap(),
            donePartNumbers = emptySet()
        )
    }

    /**
     * Rebuilds parts from explicit cut start indices (used by both offline splitter,
     * Gemini AI Scene-Cut results, and manual 1-sentence boundary nudges).
     * Guarantees 100% verbatim preservation of original user text.
     */
    fun buildPartsFromCutIndices(
        sentences: List<ScriptSentence>,
        cutStartIndices: List<Int>,
        pace: VoicePacePreset,
        customCues: List<String> = emptyList(),
        aiReasons: Map<Int, String> = emptyMap(),
        donePartNumbers: Set<Int> = emptySet()
    ): List<ScriptPartItem> {
        if (sentences.isEmpty()) return emptyList()
        val n = sentences.size
        val cleanedStarts = cutStartIndices
            .filter { it in 0 until n }
            .distinct()
            .sorted()
            .let { list -> if (list.isEmpty() || list.first() != 0) listOf(0) + list else list }

        val parts = mutableListOf<ScriptPartItem>()
        for (i in cleanedStarts.indices) {
            val start = cleanedStarts[i]
            val endExclusive = if (i + 1 < cleanedStarts.size) cleanedStarts[i + 1] else n
            if (start >= endExclusive) continue

            val slice = sentences.subList(start, endExclusive)
            val joinedText = joinSentencesPreservingParagraphs(slice)
            val totalWords = slice.sumOf { it.wordCount }
            val estSec = slice.sumOf { estimateSentenceSeconds(it, pace) }.roundToInt().coerceAtLeast(1)

            val partNumber = parts.size + 1
            val firstSentence = slice.first()
            val aiReason = aiReasons[start]
            val match = detectOpeningTransition(firstSentence, customCues)

            val (reasonBn, quality, phrase) = when {
                partNumber == 1 -> Triple(
                    "স্ক্রিপ্টের মূল শুরু (Part 1)",
                    CutQuality.STRONG_TRANSITION,
                    match.phrase
                )
                !aiReason.isNullOrBlank() -> Triple(
                    "AI সিন-কাট: $aiReason",
                    CutQuality.AI_SCENE_SHIFT,
                    match.phrase
                )
                else -> Triple(match.reasonBn, match.quality, match.phrase)
            }

            parts.add(
                ScriptPartItem(
                    partNumber = partNumber,
                    startSentenceIndex = start,
                    endSentenceIndexExclusive = endExclusive,
                    text = joinedText,
                    wordCount = totalWords,
                    estimatedSeconds = estSec,
                    openingTransitionPhrase = phrase,
                    cutReasonBn = reasonBn,
                    cutQuality = quality,
                    isDone = partNumber in donePartNumbers
                )
            )
        }
        return parts
    }

    /**
     * Validates and enforces the strict < 3:00 ceiling on Gemini AI-suggested cut points.
     * If AI leaves any gap exceeding maxAllowedSeconds, offline transition logic subdivides
     * that gap cleanly without losing a single sentence.
     */
    fun applyValidatedAiCuts(
        sentences: List<ScriptSentence>,
        aiCuts: List<AiCutDecision>,
        pace: VoicePacePreset,
        maxAllowedSeconds: Int = 160,
        customCues: List<String> = emptyList(),
        donePartNumbers: Set<Int> = emptySet()
    ): List<ScriptPartItem> {
        if (sentences.isEmpty()) return emptyList()
        val safeMaxSec = maxAllowedSeconds.coerceIn(135, HARD_NEVER_THREE_MIN_SECONDS)
        val aiMap = aiCuts
            .filter { it.startSentenceIndex in 1 until sentences.size }
            .associate { it.startSentenceIndex to it.reasonBn }

        val rawStarts = (listOf(0) + aiMap.keys).distinct().sorted()
        val finalStarts = mutableListOf(0)

        for (idx in rawStarts.indices) {
            val segStart = rawStarts[idx]
            val segEnd = if (idx + 1 < rawStarts.size) rawStarts[idx + 1] else sentences.size
            if (segStart >= segEnd) continue

            val segSlice = sentences.subList(segStart, segEnd)
            val segDuration = segSlice.sumOf { estimateSentenceSeconds(it, pace) }

            if (segStart > 0 && finalStarts.last() != segStart) {
                finalStarts.add(segStart)
            }

            if (segDuration > safeMaxSec.toDouble()) {
                // Subdivide oversized AI span with offline smart splitter so we NEVER cross 2:40 / 3:00
                val subParts = splitScriptSmartly(
                    sentences = segSlice,
                    pace = pace,
                    targetSeconds = TARGET_SECONDS,
                    maxAllowedSeconds = safeMaxSec,
                    customCues = customCues
                )
                for (sub in subParts.drop(1)) {
                    val globalStart = segStart + sub.startSentenceIndex
                    if (globalStart in 1 until sentences.size && globalStart !in finalStarts) {
                        finalStarts.add(globalStart)
                    }
                }
            }
        }

        return buildPartsFromCutIndices(
            sentences = sentences,
            cutStartIndices = finalStarts,
            pace = pace,
            customCues = customCues,
            aiReasons = aiMap,
            donePartNumbers = donePartNumbers
        )
    }

    private fun joinSentencesPreservingParagraphs(slice: List<ScriptSentence>): String {
        if (slice.isEmpty()) return ""
        val sb = StringBuilder()
        for (i in slice.indices) {
            val s = slice[i]
            if (i > 0) {
                if (s.startsNewParagraph) {
                    sb.append("\n\n")
                } else {
                    sb.append(' ')
                }
            }
            sb.append(s.text)
        }
        return sb.toString()
    }

    /**
     * Formats ALL parts into one complete Notepad-ready string with generous blank lines
     * ("অনেকগুলা স্পেস / এন্টার দিয়ে নিচে নামানো") between parts so the user can paste
     * the whole output into Notepad and feed Part 1, Part 2, Part 3... cleanly into Google AI Studio.
     */
    fun formatForNotepad(
        parts: List<ScriptPartItem>,
        spacingStyle: NotepadSpacingStyle = NotepadSpacingStyle.WIDE_6,
        headerStyle: PartHeaderStyle = PartHeaderStyle.SIMPLE_EN,
        includeDurationInHeader: Boolean = false
    ): String {
        if (parts.isEmpty()) return ""
        val beforeGap = "\n".repeat(spacingStyle.blankLinesBeforePart + 1)
        val afterHeaderGap = "\n".repeat(spacingStyle.blankLinesAfterHeader + 1)

        val sb = StringBuilder()
        parts.forEachIndexed { index, part ->
            if (index > 0) {
                sb.append(beforeGap)
            }
            val headerBase = when (headerStyle) {
                PartHeaderStyle.SIMPLE_EN -> "Part ${part.partNumber}"
                PartHeaderStyle.BANNER_LINE -> "━━━━━━━━ PART ${part.partNumber} ━━━━━━━━"
                PartHeaderStyle.BENGALI_PARBO -> "পর্ব ${toBengaliDigits(part.partNumber)}"
            }
            val header = if (includeDurationInHeader) {
                "$headerBase (~${formatDurationMmSs(part.estimatedSeconds)})"
            } else {
                headerBase
            }
            sb.append(header)
            sb.append(afterHeaderGap)
            sb.append(part.text)
        }
        return sb.toString()
    }
}
