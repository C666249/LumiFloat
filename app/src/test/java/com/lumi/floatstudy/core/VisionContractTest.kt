package com.lumi.floatstudy.core

import com.lumi.floatstudy.capture.*
import okio.Buffer
import org.json.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Base64

class VisionContractTest {
    private val agnes = AiModel("agnes","Agnes Flash","https://apihub.agnes-ai.com/v1","agnes-3.0-flash",true)
    private val target = requireNotNull(VisionTarget.from(agnes))
    private val textOnly = AiModel("other","DeepSeek","https://api.deepseek.com","deepseek-chat",true)
    private fun envelope(result: Any, reason: String = "stop"): JSONObject = JSONObject().put("choices",
        JSONArray().put(JSONObject().put("finish_reason",reason).put("message",
            JSONObject().put("role","assistant").put("content",result))))
    private val valid = """{"status":"ok","answer":"B","question":"选择：A. 1  B. 2","analysis":"理由 🧪"}"""

    @Test fun originalTargetOnlyOnceAndOnlyFresh() {
        val auth = VisionPermit(target, 20L)
        assertTrue(auth.consume(target, 100L))
        assertFalse(auth.consume(target, 101L))
        val substitutions = listOf(null, target.copy(profile="x"), target.copy(endpoint="https://elsewhere.invalid/"), target.copy(model="new"))
        substitutions.forEach {
            val once = VisionPermit(target, 20L)
            assertFalse(once.consume(it, 25L))
            assertFalse(once.consume(target, 26L))
        }
        assertFalse(VisionPermit(target, 30L).consume(target, 29L))
        assertFalse(VisionPermit(target, 30L).consume(target, 120031L))
        assertFalse(VisionPermit(null, 30L).consume(null, 31L))
        val frame = RetryFrame("clip_x.jpg", target, 30L, true)
        assertTrue(frame.matches(target, 300029L))
        assertFalse(frame.matches(target, 300030L))
        assertFalse(frame.matches(null, 31L))
    }
    @Test fun directNeverRunsOcrOrMisroutesUnsupportedModels() {
        assertEquals(ScreenshotAction.DIRECT_IMAGE, ScreenshotDecision.choose(true,true,true))
        assertEquals(ScreenshotAction.AUTO_OCR, ScreenshotDecision.choose(false,true,true))
        assertEquals(ScreenshotAction.MANUAL_CROP, ScreenshotDecision.choose(true,false,false))
        assertNull(VisionTarget.from(textOnly))
        assertNull(VisionTarget.from(agnes.copy(baseUrl="http://invalid")))
        assertNull(VisionTarget.from(agnes.copy(vision=false)))
        assertNull(VisionTarget.from(agnes.copy(modelId="agnes-image-2.1-flash")))
        assertTrue(textOnly.copy(modelId="deepseek-flash").acceptsImages)
        assertThrows(IllegalArgumentException::class.java) { VisionWire.request(textOnly,"k",byteArrayOf(1)) }
    }
    @Test fun requestUsesSingleNativeImageAndNoPriorContext() {
        val image = byteArrayOf(32,-1,5,6)
        val req = VisionWire.request(agnes,"fixture-only",image)
        assertEquals(target.endpoint, req.url.toString())
        assertTrue(req.body!!.isOneShot())
        val body = JSONObject(Buffer().also(req.body!!::writeTo).readUtf8())
        assertFalse(body.getBoolean("stream"))
        assertEquals(agnes.modelId, body.getString("model"))
        val messages = body.getJSONArray("messages")
        assertEquals(2, messages.length())
        val parts = messages.getJSONObject(1).getJSONArray("content")
        assertEquals(2,parts.length())
        assertEquals("text",parts.getJSONObject(0).getString("type"))
        val payload = parts.getJSONObject(1).getJSONObject("image_url").getString("url")
        assertEquals("data:image/jpeg;base64,"+Base64.getEncoder().encodeToString(image),payload)
        assertFalse(body.toString().contains("fixture-only"))
        assertFalse(body.has("response_format"))
        val ds = VisionWire.request(textOnly.copy(modelId="deepseek-flash"),"fixture-only",image)
        val dsBody = JSONObject(Buffer().also(ds.body!!::writeTo).readUtf8())
        assertEquals("json_object",dsBody.getJSONObject("response_format").getString("type"))
        assertThrows(IllegalArgumentException::class.java) { VisionWire.request(agnes,"k",ByteArray(VisionWire.MAX_JPEG + 1)) }
    }
    @Test fun oneCompleteUnambiguousAnswer() {
        val result = VisionWire.answer(envelope(valid).toString(),agnes)
        assertEquals("B",result.answer)
        assertEquals("选择：A. 1  B. 2",result.question)
        assertEquals("理由 🧪",result.analysis)
    }
    @Test fun incompleteRefusedMalformedOrReasoningOnlyIsNeverAnAnswer() {
        val malformed = mutableListOf("data: [DONE]", envelope(valid).toString()+"suffix", "{}", "[]",
            envelope(valid+" random").toString(), envelope(valid.dropLast(2)).toString(),
            envelope(JSONArray()).toString(), envelope("").toString(), envelope("   ").toString(),
            envelope(valid).put("error",JSONObject()).toString(),
            envelope(valid).apply { getJSONArray("choices").put(JSONObject()) }.toString())
        for (reason in listOf("length","content_filter","tool_calls","","insufficient_system_resource"))
            malformed.add(envelope(valid, reason).toString())
        for (name in listOf("refusal","tool_calls","function_call","reasoning_content")) {
            val obj = envelope(valid)
            val message = obj.getJSONArray("choices").getJSONObject(0).getJSONObject("message")
            message.put(name,valid)
            if (name == "reasoning_content") message.remove("content")
            malformed.add(obj.toString())
        }
        malformed.add(envelope(valid).apply {
            getJSONArray("choices").getJSONObject(0).getJSONObject("message").put("role","system")
        }.toString())
        malformed.forEach { assertTrue("Rejected: $it",runCatching { VisionWire.answer(it,agnes) }.isFailure) }
    }
}
