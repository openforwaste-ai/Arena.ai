package ai.arena.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ai.arena.app.model.AgentCatalog
import ai.arena.app.model.LeaderboardCatalog
import ai.arena.app.ui.components.ArenaMark
import ai.arena.app.viewmodel.ArenaViewModel

@Composable
fun ExploreScreen(viewModel: ArenaViewModel, onOpenChat: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Explore", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Purpose-built agents and a model leaderboard.",
            modifier = Modifier.padding(vertical = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Agents") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Leaderboard") })
        }
        if (tab == 0) {
            LazyColumn(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(AgentCatalog.list, key = { it.id }) { agent ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ArenaMark(Modifier.padding(end = 10.dp))
                                Column {
                                    Text(agent.name, style = MaterialTheme.typography.titleMedium)
                                    Text(agent.category, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(
                                agent.description,
                                modifier = Modifier.padding(vertical = 10.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            FilledTonalButton(
                                onClick = {
                                    viewModel.startAgent(agent)
                                    onOpenChat()
                                },
                            ) { Text("Start agent chat") }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text(
                        "Preview rankings · Arena provides live rankings through its service.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(LeaderboardCatalog.list, key = { it.rank }) { entry ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("#${entry.rank}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(end = 14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.model, style = MaterialTheme.typography.titleMedium)
                                Text("${entry.provider} · ${entry.category}", style = MaterialTheme.typography.bodySmall)
                                Text(entry.note, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
