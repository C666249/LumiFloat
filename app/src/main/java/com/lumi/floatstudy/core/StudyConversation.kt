package com.lumi.floatstudy.core

/** Only the current local session is sent, and only when the user taps Send.
 * The original problem, answer and explanation are kept together for follow-ups.
 */
enum class ChatRole { USER, ASSISTANT }

data class ChatTurn(val role: ChatRole, val text: String)
data class ContextMessage(val role: String, val content: String)

object StudyConversation {
    private fun shorten(text: String, limit: Int): String =
        if (text.length <= limit) text else text.take(limit) + "\n（较长内容已截断）"

    fun messages(root: Answer?, turns: List<ChatTurn>): List<ContextMessage> {
        val result = mutableListOf<ContextMessage>()
        if (root != null) {
            result += ContextMessage("user", "本轮学习的原题：\n" + shorten(root.question, 3600))
            result += ContextMessage("assistant", "之前给出的答案：\n" + shorten(root.answer, 1800) +
                "\n之前的解析：\n" + shorten(root.analysis, 3600))
        }
        // Bounded prior dialog prevents unbounded API charges. Always include the latest question.
        for (turn in turns.takeLast(14)) {
            if (turn.text.isNotBlank()) {
                result += ContextMessage(if (turn.role == ChatRole.USER) "user" else "assistant",
                    shorten(turn.text, 3500))
            }
        }
        return result
    }
}
