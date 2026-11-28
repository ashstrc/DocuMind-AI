package com.documind.ai
import com.google.mlkit.vision.text.Text
internal fun layoutText(result: Text): String {
 val lines=result.textBlocks.flatMap { it.lines }.filter { it.boundingBox!=null }.sortedBy { it.boundingBox!!.centerY() }
 val rows=mutableListOf<MutableList<Text.Line>>()
 for(line in lines){ val box=line.boundingBox!!; val row=rows.lastOrNull(); val first=row?.firstOrNull()?.boundingBox; if(first!=null && kotlin.math.abs(first.centerY()-box.centerY())<=minOf(first.height(),box.height())*0.45f) row.add(line) else rows.add(mutableListOf(line)) }
 return rows.joinToString("\n"){ row -> row.sortedBy{it.boundingBox!!.left}.joinToString("  "){it.text} }.ifBlank { result.text }.trim().replace(Regex("(?<=\\w)@\\s+(?=\\w)"), "@").replace(Regex("([A-Za-z0-9._%+-]+@[A-Za-z0-9-]+)\\s*\\.\\s*([A-Za-z]{2,})(?=\\s|$)"), "$1.$2")
}
