package dev.dlqtriage.adapter.input.rest

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

@Component
class ApprovalTokenInterceptor(
    @param:Value("\${agent.approval-token:}") private val configuredToken: String,
) : HandlerInterceptor {
    override fun preHandle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any,
    ): Boolean {
        val providedToken = request.getHeader(APPROVAL_TOKEN_HEADER)
        return when {
            configuredToken.isBlank() -> {
                response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Approval token is not configured.")
                false
            }
            providedToken == null ||
                !MessageDigest.isEqual(
                    configuredToken.toByteArray(StandardCharsets.UTF_8),
                    providedToken.toByteArray(StandardCharsets.UTF_8),
                ) -> {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid approval token.")
                false
            }
            else -> true
        }
    }

    private companion object {
        const val APPROVAL_TOKEN_HEADER = "X-Approval-Token"
    }
}
