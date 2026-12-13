package com.lumi.floatstudy.core
import org.junit.Test
import org.junit.Assert.*
class VisionResultTest {
    @Test fun completeAnswerUsesExtractedQuestion() {
        val result = AnswerParser.parseVision("""{"status":"ok","question":"2+2?","answer":"4","analysis":"相加"}""", "placeholder", "agnes")
        assertEquals("2+2?", result.question)
        assertEquals("4", result.answer)
        assertEquals("agnes", result.provider)
    }
    @Test fun incompleteOrAmbiguousIsNotAnAnswer() {
        for (raw in listOf(
            """{"status":"ambiguous","analysis":"两道题"}""",
            """{"status":"no_question","analysis":"导航栏"}""",
            """{"status":"unreadable","analysis":"选项缺失"}""",
            """{"status":"uncertain","analysis":"无法确定"}""",
            """{"question":"x","answer":"y","analysis":"z"}""",
            """{"status":"ok","question":"x","answer":"","analysis":"z"}""",
            """{"status":"ok","question":null,"answer":"y","analysis":"z"}""",
            "not json"
        )) {
            assertTrue(runCatching { AnswerParser.parseVision(raw, "placeholder", "agnes") }.isFailure)
        }
    }
}
