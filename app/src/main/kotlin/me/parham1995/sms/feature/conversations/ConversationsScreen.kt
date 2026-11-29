package me.parham1995.sms.feature.conversations

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.parham1995.sms.messaging.DefaultSmsApp
import me.parham1995.sms.ui.Avatar
import me.parham1995.sms.ui.BlockDialog
import me.parham1995.sms.ui.DeleteConversationDialog
import me.parham1995.sms.ui.DeletingDialog
import me.parham1995.sms.ui.GroupChips
import me.parham1995.sms.ui.GroupTags
import me.parham1995.sms.ui.mutedText
import me.parham1995.sms.ui.rememberSyncedTextFieldState
import me.parham1995.sms.ui.shortTime
import me.parham1995.sms.ui.theme.fontFor

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationsScreen(
    onOpen: (threadId: Long, address: String) -> Unit,
    onNew: () -> Unit,
    onSettings: () -> Unit,
    viewModel: ConversationsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val keepsBackup by viewModel.keepsBackup.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(emptySet<Long>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmAds by remember { mutableStateOf(false) }
    var confirmAdSenders by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val selecting = selected.isNotEmpty()

    // A thread that went (deleted here, or elsewhere) is no longer selected.
    LaunchedEffect(state.items) {
        val ids = state.items?.mapTo(HashSet()) { it.conversation.threadId } ?: return@LaunchedEffect
        if (!ids.containsAll(selected)) selected = selected intersect ids
    }
    BackHandler(enabled = selecting) { selected = emptySet() }

    val permissions =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { viewModel.recheck() }
    val role =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { viewModel.recheck() }
    LifecycleResumeEffect(Unit) {
        viewModel.recheck()
        onPauseOrDispose { }
    }
    // Asked once the app is the SMS app, which is when they start to matter:
    // names for the list, notifications for what arrives, SIMs for sending.
    LaunchedEffect(state.isDefault) {
        if (state.isDefault) {
            permissions.launch(
                arrayOf(
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.POST_NOTIFICATIONS,
                    Manifest.permission.READ_PHONE_STATE,
                ),
            )
        }
    }

    if (confirmDelete && selecting) {
        val one = selected.singleOrNull()?.let { id -> state.items?.find { it.conversation.threadId == id } }
        DeleteConversationDialog(
            title =
                if (one !=
                    null
                ) {
                    "Delete the conversation with ${one.name}?"
                } else {
                    "Delete ${selected.size} conversations?"
                },
            keepsBackup = keepsBackup,
            onConfirm = {
                confirmDelete = false
                viewModel.delete(selected)
                selected = emptySet()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (confirmAdSenders && selecting) {
        val chosen = state.items.orEmpty().filter { it.conversation.threadId in selected }
        AdSendersDialog(
            names = chosen.map { it.name },
            onConfirm = {
                confirmAdSenders = false
                viewModel.markAdSenders(chosen.map { it.conversation.address })
                selected = emptySet()
            },
            onDismiss = { confirmAdSenders = false },
        )
    }
    if (confirmBlock && selecting) {
        val chosen = state.items.orEmpty().filter { it.conversation.threadId in selected }
        BlockDialog(
            title = chosen.singleOrNull()?.let { "Block ${it.name}?" } ?: "Block ${chosen.size} senders?",
            onConfirm = {
                confirmBlock = false
                viewModel.block(chosen.map { it.conversation.address })
                selected = emptySet()
            },
            onDismiss = { confirmBlock = false },
        )
    }
    if (confirmAds) {
        DeleteConversationDialog(
            title = if (state.ads == 1) "Delete 1 ad?" else "Delete ${state.ads} ads?",
            keepsBackup = keepsBackup,
            onConfirm = {
                confirmAds = false
                viewModel.deleteAds()
            },
            onDismiss = { confirmAds = false },
        )
    }
    if (state.deleting) DeletingDialog()
    state.message?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissMessage,
            confirmButton = { TextButton(onClick = viewModel::dismissMessage) { Text("OK") } },
            text = { Text(message) },
        )
    }

    Scaffold(
        topBar = {
            if (selecting) {
                SelectionBar(
                    count = selected.size,
                    onClear = { selected = emptySet() },
                    onSelectAll = {
                        selected = state.items.orEmpty().mapTo(LinkedHashSet()) { it.conversation.threadId }
                    },
                    allSelected = selected.size == state.items?.size,
                    onDelete = { confirmDelete = true },
                    onMarkAds = { confirmAdSenders = true },
                    onBlock = { confirmBlock = true },
                )
            } else {
                TopAppBar(
                    title = {
                        if (searching) {
                            TextField(
                                state = rememberSyncedTextFieldState(query) { viewModel.query.value = it },
                                placeholder = { Text("Search") },
                                lineLimits = TextFieldLineLimits.SingleLine,
                                colors =
                                    TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                    ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            Text("Messages")
                        }
                    },
                    actions = {
                        if (searching) {
                            IconButton(onClick = {
                                searching = false
                                viewModel.query.value = ""
                            }) { Icon(Icons.Filled.Close, "Close search") }
                        } else {
                            IconButton(onClick = { searching = true }) { Icon(Icons.Filled.Search, "Search") }
                        }
                        IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Settings") }
                        if (state.ads > 0) Overflow(ads = state.ads, onDeleteAds = { confirmAds = true })
                    },
                )
            }
        },
        floatingActionButton = {
            if (state.isDefault && !selecting) {
                ExtendedFloatingActionButton(
                    onClick = onNew,
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("New message") },
                )
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            if (state.isDefault && state.groups.isNotEmpty() && !selecting) {
                GroupChips(
                    groups = state.groups,
                    chosen = state.group,
                    total = state.total,
                    onChoose = viewModel::chooseGroup,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            ConversationList(
                state = state,
                query = query,
                selected = selected,
                onToggle = { id -> selected = if (id in selected) selected - id else selected + id },
                onOpen = onOpen,
                onSwitch = { role.launch(DefaultSmsApp.request(context)) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

/** The list itself, or what stands in for it: the switch card, a spinner, or "nothing". */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationList(
    state: ConversationsViewModel.State,
    query: String,
    selected: Set<Long>,
    onToggle: (Long) -> Unit,
    onOpen: (threadId: Long, address: String) -> Unit,
    onSwitch: () -> Unit,
    modifier: Modifier,
) {
    val selecting = selected.isNotEmpty()
    Box(modifier) {
        val items = state.items
        when {
            !state.isDefault ->
                NotDefault(onSwitch = onSwitch)
            items == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            items.isEmpty() ->
                Text(
                    if (query.isBlank() && state.group == null) "No messages yet" else "Nothing matches",
                    color = mutedText,
                    modifier = Modifier.align(Alignment.Center),
                )
            else ->
                LazyColumn(Modifier.fillMaxSize()) {
                    items(items, key = { it.conversation.threadId }) { item ->
                        val id = item.conversation.threadId
                        val toggle = { onToggle(id) }
                        ConversationLine(
                            item,
                            selected = id in selected,
                            modifier =
                                Modifier.combinedClickable(
                                    onClick = {
                                        if (selecting) {
                                            toggle()
                                        } else {
                                            onOpen(
                                                id,
                                                item.conversation.address,
                                            )
                                        }
                                    },
                                    onLongClick = toggle,
                                ),
                        )
                    }
                }
        }
    }
}

@Composable
private fun NotDefault(onSwitch: () -> Unit) {
    ElevatedCard(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Make this your SMS app", style = MaterialTheme.typography.titleMedium)
            Text(
                "Android lets only the phone's SMS app read your messages, store the ones that arrive, " +
                    "and send. The app you use now keeps working until you switch, and you can switch back " +
                    "in Settings > Apps > Default apps.",
            )
            Button(onClick = onSwitch) { Text("Make default") }
        }
    }
}

/** The top bar while conversations are selected: how many, select all, delete, ads and blocking. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionBar(
    count: Int,
    allSelected: Boolean,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onDelete: () -> Unit,
    onMarkAds: () -> Unit,
    onBlock: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    TopAppBar(
        navigationIcon = { IconButton(onClick = onClear) { Icon(Icons.Filled.Close, "Clear selection") } },
        title = { Text("$count selected") },
        actions = {
            if (!allSelected) TextButton(onClick = onSelectAll) { Text("Select all") }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Delete") }
            Box {
                IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, "More") }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    DropdownMenuItem(text = { Text("Treat senders as ads") }, onClick = {
                        open = false
                        onMarkAds()
                    })
                    DropdownMenuItem(text = { Text("Block senders") }, onClick = {
                        open = false
                        onBlock()
                    })
                }
            }
        },
    )
}

/** Asks before senders become ad senders, since everything they sent goes with the next backup. */
@Composable
private fun AdSendersDialog(
    names: List<String>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (names.size ==
                    1
                ) {
                    "Treat ${names.single()} as ads?"
                } else {
                    "Treat ${names.size} senders as ads?"
                },
            )
        },
        text = {
            Text(
                "Every message from them is an ad, except one-time codes: it arrives without a notification, " +
                    "and the next backup keeps it and deletes it from the phone. Settings lists the ad senders " +
                    "and takes them off.",
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Treat as ads") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Overflow(
    ads: Int,
    onDeleteAds: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, "More") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Delete ads ($ads)") }, onClick = {
                open = false
                onDeleteAds()
            })
        }
    }
}

@Composable
private fun ConversationLine(
    item: ConversationsViewModel.Item,
    selected: Boolean,
    modifier: Modifier,
) {
    val conversation = item.conversation
    val unread = conversation.unread > 0
    Row(
        modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onPrimary) }
        } else {
            Avatar(item.name, conversation.address, item.photoUri)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(shortTime(conversation.date), style = MaterialTheme.typography.labelMedium, color = mutedText)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (conversation.lastFailed) {
                    Icon(Icons.Filled.Warning, "Not sent", tint = MaterialTheme.colorScheme.error)
                }
                Text(
                    conversation.snippet,
                    fontFamily = fontFor(conversation.snippet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (unread) MaterialTheme.colorScheme.onSurface else mutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (unread) Badge { Text(conversation.unread.toString()) }
            }
            GroupTags(item.groups, Modifier.padding(top = 4.dp))
        }
    }
}
