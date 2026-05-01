package ai.mlc.mlcchat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val viewModel: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MlcChatApp(viewModel)
        }
    }
}

@Composable
private fun MlcChatApp(viewModel: ChatViewModel) {
    MaterialTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0E1116)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF12141A),
                                Color(0xFF0E1116),
                                Color(0xFF090B0F),
                            ),
                        ),
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                ) {
                    Header(statusText = uiState.statusText, runtimeStats = uiState.runtimeStats)
                    Spacer(modifier = Modifier.height(12.dp))
                    ModelStrip(
                        models = uiState.models,
                        selectedModelId = uiState.selectedModelId,
                        onSelectModel = viewModel::selectModel,
                        onLoadModel = viewModel::loadModel,
                        isLoading = uiState.isLoadingModel,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    ChatCard(
                        messages = uiState.messages,
                        input = uiState.input,
                        isGenerating = uiState.isGenerating,
                        isLoadingModel = uiState.isLoadingModel,
                        onInputChange = viewModel::updateInput,
                        onSend = viewModel::sendMessage,
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(statusText: String, runtimeStats: String?) {
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = Color(0xFF161A22)),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF2B6CFF)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.size(12.dp))
                Column {
                    Text(
                        text = "MLCChat Lite",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Offline LLM on Android",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFB4BBC7),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = statusText,
                color = Color(0xFFE1E7F0),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!runtimeStats.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                AssistChip(
                    onClick = {},
                    label = { Text(runtimeStats, maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun ModelStrip(
    models: List<ModelSpec>,
    selectedModelId: String?,
    onSelectModel: (String) -> Unit,
    onLoadModel: () -> Unit,
    isLoading: Boolean,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF12161D)),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Models",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(models) { model ->
                    FilterChip(
                        selected = model.modelId == selectedModelId,
                        onClick = { onSelectModel(model.modelId) },
                        label = { Text(model.modelId, maxLines = 1) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onLoadModel,
                enabled = selectedModelId != null && !isLoading,
            ) {
                Text(if (isLoading) "Loading..." else "Load model")
            }
        }
    }
}

@Composable
private fun ChatCard(
    messages: List<ChatMessage>,
    input: String,
    isGenerating: Boolean,
    isLoadingModel: Boolean,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF12161D)),
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                messages.drop(1).forEach { message ->
                    MessageBubble(message)
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Ask something...") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(20.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        isLoadingModel -> "Loading model..."
                        isGenerating -> "Thinking..."
                        else -> "Local and private"
                    },
                    color = Color(0xFF9AA4B2),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onSend, enabled = !isGenerating && !isLoadingModel) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = "Send",
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == ChatRole.User
    val background = if (isUser) Color(0xFF2B6CFF) else Color(0xFF1A1F28)
    val alignment = if (isUser) Alignment.End else Alignment.Start
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = alignment) {
        Card(
            colors = CardDefaults.cardColors(containerColor = background),
            shape = RoundedCornerShape(20.dp),
        ) {
            Text(
                text = message.content,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}
