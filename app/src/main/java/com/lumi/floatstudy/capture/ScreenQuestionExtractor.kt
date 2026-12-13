package com.lumi.floatstudy.capture

/** Lightweight, offline isolation of the visible exam question from the whole-screen OCR.
 * Returns null for ambiguous screens rather than submitting UI chrome to the AI model.
 * The original crop-first OCR pathway is intentionally unaffected.
 */
object ScreenQuestionExtractor {
    private val option = Regex("^\\s*(?:([A-Ha-h])[.．、:：)）]|[（(]([A-Ha-h])[)）])\\s*.+")
    private val questionMark = Regex("[?？]|[（(]\\s*[)）]|(?:下列|以下|正确的是|错误的是|这说明|这表明|属于|不属于|选出|选择)")
    private val uiNoise = Regex("^(?:返回|统计|提交|完成|上一题|下一题|保存|确定|答题卡|退出|继续|答题进度|查看解析|查看答案|取消|单选|多选|单选题|多选题|判断题|已答\\s*\\d*|\\d{1,3}\\s*/\\s*\\d{1,3})$")
    private val otherQuestionStart = Regex("^\\d{1,3}[.．、]\\s*[^.．0-9]")

    fun extract(screenText: String): String? {
        val lines = screenText.lines().map { it.trim().replace(Regex("[\\t ]{2,}"), " ") }
            .filter { it.isNotBlank() && !uiNoise.matches(it) }
        if (lines.isEmpty()) return null
        data class Marker(val index: Int, val letter: Int)
        data class Candidate(val body: String, val points: Int)
        val markers = lines.mapIndexedNotNull { i, text ->
            val match = option.find(text) ?: return@mapIndexedNotNull null
            Marker(i, (match.groupValues[1].ifBlank { match.groupValues[2] })[0].uppercaseChar().code)
        }
        val candidates = mutableListOf<Candidate>()
        for (start in markers.indices) {
            val selected = mutableListOf(markers[start])
            for (next in markers.drop(start + 1)) {
                val previous = selected.last()
                if (next.letter != previous.letter + 1 || next.index - previous.index > 4) break
                selected += next
                if (selected.size >= 6) break
            }
            if (selected.size < 2) continue
            val first = selected.first().index
            val before = mutableListOf<String>()
            var k = first - 1
            while (k >= 0 && before.size < 8 && option.find(lines[k]) == null) {
                val line = lines[k]
                if (before.isNotEmpty() && otherQuestionStart.containsMatchIn(line)) break
                before.add(0, line)
                k--
            }
            val stem = before.takeLast(6).joinToString("\n")
            if (stem.length < 8) continue
            val options = selected.mapIndexed { idx, marker ->
                val next = selected.getOrNull(idx + 1)?.index ?: (marker.index + 3).coerceAtMost(lines.size)
                lines.subList(marker.index, next).take(3).joinToString(" ")
            }.joinToString("\n")
            val combined = (stem + "\n" + options).take(2600)
            val score = selected.size * 6 +
                (if (questionMark.containsMatchIn(stem)) 10 else 0) +
                (if (selected.first().letter == 'A'.code) 6 else 0)
            candidates += Candidate(combined, score)
        }
        if (candidates.isNotEmpty()) return candidates.maxByOrNull { it.points }?.body
        // Judgment / short-answer problems sometimes omit lettered options entirely.
        for (i in lines.indices.reversed()) {
            if (!questionMark.containsMatchIn(lines[i])) continue
            val stem = lines.subList((i - 3).coerceAtLeast(0), i + 1)
                .dropWhile { it.length < 3 }.joinToString("\n")
            if (stem.length >= 14) return stem.take(1800)
        }
        return null
    }
}
