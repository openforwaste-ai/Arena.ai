package ai.arena.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ai.arena.app.model.ArenaModel

@Composable
fun ModelPicker(
    models: List<ArenaModel>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Model",
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = models.firstOrNull { it.id == selectedId }
    OutlinedButton(onClick = { expanded = true }, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall)
                Text(
                    selected?.name ?: selectedId,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Icon(Icons.Rounded.ExpandMore, contentDescription = null)
        }
    }
    if (expanded) {
        Dialog(onDismissRequest = { expanded = false }) {
            Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(label, style = MaterialTheme.typography.titleLarge)
                    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                        items(models, key = { it.id }) { model ->
                            TextButton(
                                onClick = {
                                    onSelect(model.id)
                                    expanded = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(model.name, style = MaterialTheme.typography.bodyLarge)
                                        Text(model.provider, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (model.id == selectedId) Text("✓")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CodeBlock(code: String, modifier: Modifier = Modifier) {
    val clipboard = LocalClipboardManager.current
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("CODE", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { clipboard.setText(AnnotatedString(code)) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code")
                }
            }
            Text(
                code,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private sealed interface MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock
    data class Heading(val text: String, val level: Int) : MarkdownBlock
    data class Bullet(val text: String) : MarkdownBlock
    data class Code(val text: String) : MarkdownBlock
}

@Composable
fun MarkdownText(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    val blocks = remember(text) { parseMarkdown(text) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> Text(
                    inlineMarkdown(block.text, color),
                    style = if (block.level <= 2) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    color = color,
                )
                is MarkdownBlock.Paragraph -> Text(
                    inlineMarkdown(block.text, color),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * 1.25f),
                    color = color,
                )
                is MarkdownBlock.Bullet -> Row {
                    Text("•  ", color = color)
                    Text(
                        inlineMarkdown(block.text, color),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = color,
                    )
                }
                is MarkdownBlock.Code -> CodeBlock(block.text)
            }
        }
    }
}

@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Text(
            message,
            modifier = Modifier.padding(12.dp),
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
fun ArenaMark(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.size(40.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("A", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

private fun parseMarkdown(text: String): List<MarkdownBlock> {
    val lines = text.lines()
    val result = mutableListOf<MarkdownBlock>()
    var index = 0
    while (index < lines.size) {
        val line = lines[index]
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            val code = mutableListOf<String>()
            index++
            while (index < lines.size && !lines[index].trim().startsWith("```")) {
                code += lines[index]
                index++
            }
            result += MarkdownBlock.Code(code.joinToString("\n"))
            index++
            continue
        }
        when {
            trimmed.isEmpty() -> Unit
            trimmed.startsWith("#") -> {
                val level = trimmed.takeWhile { it == '#' }.length
                result += MarkdownBlock.Heading(trimmed.removePrefix("#".repeat(level)).trim(), level)
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") ->
                result += MarkdownBlock.Bullet(trimmed.substring(2))
            else -> result += MarkdownBlock.Paragraph(trimmed)
        }
        index++
    }
    return result
}

private fun inlineMarkdown(text: String, color: Color): AnnotatedString {
    val builder = AnnotatedString.Builder()
    val regex = Regex("(\\*\\*.*?\\*\\*|`.*?`)")
    var last = 0
    regex.findAll(text).forEach { match ->
        builder.append(text.substring(last, match.range.first))
        val token = match.value
        if (token.startsWith("**")) {
            builder.pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = color))
            builder.append(token.removeSurrounding("**"))
            builder.pop()
        } else {
            builder.pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = color))
            builder.append(token.removeSurrounding("`"))
            builder.pop()
        }
        last = match.range.last + 1
    }
    builder.append(text.substring(last))
    return builder.toAnnotatedString()
}
