package com.lumi.floatstudy.core

import org.junit.Assert.*
import org.junit.Test

class ApiUrlTest {
    @Test fun addsChatRouteWithoutRepeatingIt() {
        assertEquals("https://api.deepseek.com/chat/completions",ApiUrl.endpoint("https://api.deepseek.com/"))
        assertEquals("https://apihub.agnes-ai.com/v1/chat/completions",
            ApiUrl.endpoint("https://apihub.agnes-ai.com/v1"))
        assertEquals("https://a.com/v1/chat/completions",ApiUrl.endpoint("https://a.com/v1/chat/completions"))
    }
    @Test fun rejectsPlainHttpAndCredentialInjection() {
        assertNull(ApiUrl.endpoint("http://a.com/v1"))
        assertNull(ApiUrl.endpoint("https://user:pass@a.com/v1"))
        assertNull(ApiUrl.endpoint("javascript:alert(1)"))
        assertNull(ApiUrl.endpoint("https://a.com/v1?token=hello"))
    }
}
