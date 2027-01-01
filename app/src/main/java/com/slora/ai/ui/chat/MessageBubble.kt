package com.slora.ai.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.slora.ai.data.AppSettings
import com.slora.ai.data.db.MessageStatus
import com.slora.ai.data.db.Roles
import com.slora.ai.ui.components.AvatarView
import com.slora.ai.ui.components.TypingDots
import com.slora.ai.ui.copyToClipboard
import com.slora.ai.ui.shareText
import com.slora.ai.ui.theme.AccentPalette

@Composable
fun MessageBubble(
    role: String,
    text: String,
    status: String,
    attachmentNames: String,
    settings: AppSettings,
    canRegenerate: Boolean,
    onRegenerate: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    if (role == Roles.USER) {
        UserBubble(text, attachmentNames, onDelete)
    } else {
        AssistantBubble(text, status, settings, canRegenerate, onRegenerate, onDelete)
    }
}

@Composable
private fun UserBubble(text: String, attachmentNames: String, onDelete: (() -> Unit)?) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Column(
            Modifier
                .widthIn(max = 320.dp)
                .background(
                    MaterialTheme.colorScheme.primaryContainer,
                    RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            if (attachmentNames.isNotBlank()) {
                Text(
                    "Attached: $attachmentNames",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Row {
            TextButton(onClick = { copyToClipboard(context, text) }) {
                Text("Copy", style = MaterialTheme.typography.labelMedium)
            }
            if (onDelete != null) {
                TextButton(onClick = onDelete) { Text("Delete", style = MaterialTheme.typography.labelMedium) }
            }
        }
    }
}

@Composable
private fun AssistantBubble(
    text: String,
    status: String,
    settings: AppSettings,
    canRegenerate: Boolean,
    onRegenerate: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    val accent = AccentPalette[settings.accentIndex.coerceIn(0, AccentPalette.lastIndex)]
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        AvatarView(settings.avatarIndex, settings.customAvatarUri, 30.dp, accent)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                settings.assistantName,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when {
                status == MessageStatus.STREAMING && text.isEmpty() -> TypingDots()
                text.isNotEmpty() -> MarkdownText(text)
            }
            if (status == MessageStatus.CANCELLED) {
                Text(
                    "Stopped.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (status == MessageStatus.DONE || status == MessageStatus.ERROR || status == MessageStatus.CANCELLED) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (status == MessageStatus.ERROR || (canRegenerate && status == MessageStatus.DONE)) {
                        TextButton(onClick = onRegenerate) {
                            Text(
                                if (status == MessageStatus.ERROR) "Retry" else "Regenerate",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    if (status != MessageStatus.ERROR && text.isNotBlank()) {
                        TextButton(onClick = { copyToClipboard(context, text) }) {
                            Text("Copy", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(onClick = { shareText(context, text) }) {
                            Text("Share", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (onDelete != null) {
                        TextButton(onClick = onDelete) { Text("Delete", style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
        }
    }
}
