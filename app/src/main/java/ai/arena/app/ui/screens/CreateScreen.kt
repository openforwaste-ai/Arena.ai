package ai.arena.app.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import ai.arena.app.model.GeneratedImage
import ai.arena.app.model.ProjectType
import ai.arena.app.ui.components.CodeBlock
import ai.arena.app.ui.components.ErrorBanner
import ai.arena.app.ui.components.ModelPicker
import ai.arena.app.viewmodel.ArenaViewModel

@Composable
fun CreateScreen(viewModel: ArenaViewModel) {
    val models by viewModel.models.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val projectCode by viewModel.projectCode.collectAsStateWithLifecycle()
    val projectName by viewModel.projectName.collectAsStateWithLifecycle()
    val generating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val projectError by viewModel.projectError.collectAsStateWithLifecycle()
    val image by viewModel.generatedImage.collectAsStateWithLifecycle()
    val imageError by viewModel.imageError.collectAsStateWithLifecycle()
    val generatingImage by viewModel.isGeneratingImage.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }
    var buildPrompt by rememberSaveable { mutableStateOf("") }
    var imagePrompt by rememberSaveable { mutableStateOf("") }
    var projectType by remember { mutableStateOf(ProjectType.ANDROID) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Create", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Build a starting project or generate an image with AI.",
            modifier = Modifier.padding(vertical = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Build") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Image") })
        }
        if (tab == 0) {
            BuildTab(
                viewModel = viewModel,
                models = models,
                selectedModel = selectedModel,
                prompt = buildPrompt,
                onPromptChange = { buildPrompt = it },
                projectType = projectType,
                onProjectTypeChange = { projectType = it },
                code = projectCode,
                name = projectName,
                generating = generating,
                error = projectError,
            )
        } else {
            ImageTab(
                viewModel = viewModel,
                models = models,
                imageModel = settings.imageModel,
                prompt = imagePrompt,
                onPromptChange = { imagePrompt = it },
                image = image,
                generating = generatingImage,
                error = imageError,
                live = settings.apiKey.isNotBlank(),
            )
        }
    }
}

@Composable
private fun BuildTab(
    viewModel: ArenaViewModel,
    models: List<ai.arena.app.model.ArenaModel>,
    selectedModel: String,
    prompt: String,
    onPromptChange: (String) -> Unit,
    projectType: ProjectType,
    onProjectTypeChange: (ProjectType) -> Unit,
    code: String,
    name: String,
    generating: Boolean,
    error: String?,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(top = 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProjectType.values().forEach { type ->
                FilterChip(
                    selected = projectType == type,
                    onClick = { onProjectTypeChange(type) },
                    label = { Text(type.label) },
                )
            }
        }
        OutlinedTextField(
            value = prompt,
            onValueChange = onPromptChange,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            placeholder = { Text("Describe the app or website you want…") },
            minLines = 3,
            maxLines = 6,
        )
        ModelPicker(
            models = models,
            selectedId = selectedModel,
            onSelect = viewModel::setSelectedModel,
            modifier = Modifier.fillMaxWidth(),
            label = "Builder model",
        )
        FilledButton(
            onClick = { viewModel.generateProject(prompt, projectType) },
            enabled = prompt.isNotBlank() && !generating,
            modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth(),
        ) { Text(if (generating) "Generating…" else "Generate project") }
        if (generating) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        error?.let { ErrorBanner(it, Modifier.padding(vertical = 8.dp)) }
        if (code.isNotBlank()) {
            Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp))
            CodeBlock(code)
            Row(modifier = Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { clipboard.setText(AnnotatedString(code)) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                    Text("Copy", modifier = Modifier.padding(start = 6.dp))
                }
                FilledTonalButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, code)
                            putExtra(Intent.EXTRA_SUBJECT, name)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share project"))
                    },
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Text("Share", modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun ImageTab(
    viewModel: ArenaViewModel,
    models: List<ai.arena.app.model.ArenaModel>,
    imageModel: String,
    prompt: String,
    onPromptChange: (String) -> Unit,
    image: GeneratedImage?,
    generating: Boolean,
    error: String?,
    live: Boolean,
) {
    val imageModels = models.filter { it.canImage }.ifEmpty { models }
    Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(top = 12.dp)) {
        OutlinedTextField(
            value = prompt,
            onValueChange = onPromptChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("A calm mountain landscape at sunrise…") },
            minLines = 3,
            maxLines = 5,
        )
        ModelPicker(
            models = imageModels,
            selectedId = imageModel,
            onSelect = viewModel::setImageModel,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            label = "Image model",
        )
        Text(
            if (live) "Uses the Arena images endpoint when available." else "Demo preview — add an API key for generated images.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilledButton(
            onClick = { viewModel.generateImage(prompt) },
            enabled = prompt.isNotBlank() && !generating,
            modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth(),
        ) { Text(if (generating) "Generating…" else "Generate image") }
        if (generating) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        error?.let { ErrorBanner(it, Modifier.padding(vertical = 8.dp)) }
        image?.let { GeneratedImageView(it, Modifier.padding(top = 12.dp).fillMaxWidth().aspectRatio(1f)) }
    }
}

@Composable
private fun GeneratedImageView(image: GeneratedImage, modifier: Modifier = Modifier) {
    val bytes = image.bytes
    val remoteUrl = image.url
    val demoColors = image.demoColors
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        when {
            bytes != null -> {
                val bitmap = remember(bytes) {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = image.prompt,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            remoteUrl != null -> AsyncImage(
                model = remoteUrl,
                contentDescription = image.prompt,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            demoColors != null -> Canvas(modifier = Modifier.fillMaxSize()) {
                val colors = demoColors
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(colors.first), Color(colors.second)),
                    ),
                )
            }
        }
    }
}
