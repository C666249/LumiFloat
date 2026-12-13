package com.lumi.floatstudy.core

import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import org.junit.Assume
import org.junit.Test

/** Manual, one synthetic image only. Never read screenshots, preferences or user files. */
class AgnesLiveTest {
    @Test fun oneSyntheticImageThroughProductionWire() {
        Assume.assumeTrue(System.getenv("LUMI_LIVE_VISION") == "1")
        val token = requireNotNull(System.getenv("AGNES_API_KEY")) { "Test credential not configured" }
        check(token.isNotBlank())
        val jpeg = requireNotNull(javaClass.getResourceAsStream("/lumi-vision-qa.jpg")) {
            "First generate the QA fixture with java tools/SyntheticExercise.java"
        }.use { it.readBytes() }
        val model = AiModel("agnes","Agnes Flash","https://apihub.agnes-ai.com/v1","agnes-3.0-flash",true)
        val request = VisionWire.request(model,token,jpeg)
        val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .retryOnConnectionFailure(false).callTimeout(120,TimeUnit.SECONDS)
            .readTimeout(95,TimeUnit.SECONDS).build()
        val proof = try {
            client.newCall(request).execute().use {
                check(it.code == 200) { "Unexpected status" }
                val source = requireNotNull(it.body).source()
                check(!source.request(VisionWire.MAX_RESPONSE+1))
                VisionWire.answer(Charsets.UTF_8.newDecoder()
                    .decode(java.nio.ByteBuffer.wrap(source.readByteArray())).toString(),model)
            }
        } catch (_: Exception) {
            // Do not write raw external replies, headers or request bodies to JUnit.
            error("Agnes request or response validation failed")
        }
        val normalized = proof.question.filterNot { it.isWhitespace() }.replace('＋','+')
        check("14+9" in normalized && !normalized.contains("Wi-Fi",true) &&
            !normalized.contains("Page",true) && !normalized.contains("09:41"))
        check(Regex("(?<![0-9])23(?![0-9])").containsMatchIn(proof.answer) &&
            proof.analysis.isNotBlank())
    }
}
