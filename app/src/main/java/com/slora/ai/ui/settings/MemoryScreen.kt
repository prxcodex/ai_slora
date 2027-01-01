package com.slora.ai.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.slora.ai.data.AppContainer
import com.slora.ai.data.db.MemoryEntity
import com.slora.ai.ui.vmFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: SettingsViewModel = viewModel(factory = vmFactory { SettingsViewModel(container) })
    val memories by vm.memories.collectAsStateWithLifecycle()
    var newText by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<MemoryEntity?>(null) }
    var editText by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Memory") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Notes SLORA keeps on this device. Add one here, or type \"remember ...\" in chat. " +
                    "Memory is used only when it is turned on in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = newText,
                onValueChange = { newText = it },
                label = { Text("New note") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    vm.addMemory(newText)
                    newText = ""
                },
                enabled = newText.isNotBlank(),
            ) { Text("Save note") }

            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(memories, key = { it.id }) { m ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(m.text, style = MaterialTheme.typography.bodyLarge)
                        Row {
                            TextButton(onClick = {
                                editing = m
                                editText = m.text
                            }) { Text("Edit") }
                            TextButton(onClick = { vm.deleteMemory(m.id) }) { Text("Delete") }
                        }
                    }
                }
            }
            if (memories.isNotEmpty()) {
                OutlinedButton(onClick = { vm.clearMemories() }) { Text("Clear all memory") }
            }
        }
    }

    editing?.let { m ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Edit note") },
            text = { OutlinedTextField(value = editText, onValueChange = { editText = it }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateMemory(m.id, editText)
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }
}
