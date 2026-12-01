package dev.dlqtriage.adapter.input.rest

import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class ApprovalWebConfiguration(
    private val approvalTokenInterceptor: ApprovalTokenInterceptor,
) : WebMvcConfigurer {
    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(approvalTokenInterceptor).addPathPatterns("/api/approvals/**")
    }
}
