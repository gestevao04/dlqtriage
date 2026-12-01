package dev.dlqtriage.adapter.input.rest

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse

class ApprovalTokenInterceptorTest {
    private val interceptor = ApprovalTokenInterceptor("configured-token")

    @Test
    fun rejectsMissingAndIncorrectTokens() {
        val missingResponse = MockHttpServletResponse()
        val incorrectRequest = MockHttpServletRequest().apply { addHeader("X-Approval-Token", "wrong") }
        val incorrectResponse = MockHttpServletResponse()

        assertThat(interceptor.preHandle(MockHttpServletRequest(), missingResponse, Any())).isFalse()
        assertThat(missingResponse.status).isEqualTo(401)
        assertThat(interceptor.preHandle(incorrectRequest, incorrectResponse, Any())).isFalse()
        assertThat(incorrectResponse.status).isEqualTo(401)
    }

    @Test
    fun allowsRequestsWithTheConfiguredTokenAndFailsClosedWhenNotConfigured() {
        val request = MockHttpServletRequest().apply { addHeader("X-Approval-Token", "configured-token") }
        val response = MockHttpServletResponse()
        val unconfiguredResponse = MockHttpServletResponse()

        assertThat(interceptor.preHandle(request, response, Any())).isTrue()
        assertThat(ApprovalTokenInterceptor("").preHandle(MockHttpServletRequest(), unconfiguredResponse, Any()))
            .isFalse()
        assertThat(unconfiguredResponse.status).isEqualTo(503)
    }
}
