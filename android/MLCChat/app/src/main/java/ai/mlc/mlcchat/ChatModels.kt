package ai.mlc.mlcchat

import java.util.concurrent.atomic.AtomicLong

private val idGenerator = AtomicLong(1L)

enum class ChatRole {
    System,
    User,
    Assistant,
}

data class ChatMessage(
    val id: Long = idGenerator.getAndIncrement(),
    val role: ChatRole,
    val content: String,
)

data class ModelSpec(
    val modelId: String,
    val model: String? = null,
    val modelLib: String? = null,
    val estimatedVramBytes: Long? = null,
)

data class ChatUiState(
    val models: List<ModelSpec> = emptyList(),
    val selectedModelId: String? = null,
    val messages: List<ChatMessage> = listOf(
        ChatMessage(
            role = ChatRole.System,
            content = "You are a concise on-device assistant running locally with MLC LLM.",
        ),
    ),
    val input: String = "",
    val isLoadingModel: Boolean = false,
    val isGenerating: Boolean = false,
    val statusText: String = "Loading app...",
    val runtimeStats: String? = null,
)
