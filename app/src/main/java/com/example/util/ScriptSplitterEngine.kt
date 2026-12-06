package com.example.util

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Calibrated directly to real Bengali YouTube Movie-Explanation narration in Google AI Studio TTS:
 * User real benchmark: ~411 Bengali words ≈ 02:10 (130 seconds) => ~190 words per minute (WPM).
 */
enum class VoicePacePreset(
    val labelBn: String,
    val wpm: Double,
    val subtitleBn: String
) {
    SLOW_165("ধীর", 165.0, "১৬৫ শব্দ/মি."),
    NORMAL_190("আমার স্পিড", 190.0, "১৯০ শব্দ/মি."),
    FAST_215("দ্রুত", 215.0, "২১৫ শব্দ/মি.")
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
    val startsNewParagraph: Boolean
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
 * Word-Count Calibrated Smart Bengali Script-to-Parts Splitter.
 *
 * Calibrated to user's exact Google AI Studio TTS benchmark:
 * - ~400–411 words ≈ 02:06 – 02:10 minutes (190 WPM)
 * - Target per part: ~400 words (adjustable 360 / 400 / 440 words)
 * - Flexible ceiling: 475 words (~2:30) or 505 words (~2:40) — strictly NEVER reaching 3:00 (~570 words)
 * - Hunts for natural Bengali scene/time transition openers ("এরপর", "কিছুক্ষণ পর", "ঠিক তখনই",
 *   "অন্যদিকে", "পরের দিন", "হঠাৎ", etc.) so minor TTS voice tone shifts between parts go unnoticed.
 * - Preserves 100% of the user's original script wording verbatim.
 */
object ScriptSplitterEngine {

    const val DEFAULT_TARGET_WORDS = 400 // ~2:06 at 190 WPM (matches user's 411 words = 2:10)
    const val DEFAULT_MAX_WORDS = 505    // ~2:39 at 190 WPM (strictly under 2:40 / never 3:00)
    const val HARD_CEILING_SECONDS = 165 // Strict < 2:45 ceiling so it never reaches 3:00

    // Tier 1: Strong scene, time, or perspective transition phrases (sorted longest-first)
    private val STRONG_TRANSITION_PHRASES = listOf(
        "পরের দিন সকালে",
        "পরদিন সকালে",
        "পরদিন রাতে",
        "পরের দিন রাতে",
        "বেশ কিছুক্ষণ পর",
        "এর কিছুক্ষণ পর",
        "তার কিছুক্ষণ পর",
        "অল্প কিছুক্ষণ পর",
        "আজ অনেকদিন পর",
        "অনেকদিন পর",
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
        "কিছুদিন আগে",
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
        "কিন্তু পরক্ষণেই",
        "পরক্ষণেই",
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
        "আজ",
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

    /**
     * Exact word-count based duration estimation calibrated to user's real measurement:
     * At 190 WPM: 411 words = 130s (02:10), 400 words = 126s (02:06), 475 words = 150s (02:30), 505 words = 159s (02:39).
     */
    fun estimateSecondsFromWords(wordCount: Int, pace: VoicePacePreset): Int {
        if (wordCount <= 0) return 0
        return ((wordCount.toDouble() / pace.wpm.coerceAtLeast(100.0)) * 60.0)
            .roundToInt()
            .coerceAtLeast(1)
    }

    fun wordsForSeconds(seconds: Int, pace: VoicePacePreset): Int {
        return ((seconds.toDouble() / 60.0) * pace.wpm).roundToInt().coerceAtLeast(50)
    }

    /**
     * Tokenizes raw Bengali/mixed script into ordered sentences while preserving
     * exact user text and paragraph boundary metadata.
     * Even if a block is missing '।' (dari), oversized blocks are cleanly broken RIGHT BEFORE
     * internal Bengali transition phrases (e.g., "ঠিক তখনই", "এরপর", "কিছুক্ষণ পর")!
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
            val lines = paragraph.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            var isFirstInParagraph = true

            for (line in lines) {
                val pieces = splitLineIntoSentences(line)
                for (piece in pieces) {
                    val trimmed = piece.trim()
                    if (trimmed.isEmpty()) continue
                    val words = countWords(trimmed)
                    if (words == 0) continue

                    // If a run-on block without '।' is long (> 45 words), break it cleanly right before
                    // any internal strong Bengali transition phrase so cuts can land on "ঠিক তখনই" / "এরপর" etc.!
                    if (words > 45) {
                        val subClauses = splitUnpunctuatedRunOnBlock(trimmed, maxWordsPerClause = 48)
                        for ((subIdx, clause) in subClauses.withIndex()) {
                            val cw = countWords(clause)
                            if (cw <= 0) continue
                            val startsPara = isFirstInParagraph && subIdx == 0 && pIndex > 0
                            result.add(
                                ScriptSentence(
                                    index = sentenceIdx++,
                                    text = clause,
                                    wordCount = cw,
                                    startsNewParagraph = startsPara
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
                                startsNewParagraph = startsPara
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
        val prev = text.getOrNull(dotIndex - 1)
        val next = text.getOrNull(dotIndex + 1)
        if (prev == '.' || next == '.') return false
        if (prev != null && prev.isDigit() && next != null && next.isDigit()) return false
        return next == null || next.isWhitespace()
    }

    /**
     * Handles real-world dictated/fast-typed Bengali scripts that sometimes omit '।' (dari)
     * across 60–150 words. First splits right before internal strong transition cues
     * ("ঠিক তখনই", "এরপর", "কিছুক্ষণ পর", "হঠাৎ", "অন্যদিকে", etc.), then falls back to comma/word chunks.
     */
    private fun splitUnpunctuatedRunOnBlock(block: String, maxWordsPerClause: Int): List<String> {
        val tokens = block.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.size <= maxWordsPerClause) return listOf(block)

        val out = mutableListOf<String>()
        val buf = mutableListOf<String>()

        var i = 0
        while (i < tokens.size) {
            // Check if remaining text starting at token i begins with a strong Bengali transition phrase
            if (buf.size >= 14) {
                val lookahead = buildString {
                    for (k in i until (i + 4).coerceAtMost(tokens.size)) {
                        if (k > i) append(' ')
                        append(tokens[k])
                    }
                }
                val hitsStrongCue = STRONG_TRANSITION_PHRASES.any { phrase ->
                    startsWithPhraseBoundary(lookahead, phrase)
                }
                if (hitsStrongCue) {
                    out.add(buf.joinToString(" "))
                    buf.clear()
                }
            }

            val tok = tokens[i]
            buf.add(tok)
            val endsWithComma = tok.endsWith(",") || tok.endsWith(";") || tok.endsWith("—")
            if (buf.size >= maxWordsPerClause || (buf.size >= 28 && endsWithComma)) {
                out.add(buf.joinToString(" "))
                buf.clear()
            }
            i++
        }

        if (buf.isNotEmpty()) {
            out.add(buf.joinToString(" "))
        }
        return out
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
                    tierScore = 128.0 + paraBonus,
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
                    tierScore = 112.0 + paraBonus,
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
                tierScore = 52.0,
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
                reasonBn = "ওয়ার্ড লিমিট রক্ষায় বাক্যের শেষে ভাগ করা হয়েছে"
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
        return nextChar.isWhitespace() ||
            nextChar in charArrayOf(',', '।', '?', '!', ':', ';', '—', '–', '-', '"', '\'', '”', '’')
    }

    /**
     * Exact Word-Count Based Smart Transition Splitter:
     * - Default Target: ~400 words (~02:06 at 190 WPM, calibrated to user's 411 words = 02:10)
     * - Flexible Max Window: up to maxAllowedWords (e.g., 475 words = 2:30, or 505 words = 2:40)
     *   strictly NEVER hitting 3:00 (~570 words).
     * - Searches [minWords .. maxAllowedWords] for the cleanest Bengali scene-transition opener.
     */
    fun splitScriptByWordCount(
        sentences: List<ScriptSentence>,
        pace: VoicePacePreset = VoicePacePreset.NORMAL_190,
        targetWords: Int = DEFAULT_TARGET_WORDS,
        maxAllowedWords: Int = DEFAULT_MAX_WORDS,
        customCues: List<String> = emptyList()
    ): List<ScriptPartItem> {
        if (sentences.isEmpty()) return emptyList()

        // Hard ceiling so even at current WPM it never approaches 3:00
        val hardMaxByTime = wordsForSeconds(HARD_CEILING_SECONDS, pace)
        val safeMaxWords = maxAllowedWords.coerceIn(320, hardMaxByTime.coerceAtLeast(360))
        val safeTargetWords = targetWords.coerceIn(260, (safeMaxWords - 30).coerceAtLeast(280))
        val minCutWords = (safeTargetWords * 0.80).roundToInt().coerceAtLeast(240)

        val prefixWords = IntArray(sentences.size + 1)
        for (i in sentences.indices) {
            prefixWords[i + 1] = prefixWords[i] + sentences[i].wordCount
        }

        val cutStarts = mutableListOf(0)
        var startIdx = 0
        val n = sentences.size

        while (startIdx < n) {
            val remainingWords = prefixWords[n] - prefixWords[startIdx]
            // Everything remaining fits comfortably within our max word limit (e.g., 411 <= 505!)
            if (remainingWords <= safeMaxWords) {
                break
            }

            // If remaining words are slightly over max (e.g., 520 to 780 words),
            // balance the final two parts nicely (~350 + ~350) instead of 490 + 60!
            val desiredTarget = if (remainingWords <= (safeMaxWords * 1.62).roundToInt()) {
                (remainingWords / 2).coerceIn(minCutWords, safeTargetWords)
            } else {
                safeTargetWords
            }

            var bestCut = -1
            var bestScore = Double.NEGATIVE_INFINITY
            var fallbackCutBeforeCeiling = -1

            for (cand in (startIdx + 1) until n) {
                val chunkWords = prefixWords[cand] - prefixWords[startIdx]
                if (chunkWords <= safeMaxWords) {
                    fallbackCutBeforeCeiling = cand
                }
                if (chunkWords > safeMaxWords) {
                    break
                }
                if (chunkWords < minCutWords) {
                    continue
                }

                val tailWords = prefixWords[n] - prefixWords[cand]
                val tinyTailPenalty = when {
                    tailWords < 95 -> -95.0
                    tailWords < 160 -> -35.0
                    else -> 0.0
                }

                val transition = detectOpeningTransition(sentences[cand], customCues)

                // Word-count proximity score around desiredTarget (e.g., 400 words):
                // Gentle decay up to safeMaxWords (475–505 words) so a strong Bengali transition
                // at 430–480 words cleanly wins over a blind mid-scene cut at 400 words!
                val diff = (chunkWords - desiredTarget).toDouble()
                val wordScore = when {
                    abs(diff) <= 35.0 -> 34.0 - abs(diff) * 0.20
                    diff > 0.0 -> 27.0 - diff * 0.24
                    else -> 24.0 - abs(diff) * 0.34
                }

                val totalScore = transition.tierScore + wordScore + tinyTailPenalty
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
     * Rebuilds parts from explicit cut start indices while preserving 100% of original text verbatim.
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
            val estSec = estimateSecondsFromWords(totalWords, pace)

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
     * Validates Gemini AI-suggested cut indices against the exact word-count ceiling so
     * no part ever crosses maxAllowedWords (~2:40) or approaches 3:00.
     */
    fun applyValidatedAiCuts(
        sentences: List<ScriptSentence>,
        aiCuts: List<AiCutDecision>,
        pace: VoicePacePreset,
        targetWords: Int = DEFAULT_TARGET_WORDS,
        maxAllowedWords: Int = DEFAULT_MAX_WORDS,
        customCues: List<String> = emptyList(),
        donePartNumbers: Set<Int> = emptySet()
    ): List<ScriptPartItem> {
        if (sentences.isEmpty()) return emptyList()
        val hardMaxByTime = wordsForSeconds(HARD_CEILING_SECONDS, pace)
        val safeMaxWords = maxAllowedWords.coerceIn(320, hardMaxByTime.coerceAtLeast(360))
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
            val segWords = segSlice.sumOf { it.wordCount }

            if (segStart > 0 && finalStarts.last() != segStart) {
                finalStarts.add(segStart)
            }

            if (segWords > safeMaxWords) {
                val subParts = splitScriptByWordCount(
                    sentences = segSlice,
                    pace = pace,
                    targetWords = targetWords,
                    maxAllowedWords = safeMaxWords,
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
     * between parts so the user can paste into Notepad and copy part-by-part cleanly.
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
                "$headerBase (${part.wordCount} শব্দ • ~${formatDurationMmSs(part.estimatedSeconds)})"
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
