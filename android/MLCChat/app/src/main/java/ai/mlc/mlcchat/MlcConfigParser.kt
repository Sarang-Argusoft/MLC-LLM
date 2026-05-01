package ai.mlc.mlcchat

import android.content.Context
import org.json.JSONObject

object MlcConfigParser {
    private val fallbackModels = listOf(
        ModelSpec(
            modelId = "Qwen3-0.6B-q0f16_1-MLC",
            model = "HF://mlc-ai/Qwen3-0.6B-q0f16-MLC",
            modelLib = "qwen3_q0f16_e709b04052d95e24b38d40e4259e1f14",
            estimatedVramBytes = 3_000_000_000,
        ),
    )

    fun loadModels(context: Context): List<ModelSpec> {
        return runCatching {
            context.assets.open("mlc-app-config.json").bufferedReader().use { reader ->
                val root = JSONObject(reader.readText())
                val modelList = root.optJSONArray("model_list") ?: return fallbackModels
                buildList {
                    for (index in 0 until modelList.length()) {
                        val entry = modelList.optJSONObject(index) ?: continue
                        val modelId = entry.optString("model_id").ifBlank {
                            deriveModelId(entry.optString("model"))
                        }
                        add(
                            ModelSpec(
                                modelId = modelId,
                                model = entry.optString("model_url")
                                    .ifBlank { entry.optString("model").ifBlank { null } },
                                modelLib = entry.optString("model_lib").ifBlank { null },
                                estimatedVramBytes = if (entry.has("estimated_vram_bytes")) {
                                    entry.optLong("estimated_vram_bytes")
                                } else {
                                    null
                                },
                            ),
                        )
                    }
                }.ifEmpty { fallbackModels }
            }
        }.getOrElse { fallbackModels }
    }

    private fun deriveModelId(model: String): String {
        if (model.isBlank()) return "default-model"
        return model.substringAfterLast('/').ifBlank { model }
    }
}
