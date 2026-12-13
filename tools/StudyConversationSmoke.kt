import com.lumi.floatstudy.core.*

fun main() {
    val initial = Answer(
        answer = "**B**", question = "我国行政法基本原则是什么？（A/B）",
        analysis = "依法行政、合理行政等。", provider = "agnes")
    val turns = listOf(
        ChatTurn(ChatRole.USER, "为什么选 B？"),
        ChatTurn(ChatRole.ASSISTANT, "因为题干与原则不符。"),
        ChatTurn(ChatRole.USER, "能再解释一下法律依据吗？")
    )
    val context = StudyConversation.messages(initial, turns)
    check(context.size == 5) { "expected original question, solution, and 3 chat turns" }
    check(context.map { it.role } == listOf("user", "assistant", "user", "assistant", "user"))
    check("行政法" in context[0].content && "依法行政" in context[1].content)
    check(context.last().content.contains("法律依据"))
    val independent = StudyConversation.messages(null, listOf(ChatTurn(ChatRole.USER, "牛顿第二定律是什么？")))
    check(independent.size == 1 && independent[0].content.contains("牛顿"))
    check(independent.none { "行政法" in it.content })
    val overflow = List(40) { ChatTurn(ChatRole.USER, "第$it 个问题".repeat(500)) }
    val bounded = StudyConversation.messages(initial, overflow)
    check(bounded.size == 16 && bounded.all { it.content.length < 4000 })
    check("第39 个问题" in bounded.last().content)
    println("PASS: context carries original problem/answer/analysis and ordered follow-ups")
    println("PASS: new independent topic has no previous context")
    println("PASS: bounded context retains most recent message without unbounded payload")
}
