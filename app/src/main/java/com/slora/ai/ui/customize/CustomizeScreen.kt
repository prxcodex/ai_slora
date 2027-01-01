package com.slora.ai.ui.customize

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.slora.ai.data.AppContainer
import com.slora.ai.data.SettingsKeys
import com.slora.ai.domain.Lang
import com.slora.ai.domain.Personality
import com.slora.ai.domain.VoiceOption
import com.slora.ai.domain.Voices
import com.slora.ai.ui.components.AvatarView
import com.slora.ai.ui.settings.SettingsViewModel
import com.slora.ai.ui.theme.AccentPalette
import com.slora.ai.ui.vmFactory
import com.slora.ai.voice.VoiceOutput

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: SettingsViewModel = viewModel(factory = vmFactory { SettingsViewModel(container) })
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val preview = remember { VoiceOutput(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { preview.shutdown() } }

    var name by remember(s.assistantName) { mutableStateOf(s.assistantName) }
    var custom by remember(s.customInstructions) { mutableStateOf(s.customInstructions) }
    val accent = AccentPalette[s.accentIndex.coerceIn(0, AccentPalette.lastIndex)]

    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            // Keep a reference to the user's picked file rather than copying it into app storage.
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            vm.set(SettingsKeys.CUSTOM_AVATAR_URI, uri.toString())
            vm.set(SettingsKeys.AVATAR, 0)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Customize SLORA") },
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarView(s.avatarIndex, s.customAvatarUri, 64.dp, accent)
                Column(Modifier.padding(start = 14.dp)) {
                    Text(s.assistantName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        s.personality.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    vm.set(SettingsKeys.ASSISTANT_NAME, it.take(24))
                },
                label = { Text("Assistant name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Heading("Personality")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Personality.entries.take(3).forEach { p ->
                    FilterChip(
                        selected = s.personality == p,
                        onClick = { vm.set(SettingsKeys.PERSONALITY, p.name) },
                        label = { Text(p.label) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Personality.entries.drop(3).forEach { p ->
                    FilterChip(
                        selected = s.personality == p,
                        onClick = { vm.set(SettingsKeys.PERSONALITY, p.name) },
                        label = { Text(p.label) },
                    )
                }
            }
            if (s.personality == Personality.CUSTOM) {
                OutlinedTextField(
                    value = custom,
                    onValueChange = {
                        custom = it.take(1000)
                        vm.set(SettingsKeys.CUSTOM_INSTRUCTIONS, custom)
                    },
                    label = { Text("Your personality instructions") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Formal replies", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = s.formal, onCheckedChange = { vm.set(SettingsKeys.FORMAL, it) })
            }

            Heading("Accent color")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AccentPalette.forEachIndexed { i, color ->
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(color)
                            .clickable { vm.set(SettingsKeys.ACCENT, i) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (i == s.accentIndex) Text("✓", color = Color.White)
                    }
                }
            }

            Heading("Avatar")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                (0..3).forEach { i ->
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .clickable {
                                vm.set(SettingsKeys.AVATAR, i)
                                vm.set(SettingsKeys.CUSTOM_AVATAR_URI, "")
                            },
                    ) {
                        AvatarView(i, null, 56.dp, accent)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { pickAvatar.launch(arrayOf("image/*")) }) { Text("Upload my own image") }
                if (!s.customAvatarUri.isNullOrBlank()) {
                    TextButton(onClick = { vm.set(SettingsKeys.CUSTOM_AVATAR_URI, "") }) { Text("Use preset") }
                }
            }

            Heading("Voice")
            Text(
                "Voice choices apply to Live voice. Preview uses this phone's text-to-speech with a matching pitch.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Voices.all.forEach { v ->
                VoiceRow(
                    voice = v,
                    selected = s.voiceName == v.name,
                    onSelect = { vm.set(SettingsKeys.VOICE_NAME, v.name) },
                    onPreview = {
                        preview.speak(
                            text = "Hello, I'm ${s.assistantName}. This is how I sound.",
                            lang = Lang.fromSetting(s.voiceLanguage, java.util.Locale.getDefault().language),
                            pitch = if (v.female) 1.15f else 0.85f,
                        )
                    },
                )
            }

            Heading("Voice language")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("auto" to "Auto", "bn" to "Bengali", "hi" to "Hindi", "en" to "English").forEach { (code, label) ->
                    FilterChip(
                        selected = s.voiceLanguage == code,
                        onClick = { vm.set(SettingsKeys.VOICE_LANG, code) },
                        label = { Text(label) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun VoiceRow(voice: VoiceOption, selected: Boolean, onSelect: () -> Unit, onPreview: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Column(Modifier.weight(1f)) {
            Text(voice.label, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (voice.female) "Female voice" else "Male voice",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onPreview) { Text("Preview") }
    }
}
