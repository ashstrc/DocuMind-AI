package com.documind.ai
fun main(){
val s=listOf("0CR engine  Google ML Kit\nDetection engine  OpenCV\nRAM  6 GB\nVerification code: DX829K")
check(FactEngine.answer("Which OCR engine does DocuMind use?",s)?.value=="Google ML Kit")
check(FactEngine.answer("What is the verification code?",s)?.value=="DX829K")
check(FactEngine.answer("What is the annual revenue?",s)==null)
check(FactEngine.answer("What is RAM?",s+"RAM  8 GB")==null)
check(FactEngine.answer("What processor and RAM?",s)==null)
println("5 tests passed")
}
