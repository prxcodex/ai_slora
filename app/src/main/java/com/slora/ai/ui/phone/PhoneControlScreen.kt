package com.slora.ai.ui.phone

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.slora.ai.data.AppContainer
import com.slora.ai.ui.vmFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneControlScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: PhoneControlViewModel = viewModel(factory = vmFactory { PhoneControlViewModel(container) })
    val context = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val auto by vm.automation.collectAsStateWithLifecycle()
    val connected by vm.serviceConnected.collectAsStateWithLifecycle()
    var command by remember { mutableStateOf("") }
    var confirmOff by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshServiceState() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Phone control") },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Optional. Off by default.",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "When on, SLORA can open apps, go Home or Back, scroll, and tap visible items, but only for tasks you type here. " +
                            "It never reads or types passwords, PINs, one-time codes, banking or payment details. " +
                            "It never grants permissions, uninstalls apps, deletes files, or sends messages without your confirmation.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Phone control on", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = s.phoneControlEnabled,
                    onCheckedChange = { on ->
                        if (on) {
                            vm.setEnabled(true)
                            if (!connected) openAccessibilitySettings(context)
                        } else {
                            confirmOff = true
                        }
                    },
                )
            }

            Text(
                if (connected) "Accessibility service: connected." else "Accessibility service: not enabled.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(onClick = { openAccessibilitySettings(context) }) {
                Text("Open Accessibility settings")
            }
            Text(
                "To enable: Settings > Accessibility > Installed apps > SLORA Phone Control. " +
                    "Android requires you to turn it on yourself. SLORA cannot do it for you.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("Task", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                label = { Text("e.g. open Calendar  or  scroll down") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3,
            )
            Text(
                "Commands: open <app>, click <visible text>, scroll up, scroll down, back, home. " +
                    "Join steps with \"then\", for example: open Settings then scroll down.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { vm.run(command) },
                enabled = s.phoneControlEnabled && !auto.running && command.isNotBlank(),
            ) { Text("Run task") }

            Button(
                onClick = { vm.emergencyStop() },
                enabled = auto.running,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) { Text("EMERGENCY STOP") }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(auto.status, style = MaterialTheme.typography.bodyMedium)
                    if (auto.running && auto.total > 0) {
                        Text("Step ${auto.step} of ${auto.total}", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Text("Limits", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text("Max steps per task", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(5, 10, 20, 50).forEach { n ->
                    FilterChip(
                        selected = s.maxActionsPerTask == n,
                        onClick = { vm.setLimits(maxActions = n) },
                        label = { Text("$n") },
                    )
                }
            }
            Text("Seconds per action", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(5, 10, 20, 60).forEach { n ->
                    FilterChip(
                        selected = s.actionTimeoutSeconds == n,
                        onClick = { vm.setLimits(actionTimeoutSeconds = n) },
                        label = { Text("${n}s") },
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Confirm sensitive taps", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = s.confirmSensitive,
                    onCheckedChange = { vm.setLimits(confirmSensitive = it) },
                )
            }
        }
    }

    auto.pendingConfirmation?.let { question ->
        AlertDialog(
            onDismissRequest = { vm.answerConfirmation(false) },
            title = { Text("Confirm action") },
            text = { Text(question) },
            confirmButton = { TextButton(onClick = { vm.answerConfirmation(true) }) { Text("Allow once") } },
            dismissButton = { TextButton(onClick = { vm.answerConfirmation(false) }) { Text("Cancel") } },
        )
    }

    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text("Turn off phone control?") },
            text = { Text("Any running task will be stopped.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.emergencyStop()
                    vm.setEnabled(false)
                    confirmOff = false
                }) { Text("Turn off") }
            },
            dismissButton = { TextButton(onClick = { confirmOff = false }) { Text("Keep on") } },
        )
    }
}

private fun openAccessibilitySettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
