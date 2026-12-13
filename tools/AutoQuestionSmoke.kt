import com.lumi.floatstudy.capture.ScreenQuestionExtractor

fun main() {
    val mcq = """返回
5/50
已答4
第二章 认识世界
恩格斯说：“人的智力是按照人如何学会改造自然界而发展的。”这说明（ ）
A. 自然界是认识发展的动力
B. 实践是认识发展的动力
C. 人的认识具有主观能动性
D. 人具有认识自然的能力
统计"""
    val a = ScreenQuestionExtractor.extract(mcq) ?: error("did not identify MCQ")
    check(a.contains("恩格斯说"))
    check(a.contains("A. 自然界"))
    check(a.contains("D. 人具有"))
    check(!a.contains("返回"))
    check(!a.contains("统计"))
    check(ScreenQuestionExtractor.extract("返回\n统计\n已答4\n下一题") == null)
    val judgment = ScreenQuestionExtractor.extract("行政法的基本原则包括依法行政和合理行政。（ ）")
    check(judgment?.contains("行政法") == true)
    val multiline = """第二章
“从物到感觉和思想”与“从思想和感觉到物”，这是（）
A. 辩证唯物论与旧唯物论两条认识
路线的对立
B. 辩证法和形而上学的对立
C. 唯物论与唯心论两条认识路线的对立
D. 其他选项
"""
    val wrapped = ScreenQuestionExtractor.extract(multiline) ?: error("wrapped option failed")
    check(wrapped.contains("A. 辩证唯物论与旧唯物论两条认识 路线的对立"))
    check(wrapped.contains("C. 唯物论与唯心论"))
    println("AutoQuestion smoke: 4 cases passed")
}
