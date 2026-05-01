package ai.mlc.mlcchat

import ai.mlc.mlcllm.JSONFFIEngine
import ai.mlc.mlcllm.Chat
import ai.mlc.mlcllm.EngineState
import ai.mlc.mlcllm.OpenAIProtocol.ChatCompletionMessage
import ai.mlc.mlcllm.OpenAIProtocol.ChatCompletionRole
import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.concurrent.thread

sealed class BackendResult {
    data class Ready(val stats: String?) : BackendResult()
    data class Failed(val reason: String) : BackendResult()
}

class ReflectiveMlcChatBackend {
    private var engine: JSONFFIEngine? = null
    private var chat: Chat? = null
    private var lastError: String? = null
    private var backgroundStarted = false

    val isAvailable: Boolean
        get() = engine != null

    val lastFailureReason: String?
        get() = lastError

    private val TAG = "MLCChatBackend"

    suspend fun initialize(context: Context, model: ModelSpec, onProgress: (String) -> Unit): BackendResult {
        return withContext(Dispatchers.Default) {
            try {
                // Cleanup any old failed copies to save space and avoid path confusion
                val oldDir = File(context.filesDir, "mlc-models")
                if (oldDir.exists()) {
                    Log.d(TAG, "Cleaning up old model directory...")
                    oldDir.deleteRecursively()
                }

                Log.d(TAG, "Initializing JSONFFIEngine...")
                val loadedEngine = JSONFFIEngine()
                
                Log.d(TAG, "Initializing background engine...")
                loadedEngine.initBackgroundEngine { progress ->
                    Log.d(TAG, "Engine progress: $progress")
                    onProgress(progress)
                }
                
                startBackgroundWorkers(loadedEngine)
                
                // Use assets:// protocol. This works because noCompress is set in build.gradle.kts
                val modelPath = "assets://${model.modelId}"
                val config = """
                    {
                        "model": "$modelPath",
                        "model_lib": "system://${model.modelLib ?: error("Missing model_lib in packaged config.")}",
                        "mode": "interactive"
                    }
                """.trimIndent()
                
                Log.d(TAG, "Reloading engine with config: $config")
                onProgress("Loading ${model.modelId}...")
                
                loadedEngine.reload(config)
                
                Log.d(TAG, "Engine reloaded successfully")
                engine = loadedEngine
                chat = Chat(loadedEngine, EngineState())
                lastError = null
                onProgress("Loaded ${model.modelId}")
                BackendResult.Ready(runtimeStatsText())
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to initialize MLC backend", t)
                engine = null
                chat = null
                lastError = t.message ?: t.toString()
                BackendResult.Failed(lastError ?: "Unknown MLC runtime error")
            }
        }
    }

    suspend fun generate(messages: List<ChatMessage>, onToken: (String) -> Unit): String {
        return withContext(Dispatchers.Default) {
            val loadedChat = chat ?: error("MLC runtime is not available.")
            val requestMessages = messages.map {
                ChatCompletionMessage(
                    role = when (it.role) {
                        ChatRole.System -> ChatCompletionRole.system
                        ChatRole.User -> ChatCompletionRole.user
                        ChatRole.Assistant -> ChatCompletionRole.assistant
                    },
                    content = it.content,
                )
            }

            val channel = loadedChat.completions.create(
                messages = requestMessages,
                model = null,
                stream = true,
            )

            val builder = StringBuilder()
            val iterator = channel.iterator()
            while (iterator.hasNext()) {
                val response = iterator.next()
                val delta = response.choices.firstOrNull()?.delta?.content?.asText().orEmpty()
                if (delta.isNotBlank()) {
                    builder.append(delta)
                    onToken(delta)
                }
            }
            builder.toString()
        }
    }

    fun runtimeStatsText(): String? = null

    private fun startBackgroundWorkers(loadedEngine: JSONFFIEngine) {
        if (backgroundStarted) return
        backgroundStarted = true

        Log.d(TAG, "Starting background loops...")
        thread(name = "mlc-background-loop", isDaemon = true) {
            try {
                Log.d(TAG, "Background loop started")
                loadedEngine.runBackgroundLoop()
                Log.d(TAG, "Background loop exited normally")
            } catch (t: Throwable) {
                Log.e(TAG, "Background loop error", t)
            }
        }

        thread(name = "mlc-background-stream-loop", isDaemon = true) {
            try {
                Log.d(TAG, "Background stream loop started")
                loadedEngine.runBackgroundStreamBackLoop()
                Log.d(TAG, "Background stream loop exited normally")
            } catch (t: Throwable) {
                Log.e(TAG, "Background stream loop error", t)
            }
        }
    }
}
