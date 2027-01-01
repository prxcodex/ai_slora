package com.slora.ai.ui.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.slora.ai.attachments.AttachmentLoader
import com.slora.ai.attachments.PendingAttachment
import com.slora.ai.data.AppContainer
import com.slora.ai.data.db.ConversationEntity
import com.slora.ai.data.db.MessageStatus
import com.slora.ai.data.db.Roles
import com.slora.ai.ui.vmFactory
import com.slora.ai.voice.WakeWordListener
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    container: AppContainer,
    onOpenVoice: () -> Unit,
    onWake: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenPhone: () -> Unit,
    onOpenMemory: () -> Unit,
) {
    val vm: ChatViewModel = viewModel(factory = vmFactory { ChatViewModel(container) })
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState: DrawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbar = remember { SnackbarHostState() }

    val settings by vm.settings.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val attachments by vm.attachments.collectAsStateWithLifecycle()
    val streaming by vm.streaming.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val greeting by vm.greeting.collectAsStateWithLifecycle()
    val conversationId by vm.conversationId.collectAsStateWithLifecycle()

    var input by rememberSaveable { mutableStateOf("") }
    var attachMenu by remember { mutableStateOf(false) }
    var cameraFile by remember { mutableStateOf<File?>(null) }
    var actionTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ConversationEntity?>(null) }

    fun addUris(uris: List<Uri>) {
        scope.launch {
            val results = uris.map { AttachmentLoader.load(context, it) }
            val ok: List<PendingAttachment> = results.mapNotNull { it.getOrNull() }
            results.firstNotNullOfOrNull { it.exceptionOrNull()?.message }?.let { snackbar.showSnackbar(it) }
            if (ok.isNotEmpty()) vm.addAttachments(ok)
        }
    }

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) addUris(uris)
    }

    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val file = cameraFile
        cameraFile = null
        if (saved && file != null) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            addUris(listOf(uri))
        }
        // The photo is read into memory above. Delete the temporary file either way.
        file?.delete()
    }

    LaunchedEffect(Unit) {
        if (vm.conversationId.value == null) vm.newChat()
    }
    LaunchedEffect(error) {
        error?.let {
            snackbar.showSnackbar(it)
            vm.clearError()
        }
    }

    // Wake phrase runs only while this screen is visible and the user has enabled it.
    val wake = remember { WakeWordListener(context) { scope.launch { onWake() } } }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (settings.wakeWordEnabled && hasMicPermission(context)) wake.start()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { wake.stop() }
    DisposableEffect(Unit) { onDispose { wake.stop() } }

    val total = messages.size + if (greeting != null && conversationId == null) 1 else 0
    val listState = rememberLazyListState()
    val liveText = streaming?.text?.length
    LaunchedEffect(total, liveText) {
        if (total > 0) listState.scrollToItem(total - 1)
    }

    // Long-press actions and dialogs
    actionTarget?.let { conv ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text(conv.title, maxLines = 2) },
            text = { Text("Rename or delete this chat?") },
            confirmButton = {
                TextButton(onClick = {
                    renameText = conv.title
                    renameTarget = conv
                    actionTarget = null
                }) { Text("Rename") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        deleteTarget = conv
                        actionTarget = null
                    }) { Text("Delete") }
                    TextButton(onClick = { actionTarget = null }) { Text("Cancel") }
                }
            },
        )
    }
    renameTarget?.let { conv ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename chat") },
            text = {
                OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.renameConversation(conv.id, renameText)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
        )
    }
    deleteTarget?.let { conv ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete chat?") },
            text = { Text("\"${conv.title}\" and its messages will be removed from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteConversation(conv.id)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                DrawerContent(
                    conversations = conversations,
                    query = query,
                    currentId = conversationId,
                    onQuery = vm::setQuery,
                    onNew = {
                        vm.newChat()
                        scope.launch { drawerState.close() }
                    },
                    onOpen = { id ->
                        vm.openConversation(id)
                        scope.launch { drawerState.close() }
                    },
                    onLongPress = { actionTarget = it },
                    onOpenSettings = {
                        scope.launch { drawerState.close() }
                        onOpenSettings()
                    },
                    onOpenCustomize = {
                        scope.launch { drawerState.close() }
                        onOpenCustomize()
                    },
                    onOpenMemory = {
                        scope.launch { drawerState.close() }
                        onOpenMemory()
                    },
                    onOpenPhone = {
                        scope.launch { drawerState.close() }
                        onOpenPhone()
                    },
                )
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(settings.assistantName) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = "Chats")
                        }
                    },
                    actions = {
                        TextButton(onClick = onOpenVoice) { Text("Voice") }
                        IconButton(onClick = { vm.newChat() }) {
                            Icon(Icons.Filled.Add, contentDescription = "New chat")
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                InputBar(
                    value = input,
                    onValue = { input = it },
                    attachments = attachments,
                    onRemoveAttachment = vm::removeAttachment,
                    busy = busy,
                    assistantName = settings.assistantName,
                    attachMenuOpen = attachMenu,
                    onAttachMenu = { attachMenu = it },
                    onPickFiles = {
                        attachMenu = false
                        pickFiles.launch(arrayOf("image/*", "application/pdf", "text/*"))
                    },
                    onCamera = {
                        attachMenu = false
                        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
                        cameraFile = file
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        takePhoto.launch(uri)
                    },
                    onSend = {
                        vm.send(input)
                        input = ""
                    },
                    onStop = vm::cancel,
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                if (total == 0) {
                    EmptyState(settings.assistantName)
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val g = greeting
                    if (g != null && conversationId == null) {
                        item(key = "greeting") {
                            MessageBubble(
                                role = Roles.ASSISTANT,
                                text = g,
                                status = MessageStatus.DONE,
                                attachmentNames = "",
                                settings = settings,
                                canRegenerate = false,
                                onRegenerate = {},
                                onDelete = null,
                            )
                        }
                    }
                    val lastAssistantId = messages.lastOrNull { it.role == Roles.ASSISTANT }?.id
                    items(messages, key = { it.id }) { m ->
                        val live = streaming
                        val shown = if (live != null && live.messageId == m.id) live.text else m.text
                        MessageBubble(
                            role = m.role,
                            text = shown,
                            status = m.status,
                            attachmentNames = m.attachmentNames,
                            settings = settings,
                            canRegenerate = m.id == lastAssistantId,
                            onRegenerate = { vm.retry(m.id) },
                            onDelete = if (busy && m.status == MessageStatus.STREAMING) null else ({ vm.deleteMessage(m.id) }),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(name: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            "Ask $name anything, or tap Voice to talk.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InputBar(
    value: String,
    onValue: (String) -> Unit,
    attachments: List<PendingAttachment>,
    onRemoveAttachment: (String) -> Unit,
    busy: Boolean,
    assistantName: String,
    attachMenuOpen: Boolean,
    onAttachMenu: (Boolean) -> Unit,
    onPickFiles: () -> Unit,
    onCamera: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        if (attachments.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                items(attachments, key = { it.name }) { a ->
                    FilterChip(
                        selected = true,
                        onClick = { onRemoveAttachment(a.name) },
                        label = { Text(a.name, maxLines = 1) },
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Box {
                IconButton(onClick = { onAttachMenu(true) }) {
                    Icon(Icons.Filled.Add, contentDescription = "Attach")
                }
                DropdownMenu(expanded = attachMenuOpen, onDismissRequest = { onAttachMenu(false) }) {
                    DropdownMenuItem(text = { Text("Image or document") }, onClick = onPickFiles)
                    DropdownMenuItem(text = { Text("Camera photo") }, onClick = onCamera)
                }
            }
            OutlinedTextField(
                value = value,
                onValueChange = onValue,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Message $assistantName") },
                maxLines = 5,
                shape = RoundedCornerShape(24.dp),
            )
            if (busy) {
                IconButton(onClick = onStop) { Icon(Icons.Filled.Stop, contentDescription = "Stop") }
            } else {
                IconButton(
                    onClick = onSend,
                    enabled = value.isNotBlank() || attachments.isNotEmpty(),
                ) { Icon(Icons.Filled.Send, contentDescription = "Send") }
            }
        }
    }
}

private fun hasMicPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
