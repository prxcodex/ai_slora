package com.slora.ai.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slora.ai.data.db.ConversationEntity

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerContent(
    conversations: List<ConversationEntity>,
    query: String,
    currentId: Long?,
    onQuery: (String) -> Unit,
    onNew: () -> Unit,
    onOpen: (Long) -> Unit,
    onLongPress: (ConversationEntity) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenPhone: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxHeight()
            .width(300.dp)
            .padding(12.dp),
    ) {
        Text(
            "SLORA",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp),
        )
        Button(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("New chat") }
        Text(
            "Long-press a chat to rename or delete it.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            placeholder = { Text("Search chats") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        LazyColumn(Modifier.weight(1f)) {
            items(conversations, key = { it.id }) { c ->
                val selected = c.id == currentId
                Text(
                    text = c.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(onClick = { onOpen(c.id) }, onLongClick = { onLongPress(c) })
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onOpenCustomize) { Text("Customize") }
            TextButton(onClick = onOpenPhone) { Text("Phone") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onOpenMemory) { Text("Memory") }
            TextButton(onClick = onOpenSettings) { Text("Settings") }
        }
    }
}
