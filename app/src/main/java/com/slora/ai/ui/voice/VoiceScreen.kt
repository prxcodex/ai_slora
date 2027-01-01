package com.slora.ai.ui.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.slora.ai.data.AppContainer
import com.slora.ai.ui.vmFactory
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceScreen(container: AppContainer, autostart: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: VoiceViewModel = viewModel(factory = vmFactory { VoiceViewModel(container, context.applicationContext) })
    val mode by vm.mode.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val heard by vm.heard.collectAsStateWithLifecycle()
    val reply by vm.reply.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    var pendingAfterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pendingAfterPermission
        pendingAfterPermission = null
        if (granted) action?.invoke()
    }
    fun withMic(action: () -> Unit) {
        if (hasMic(context)) {
            action()
        } else {
            pendingAfterPermission = action
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Opened from the wake phrase: start listening for the request straight away.
    LaunchedEffect(autostart) {
        if (autostart) {
            delay(400)
            withMic { vm.pressToTalkStart() }
        }
    }
    // Never keep the mic open in the background or after leaving this screen.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.stopAll() }
    DisposableEffect(Unit) { onDispose { vm.stopAll() } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Voice") },
                navigationIcon = {
                    IconButton(onClick = {
                        vm.stopAll()
                        onBack()
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == VoiceMode.PUSH_TO_TALK,
                    onClick = { vm.setMode(VoiceMode.PUSH_TO_TALK) },
                    label = { Text("Push to talk") },
                )
                FilterChip(
                    selected = mode == VoiceMode.LIVE,
                    onClick = { vm.setMode(VoiceMode.LIVE) },
                    label = { Text("Live (beta)") },
                )
            }

            Box(Modifier.weight(0.1f))
            VoiceOrb(
                state = state,
                onPress = {
                    if (mode == VoiceMode.PUSH_TO_TALK) {
                        withMic { vm.pressToTalkStart() }
                    } else {
                        withMic { vm.toggleLive() }
                    }
                },
                onRelease = { if (mode == VoiceMode.PUSH_TO_TALK) vm.pressToTalkEnd() },
            )
            Text(statusText(state, mode), style = MaterialTheme.typography.titleMedium)

            if (mode == VoiceMode.PUSH_TO_TALK) {
                Text(
                    "Hold the circle and speak. Release to send. Bengali, Hindi, and English are supported.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    "Live talks with Gemini in real time. Tap to start or stop. Live conversations are not saved to history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state != VoiceState.IDLE) {
                    OutlinedButton(onClick = { vm.stopAll() }) { Text("End live session") }
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (heard.isNotBlank()) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("You", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(heard, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                if (reply.isNotBlank()) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("SLORA", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(reply, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                message?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun VoiceOrb(state: VoiceState, onPress: () -> Unit, onRelease: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition(label = "orb")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse",
    )
    val active = state == VoiceState.LISTENING || state == VoiceState.SPEAKING || state == VoiceState.CONNECTING
    val pressUpdated = rememberUpdatedState(onPress)
    val releaseUpdated = rememberUpdatedState(onRelease)
    Box(
        Modifier
            .size(168.dp)
            .scale(if (active) pulse else 1f)
            .clip(CircleShape)
            .background(accent.copy(alpha = if (active) 0.9f else 0.55f))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressUpdated.value()
                        tryAwaitRelease()
                        releaseUpdated.value()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            when (state) {
                VoiceState.THINKING -> "…"
                VoiceState.SPEAKING -> "♪"
                VoiceState.ERROR -> "!"
                else -> "🎙"
            },
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

private fun statusText(state: VoiceState, mode: VoiceMode): String = when (state) {
    VoiceState.IDLE -> if (mode == VoiceMode.PUSH_TO_TALK) "Hold to talk" else "Tap to start"
    VoiceState.LISTENING -> "Listening…"
    VoiceState.THINKING -> "Thinking…"
    VoiceState.SPEAKING -> "Speaking…"
    VoiceState.CONNECTING -> "Connecting…"
    VoiceState.ERROR -> "Something went wrong"
}

private fun hasMic(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
