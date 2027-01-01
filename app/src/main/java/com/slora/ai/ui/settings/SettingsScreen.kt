package com.slora.ai.ui.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.slora.ai.data.AppContainer
import com.slora.ai.data.SettingsKeys
import com.slora.ai.domain.ThemeMode
import com.slora.ai.network.GeminiModels
import com.slora.ai.ui.vmFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenPhone: () -> Unit,
) {
    val vm: SettingsViewModel = viewModel(factory = vmFactory { SettingsViewModel(container) })
    val context = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val hasKey by vm.hasKey.collectAsStateWithLifecycle()
    val keyMessage by vm.keyMessage.collectAsStateWithLifecycle()

    var keyText by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmClearMemory by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.set(SettingsKeys.WAKE_WORD, granted)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionTitle("Gemini API key")
            Text(
                if (hasKey) "A key is saved on this device." else "No key saved. Chat needs a Gemini API key.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = keyText,
                onValueChange = { keyText = it },
                label = { Text("Paste Gemini API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        vm.saveKey(keyText)
                        keyText = ""
                    },
                    enabled = keyText.isNotBlank(),
                ) { Text("Save key") }
                if (hasKey) OutlinedButton(onClick = { vm.removeKey() }) { Text("Remove") }
            }
            keyMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Text(
                "Stored encrypted with an Android Keystore key. Never included in backups or the APK.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionTitle("Model")
            Text("Text chat: ${GeminiModels.TEXT_MODEL}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Voice Live uses ${GeminiModels.LIVE_MODEL} when available for your key.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionTitle("Request timeout")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(60 to "1 min", 300 to "5 min", 900 to "15 min", 3600 to "1 hr").forEach { (secs, label) ->
                    FilterChip(
                        selected = s.timeoutSeconds == secs,
                        onClick = { vm.set(SettingsKeys.TIMEOUT, secs) },
                        label = { Text(label) },
                    )
                }
            }

            SectionTitle("Appearance")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = s.themeMode == mode,
                        onClick = { vm.set(SettingsKeys.THEME, mode.name) },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
            ToggleRow("AMOLED black", "Pure black backgrounds for OLED screens in dark theme.", s.amoled) {
                vm.set(SettingsKeys.AMOLED, it)
            }

            SectionTitle("Behavior")
            ToggleRow("Greet me", "Show a time-based greeting in new chats.", s.greetingEnabled) {
                vm.set(SettingsKeys.GREETING, it)
            }
            ToggleRow(
                "Wake phrase \"Hey SLORA\"",
                "Foreground only. Listens while the chat screen is open, never in the background.",
                s.wakeWordEnabled,
            ) { on ->
                if (on && !hasMic(context)) {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } else {
                    vm.set(SettingsKeys.WAKE_WORD, on)
                }
            }
            ToggleRow("Memory", "Let SLORA use notes you save with \"remember ...\".", s.memoryEnabled) {
                vm.set(SettingsKeys.MEMORY, it)
            }
            TextButton(onClick = onOpenMemory) { Text("Manage memory") }
            TextButton(onClick = onOpenPhone) { Text("Phone control (optional, off by default)") }

            SectionTitle("Privacy")
            Text(
                "Chats are stored on this device. Text you send is processed by Google Gemini. " +
                    "Attachments are read into memory for one message and are not saved. " +
                    "Nothing is uploaded in the background.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = { confirmClear = true }) { Text("Delete all chat history") }
            OutlinedButton(onClick = { confirmClearMemory = true }) { Text("Delete all memory") }
            Spacer(Modifier.padding(8.dp))
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Delete all chats?") },
            text = { Text("This removes every conversation from this device. It cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearHistory()
                    confirmClear = false
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
    if (confirmClearMemory) {
        AlertDialog(
            onDismissRequest = { confirmClearMemory = false },
            title = { Text("Delete all memory?") },
            text = { Text("All saved notes will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearMemories()
                    confirmClearMemory = false
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmClearMemory = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun hasMic(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
