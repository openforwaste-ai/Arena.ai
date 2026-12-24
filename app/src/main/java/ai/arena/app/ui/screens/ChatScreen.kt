package ai.arena.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.arena.app.model.ChatMessage
import ai.arena.app.model.Role
import ai.arena.app.ui.components.ArenaMark
import ai.arena.app.ui.components.ErrorBanner
import ai.arena.app.ui.components.MarkdownText
import ai.arena.app.ui.components.ModelPicker
import ai.arena.app.viewmodel.ArenaViewModel

@Composable
fun ChatScreen(
    viewModel: ArenaViewModel,
    onOpenSettings: () -> Unit,
    onOpenCompare: () -> Unit,
    onOpenExplore: () -> Unit,
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val streaming by viewModel.isStreaming.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val activeId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val visibleMessages = messages.filter { it.role != Role.System }
    val activeConversation = conversations.firstOrNull { it.id == activeId }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArenaMark()
            Column(modifier = Modifier.padding(horizontal = 10.dp).weight(1f)) {
                Text("Arena AI", style = MaterialTheme.typography.titleLarge)
                Text(
                    activeConversation?.title ?: "New chat",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = viewModel::newConversation) {
                Icon(Icons.Rounded.Add, contentDescription = "New chat")
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings")
            }
        }

        error?.let { ErrorBanner(it, Modifier.padding(bottom = 8.dp)) }

        if (visibleMessages.isEmpty()) {
            WelcomeContent(
                onOpenCompare = onOpenCompare,
                onOpenExplore = onOpenExplore,
                onPrompt = { input = it },
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(visibleMessages, key = { it.id }) { message ->
                    MessageBubble(message)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModelPicker(
                models = models,
                selectedId = selectedModel,
                onSelect = viewModel::setSelectedModel,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (settings.apiKey.isBlank()) "Demo" else "Live",
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Message Arena AI…") },
                maxLines = 5,
            )
            IconButton(
                onClick = {
                    if (streaming) {
                        viewModel.stopStreaming()
                    } else if (input.isNotBlank()) {
                        viewModel.sendMessage(input)
                        input = ""
                    }
                },
                modifier = Modifier.padding(start = 8.dp).size(52.dp),
            ) {
                Icon(
                    if (streaming) Icons.Rounded.Stop else Icons.Rounded.Send,
                    contentDescription = if (streaming) "Stop response" else "Send message",
                )
            }
        }
    }
}

@Composable
private fun WelcomeContent(
    onOpenCompare: () -> Unit,
    onOpenExplore: () -> Unit,
    onPrompt: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ArenaMark(Modifier.size(64.dp))
        Text(
            "One app, every AI",
            modifier = Modifier.padding(top = 16.dp),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            "Chat, build, create and compare — all in one native app.",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(modifier = Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = onOpenCompare) { Text("Compare models") }
            FilledTonalButton(onClick = onOpenExplore) { Text("Explore agents") }
        }
        Text(
            "Try a prompt",
            modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
            style = MaterialTheme.typography.labelLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onPrompt("Help me build an Android app") }) {
                Text("Build an app")
            }
            TextButton(onClick = { onPrompt("Explain a complex topic simply") }) {
                Text("Explain something")
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == Role.User
    Card(
        modifier = Modifier.fillMaxWidth(if (isUser) 0.88f else 1f),
        colors = CardDefaults.cardColors(
            containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (!isUser) {
                Text(
                    message.model ?: "Arena",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isUser) {
                Text(message.content, style = MaterialTheme.typography.bodyLarge)
            } else {
                MarkdownText(message.content)
            }
            if (message.isStreaming) {
                LinearProgressIndicator(modifier = Modifier.padding(top = 10.dp).fillMaxWidth())
            }
            if (message.isError) {
                Text(
                    "Something went wrong. Check Settings and try again.",
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
