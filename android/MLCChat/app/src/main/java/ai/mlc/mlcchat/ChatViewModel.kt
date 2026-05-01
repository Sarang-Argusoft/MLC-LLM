package ai.mlc.mlcchat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val backend = ReflectiveMlcChatBackend()

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    init {
        val models = MlcConfigParser.loadModels(application)
        val selected = models.firstOrNull()?.modelId
        _uiState.update {
            it.copy(
                models = models,
                selectedModelId = selected,
                statusText = if (selected == null) {
                    "No models found."
                } else {
                    "Choose a model, then tap Load."
                },
            )
        }
    }

    fun selectModel(modelId: String) {
        _uiState.update {
            it.copy(
                selectedModelId = modelId,
                statusText = "Selected $modelId",
            )
        }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(input = text) }
    }

    fun loadModel() {
        val selectedModel = uiState.value.models.firstOrNull { it.modelId == uiState.value.selectedModelId } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingModel = true, statusText = "Loading ${selectedModel.modelId}...") }
            when (val result = backend.initialize(getApplication(), selectedModel) { progress ->
                _uiState.update { it.copy(statusText = progress) }
            }) {
                is BackendResult.Ready -> {
                    _uiState.update {
                        it.copy(
                            isLoadingModel = false,
                            statusText = "Ready with ${selectedModel.modelId}",
                            runtimeStats = result.stats,
                        )
                    }
                }
                is BackendResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            isLoadingModel = false,
                            statusText = "MLC runtime unavailable: ${result.reason}",
                            runtimeStats = null,
                        )
                    }
                }
            }
        }
    }

    fun sendMessage() {
        val text = uiState.value.input.trim()
        if (text.isEmpty()) return

        _uiState.update {
            it.copy(
                input = "",
                messages = it.messages + ChatMessage(role = ChatRole.User, content = text),
            )
        }
        val promptMessages = uiState.value.messages

        viewModelScope.launch {
            if (uiState.value.isLoadingModel) {
                appendAssistant("The model is still loading. Please wait until the status changes to Ready.")
                return@launch
            }
            if (!backend.isAvailable) {
                appendAssistant(
                    backend.lastFailureReason
                        ?: "MLC runtime is not packaged yet. Run `mlc_llm package` and resync Gradle.",
                )
                return@launch
            }

            _uiState.update {
                it.copy(
                    isGenerating = true,
                    statusText = "Generating...",
                    messages = it.messages + ChatMessage(role = ChatRole.Assistant, content = ""),
                )
            }
            runCatching {
                backend.generate(promptMessages) { token ->
                    // Keep the callback wired for rtime that stream tokens.
                    _uiState.update { current ->
                        val assistantDraft = current.messages.lastOrNull()
                        if (assistantDraft?.role == ChatRole.Assistant) {
                            current.copy(
                                messages = current.messages.dropLast(1) + assistantDraft.copy(
                                    content = assistantDraft.content + token,
                                ),
                            )
                        } else {
                            current
                        }
                    }
                }
            }.onSuccess { reply ->
                val streamedReply = uiState.value.messages.lastOrNull()
                    ?.takeIf { it.role == ChatRole.Assistant }
                    ?.content
                    .orEmpty()
                val finalReply = reply.ifBlank {
                    streamedReply.ifBlank { "No response was returned." }
                }
                _uiState.update {
                    val withoutDraft = if (it.messages.lastOrNull()?.role == ChatRole.Assistant) {
                        it.messages.dropLast(1)
                    } else {
                        it.messages
                    }
                    it.copy(messages = withoutDraft + ChatMessage(role = ChatRole.Assistant, content = finalReply))
                }
                _uiState.update { it.copy(isGenerating = false, statusText = "Ready") }
            }.onFailure { error ->
                _uiState.update {
                    val withoutDraft = if (it.messages.lastOrNull()?.role == ChatRole.Assistant) {
                        it.messages.dropLast(1)
                    } else {
                        it.messages
                    }
                    it.copy(
                        messages = withoutDraft + ChatMessage(
                            role = ChatRole.Assistant,
                            content = "Error: ${error.message ?: error.toString()}",
                        ),
                    )
                }
                _uiState.update { it.copy(isGenerating = false, statusText = "Generation failed") }
            }
        }
    }

    private fun appendAssistant(text: String) {
        _uiState.update {
            it.copy(messages = it.messages + ChatMessage(role = ChatRole.Assistant, content = text))
        }
    }

    private fun buildPrompt(messages: List<ChatMessage>): String {
        return buildString {
            for (message in messages) {
                when (message.role) {
                    ChatRole.System -> appendLine("System: ${message.content}")
                    ChatRole.User -> appendLine("User: ${message.content}")
                    ChatRole.Assistant -> appendLine("Assistant: ${message.content}")
                }
            }
            append("Assistant:")
        }
    }
}
