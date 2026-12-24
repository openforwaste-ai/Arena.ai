package ai.arena.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.arena.app.model.ArenaModel
import ai.arena.app.ui.components.MarkdownText
import ai.arena.app.ui.components.ModelPicker
import ai.arena.app.ui.components.ErrorBanner
import ai.arena.app.viewmodel.ArenaViewModel

@Composable
fun CompareScreen(viewModel: ArenaViewModel) {
    val models by viewModel.models.collectAsStateWithLifecycle()
    val battleA by viewModel.battleA.collectAsStateWithLifecycle()
    val battleB by viewModel.battleB.collectAsStateWithLifecycle()
    val modelA by viewModel.battleModelA.collectAsStateWithLifecycle()
    val modelB by viewModel.battleModelB.collectAsStateWithLifecycle()
    val streaming by viewModel.battleStreaming.collectAsStateWithLifecycle()
    val error by viewModel.battleError.collectAsStateWithLifecycle()
    var prompt by rememberSaveable { mutableStateOf("") }
    var leftModel by rememberSaveable { mutableStateOf("claude-opus-5-6") }
    var rightModel by rememberSaveable { mutableStateOf("gpt-6-3-astra") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Model battle", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            androidx.compose.material3.Icon(
                Icons.Rounded.CompareArrows,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            "Send the same prompt to two models and compare the answers side by side.",
            modifier = Modifier.padding(vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("What would you like to compare?") },
            maxLines = 4,
        )
        Row(modifier = Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModelPicker(
                models = models,
                selectedId = leftModel,
                onSelect = { leftModel = it },
                modifier = Modifier.weight(1f),
                label = "Left model",
            )
            ModelPicker(
                models = models,
                selectedId = rightModel,
                onSelect = { rightModel = it },
                modifier = Modifier.weight(1f),
                label = "Right model",
            )
        }
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            FilledButton(
                onClick = { viewModel.startBattle(prompt, leftModel, rightModel) },
                enabled = prompt.isNotBlank() && !streaming,
            ) { Text(if (streaming) "Battle running…" else "Start battle") }
            TextButton(onClick = viewModel::stopBattle, enabled = streaming) { Text("Stop") }
        }
        error?.let { ErrorBanner(it, Modifier.padding(vertical = 8.dp)) }
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BattleCard(
                model = models.firstOrNull { it.id == modelA } ?: ArenaModel(modelA, modelA, "Arena"),
                text = battleA,
                streaming = streaming,
                modifier = Modifier.weight(1f),
            )
            BattleCard(
                model = models.firstOrNull { it.id == modelB } ?: ArenaModel(modelB, modelB, "Arena"),
                text = battleB,
                streaming = streaming,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BattleCard(
    model: ArenaModel,
    text: String,
    streaming: Boolean,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxHeight(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp).fillMaxHeight()) {
            Text(model.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(model.provider, style = MaterialTheme.typography.labelSmall)
            if (streaming && text.isEmpty()) {
                LinearProgressIndicator(modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth())
            }
            LazyColumn(modifier = Modifier.weight(1f).padding(top = 8.dp)) {
                item { MarkdownText(if (text.isEmpty()) "Run a battle to see both responses." else text) }
            }
        }
    }
}
