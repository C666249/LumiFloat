import com.lumi.floatstudy.core.ApiUrl
fun main() {
    check(ApiUrl.endpoint("https://api.deepseek.com") == "https://api.deepseek.com/chat/completions")
    check(ApiUrl.endpoint("https://apihub.agnes-ai.com/v1/") == "https://apihub.agnes-ai.com/v1/chat/completions")
    check(ApiUrl.endpoint("http://unsafe.example") == null)
    check(ApiUrl.endpoint("https://user:key@unsafe.example") == null)
    check(ApiUrl.endpoint("https://a.test/v1/chat/completions") == "https://a.test/v1/chat/completions")
    println("PASS: 5 API URL tests")
}
