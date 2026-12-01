package dev.dlqtriage.application.port.input

import java.util.UUID

fun interface ExecuteActionUseCase {
    fun execute(decisionId: UUID): ActionExecutionResult
}

sealed interface ActionExecutionResult {
    data object Completed : ActionExecutionResult

    data class Failed(
        val reason: String,
    ) : ActionExecutionResult

    data object NotExecutable : ActionExecutionResult
}
