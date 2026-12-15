package com.ekranfreni.app.privacy

import android.graphics.Rect
import com.google.mlkit.vision.text.Text
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class RedactionCandidate(
    val id: String,
    val type: SensitiveType,
    val previewText: String,
    val boundingBox: Rect,
    val isSelected: Boolean = true
)

class SensitiveDataDetector {

    fun detect(visionText: Text): List<RedactionCandidate> {
        val results = mutableListOf<RedactionCandidate>()
        var counter = 0

        fun addIfDistinct(type: SensitiveType, preview: String, box: Rect) {
            val isDuplicate = results.any { existing ->
                overlapRatio(existing.boundingBox, box) >= 0.72f
            }
            if (!isDuplicate) {
                results += RedactionCandidate(
                    id = "auto_${counter++}",
                    type = type,
                    previewText = maskPreview(preview),
                    boundingBox = Rect(box)
                )
            }
        }

        // 1. Satır bazlı regex ve doğrulama eşleşmeleri
        for (block in visionText.textBlocks) {
            val lines = block.lines
            for (line in lines) {
                val matches = SensitiveRuleEngine.findMatches(line.text)
                for (match in matches) {
                    val box = mapRangeToBox(line, match.range) ?: line.boundingBox
                    if (box != null) {
                        addIfDistinct(match.type, match.rawValue, box)
                    }
                }
            }

            // 2. Blok içi etiket -> değer eşleşmeleri (tek sütunlu / aynı satır)
            val labeledMatches = SensitiveRuleEngine.findLabeledMatches(lines.map { it.text })
            for (match in labeledMatches) {
                val targetLine = lines[match.lineIndex]
                val box = mapRangeToBox(targetLine, match.charRange) ?: targetLine.boundingBox
                if (box != null) {
                    addIfDistinct(
                        match.type,
                        targetLine.text.substring(match.charRange),
                        box
                    )
                }
            }
        }

        // 3. Bloklar arası iki sütunlu etiket -> değer eşleşmeleri (Sol: Etiket, Sağ: Değer)
        val allLines = visionText.textBlocks
            .flatMap { it.lines }
            .filter { it.boundingBox != null }

        for (labelLine in allLines) {
            val labelBox = labelLine.boundingBox ?: continue
            val type = SensitiveRuleEngine.matchLabel(labelLine.text) ?: continue

            val verticalTolerance = max(labelBox.height() * 0.85f, 16f)
            val rightAligned = allLines
                .filter { candidate ->
                    if (candidate === labelLine) return@filter false
                    val cBox = candidate.boundingBox ?: return@filter false
                    val isToTheRight = cBox.left >= labelBox.right - (labelBox.height() * 0.25f)
                    val sameRow = abs(cBox.centerY() - labelBox.centerY()) <= verticalTolerance
                    isToTheRight && sameRow && !SensitiveRuleEngine.isNewFieldHeader(candidate.text)
                }
                .sortedBy { it.boundingBox!!.left }

            if (rightAligned.isNotEmpty()) {
                val primaryBox = rightAligned.mapNotNull { it.boundingBox }.reduce { acc, rect ->
                    Rect(acc).apply { union(rect) }
                }
                val combinedText = rightAligned.joinToString(" ") { it.text }
                addIfDistinct(type, combinedText, primaryBox)

                // Adres alanı sağ sütunda alt satıra taşıyorsa devam satırlarını da yakala
                if (type == SensitiveType.ADDRESS) {
                    var anchorBox = primaryBox
                    repeat(2) {
                        val nextLine = allLines
                            .filter { candidate ->
                                val cBox = candidate.boundingBox ?: return@filter false
                                val below = cBox.top >= anchorBox.bottom - 4 &&
                                    cBox.top <= anchorBox.bottom + max(anchorBox.height() * 1.4f, 24f)
                                val sameColumn = cBox.left >= anchorBox.left - anchorBox.height() * 2
                                below && sameColumn && SensitiveRuleEngine.isAddressContinuation(candidate.text)
                            }
                            .minByOrNull { it.boundingBox!!.top }

                        val nextBox = nextLine?.boundingBox
                        if (nextLine != null && nextBox != null) {
                            addIfDistinct(SensitiveType.ADDRESS, nextLine.text, nextBox)
                            anchorBox = nextBox
                        }
                    }
                }
            }
        }

        return results
    }

    private fun mapRangeToBox(line: Text.Line, matchRange: IntRange): Rect? {
        var cursor = 0
        var unionRect: Rect? = null
        for (element in line.elements) {
            val start = line.text.indexOf(element.text, cursor).takeIf { it >= 0 } ?: continue
            val end = start + element.text.length - 1
            cursor = end + 1

            if (start <= matchRange.last && end >= matchRange.first) {
                element.boundingBox?.let { box ->
                    unionRect = unionRect?.apply { union(box) } ?: Rect(box)
                }
            }
        }
        return unionRect
    }

    private fun overlapRatio(a: Rect, b: Rect): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)
        if (interRight <= interLeft || interBottom <= interTop) return 0f

        val interArea = (interRight - interLeft).toLong() * (interBottom - interTop).toLong()
        val minArea = min(
            a.width().toLong() * a.height().toLong(),
            b.width().toLong() * b.height().toLong()
        ).coerceAtLeast(1L)
        return interArea.toFloat() / minArea.toFloat()
    }

    private fun maskPreview(value: String): String {
        val trimmed = value.trim()
        return if (trimmed.length <= 4) "••••" else "${trimmed.take(2)}•••${trimmed.takeLast(2)}"
    }
}
