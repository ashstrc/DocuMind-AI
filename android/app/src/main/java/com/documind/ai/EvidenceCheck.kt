package com.documind.ai

internal object EvidenceCheck {
    fun valid(answer: String, count: Int): Boolean {
        val refs = Regex("\\[(\\d+)\\]").findAll(answer).toList()
        return refs.isNotEmpty() && refs.all { it.groupValues[1].toIntOrNull() in 1..count } && Regex("[\\p{L}]").containsMatchIn(answer)
    }
}
