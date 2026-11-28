package com.documind.ai
fun main() {
    check(FactEngine.answer("What is the OCR engine?", listOf("0CR engine: Google ML Kit"))?.value == "Google ML Kit")
    check(FactEngine.answer("What is RAM?", listOf("RAM: 6 GB", "RAM: 8 GB")) == null)
    check(FactEngine.answer("What is salary?", listOf("RAM: 6 GB")) == null)
    check(FactEngine.answer("What is RAM?", listOf("RAM: 6 GB", "RAM: 6 GB"))?.value == "6 GB")
    check(EvidenceCheck.valid("RAM is 6 GB [1]", 1))
    check(!EvidenceCheck.valid("RAM is 6 GB [2]", 1))
    check(!EvidenceCheck.valid("[1]", 1))
    check(!EvidenceCheck.valid("RAM is 6 GB", 1))
    check(!EvidenceCheck.valid("RAM is 6 GB [1] [9]", 2))
    println("9 regression checks passed")
}
