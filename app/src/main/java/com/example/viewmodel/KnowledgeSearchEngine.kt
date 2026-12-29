package com.example.viewmodel

import com.example.model.KnowledgeDoc

data class KnowledgeSearchHit(
    val doc: KnowledgeDoc,
    val score: Double,
    val matchedTerms: List<String>,
    val snippet: String
)

/**
 * Local multi-document & multi-PDF keyword/chunk indexer and relevance ranker.
 */
object KnowledgeSearchEngine {

    private val STOPWORDS = setOf(
        "the", "and", "for", "that", "this", "with", "from", "are", "was", "were",
        "have", "has", "had", "not", "but", "what", "which", "when", "where", "how",
        "why", "who", "into", "about", "across", "all", "can", "could", "would"
    )

    fun tokenizeQuery(query: String): List<String> {
        val rawTokens = Regex("[\\p{L}\\p{N}_]{2,}")
            .findAll(query.lowercase())
            .map { it.value }
            .distinct()
            .toList()
        val meaningful = rawTokens.filterNot { it in STOPWORDS }
        return if (meaningful.isNotEmpty()) meaningful else rawTokens
    }

    fun searchDocuments(
        docs: List<KnowledgeDoc>,
        query: String
    ): List<KnowledgeSearchHit> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return docs.map { doc ->
                KnowledgeSearchHit(
                    doc = doc,
                    score = 0.0,
                    matchedTerms = emptyList(),
                    snippet = doc.extractedText.lineSequence()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .take(2)
                        .joinToString(" ")
                        .take(160)
                )
            }
        }
        val phraseLower = trimmed.lowercase()
        val terms = tokenizeQuery(trimmed)
        if (terms.isEmpty()) return emptyList()

        return docs.mapNotNull { doc ->
            val titleLower = doc.title.lowercase()
            val text = doc.extractedText
            val chunks = chunkText(text)
            val matchedTerms = mutableSetOf<String>()
            var totalScore = 0.0

            if (titleLower.contains(phraseLower)) totalScore += 18.0
            terms.forEach { term ->
                if (titleLower.contains(term)) {
                    totalScore += 7.0
                    matchedTerms.add(term)
                }
            }

            var bestSnippetScore = 0.0
            var bestSnippet = ""
            chunks.forEach { chunk ->
                val lowerChunk = chunk.lowercase()
                var chunkScore = 0.0
                if (lowerChunk.contains(phraseLower)) chunkScore += 14.0
                terms.forEach { term ->
                    val hits = countOccurrences(lowerChunk, term)
                    if (hits > 0) {
                        matchedTerms.add(term)
                        chunkScore += minOf(hits, 6) * 2.5
                    }
                }
                if (chunkScore > bestSnippetScore) {
                    bestSnippetScore = chunkScore
                    bestSnippet = trimSnippet(chunk, terms)
                }
                totalScore += chunkScore
            }

            if (matchedTerms.isEmpty() && totalScore <= 0.0) {
                null
            } else {
                // Boost documents that match more distinct query terms
                totalScore += matchedTerms.size * 5.0
                KnowledgeSearchHit(
                    doc = doc,
                    score = totalScore,
                    matchedTerms = matchedTerms.toList().sorted(),
                    snippet = bestSnippet.ifBlank {
                        text.take(160).replace('\n', ' ').trim()
                    }
                )
            }
        }.sortedByDescending { it.score }
    }

    /**
     * Selects highest-relevance chunks per document across all target documents
     * so multi-PDF Q&A gives balanced evidence from every matching file.
     */
    fun buildMultiDocContext(
        docs: List<KnowledgeDoc>,
        query: String,
        maxTotalChars: Int = 24_000
    ): List<Pair<KnowledgeDoc, String>> {
        if (docs.isEmpty()) return emptyList()
        val terms = tokenizeQuery(query)
        val phraseLower = query.trim().lowercase()
        val perDocBudget = (maxTotalChars / docs.size).coerceIn(2_000, 8_000)

        return docs.map { doc ->
            val raw = doc.extractedText
            if (raw.isBlank()) {
                doc to ""
            } else if (raw.length <= perDocBudget) {
                doc to raw
            } else {
                val chunks = chunkText(raw, chunkSize = 700, overlap = 120)
                val ranked = chunks.mapIndexed { idx, chunk ->
                    val lower = chunk.lowercase()
                    var score = if (idx == 0) 2.0 else 0.0 // slight lead bias for titles/headers
                    if (phraseLower.isNotBlank() && lower.contains(phraseLower)) score += 15.0
                    terms.forEach { t ->
                        val c = countOccurrences(lower, t)
                        if (c > 0) score += minOf(c, 5) * 3.0
                    }
                    Triple(idx, score, chunk)
                }.sortedWith(compareByDescending<Triple<Int, Double, String>> { it.second }.thenBy { it.first })

                val chosen = mutableListOf<Pair<Int, String>>()
                var used = 0
                for ((idx, _, chunk) in ranked) {
                    if (used + chunk.length + 12 > perDocBudget && chosen.isNotEmpty()) continue
                    chosen.add(idx to chunk)
                    used += chunk.length + 12
                    if (used >= perDocBudget) break
                }
                val orderedText = chosen.sortedBy { it.first }.joinToString("\n...\n") { it.second }
                doc to orderedText.take(perDocBudget)
            }
        }
    }

    internal fun chunkText(
        text: String,
        chunkSize: Int = 650,
        overlap: Int = 100
    ): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()
        if (clean.length <= chunkSize) return listOf(clean)

        val chunks = mutableListOf<String>()
        var start = 0
        while (start < clean.length) {
            val end = minOf(clean.length, start + chunkSize)
            chunks.add(clean.substring(start, end).trim())
            if (end >= clean.length) break
            start = (end - overlap).coerceAtLeast(start + 1)
        }
        return chunks
    }

    private fun trimSnippet(chunk: String, terms: List<String>): String {
        val flat = chunk.replace(Regex("\\s+"), " ").trim()
        if (flat.length <= 180) return flat
        val lower = flat.lowercase()
        val firstHit = terms.mapNotNull { term ->
            lower.indexOf(term).takeIf { it >= 0 }
        }.minOrNull() ?: 0
        val start = (firstHit - 45).coerceAtLeast(0)
        val end = minOf(flat.length, start + 180)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < flat.length) "…" else ""
        return prefix + flat.substring(start, end).trim() + suffix
    }

    private fun countOccurrences(haystack: String, needle: String): Int {
        if (needle.isEmpty()) return 0
        var count = 0
        var idx = haystack.indexOf(needle)
        while (idx >= 0) {
            count++
            idx = haystack.indexOf(needle, idx + needle.length)
        }
        return count
    }
}
