package com.documind.ai

import java.util.Locale

internal object FactEngine {
    private fun normalize(s: String) = s.lowercase(Locale.ROOT).replace(Regex("\\b0cr\\b"), "ocr").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    private val question = Regex("^(?:what|which) (?:is |are )?(?:the )?(.+?)(?: does .+ use| is being used| is used)?$")
    private val row = Regex("^([^:]{1,70}?)(?:\\s*:\\s*|\\t+| {2,})(.+)$")
    data class Fact(val label: String, val value: String, val source: Int)
    fun answer(query: String, sources: List<String>): Fact? {
        val key = question.matchEntire(normalize(query))?.groupValues?.get(1) ?: return null
        if (key.split(' ').size > 6 || Regex("\\b(and|or|why|explain|compare|summarize)\\b").containsMatchIn(key)) return null
        val matches = sources.flatMapIndexed { i, text -> text.lineSequence().mapNotNull { line ->
            val m = row.matchEntire(line.trim()) ?: return@mapNotNull null
            val label = m.groupValues[1].trim(); val value = m.groupValues[2].trim()
            if (normalize(label) != key || value.isBlank() || value.length > 200 || row.containsMatchIn(value)) null else Fact(label, value, i+1)
        }.toList() }
        return matches.firstOrNull()?.takeIf { first -> matches.all { normalize(it.value) == normalize(first.value) } }
    }
}
