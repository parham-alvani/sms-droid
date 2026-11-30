package me.parham1995.sms.feature.settings

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.parham1995.sms.BuildConfig
import me.parham1995.sms.data.BackupStatus
import me.parham1995.sms.data.Settings
import me.parham1995.sms.data.ThemeChoice
import me.parham1995.sms.messaging.CallScreener
import me.parham1995.sms.messaging.DefaultSmsApp
import me.parham1995.sms.ui.DigitsOnly
import me.parham1995.sms.ui.mutedText
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val role =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { viewModel.recheck() }
    val callLog =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) viewModel.setBackupCalls(true)
        }
    LifecycleResumeEffect(Unit) {
        viewModel.recheck()
        onPauseOrDispose { }
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Restore from the backup?") },
            text = {
                Text(
                    "Messages in the backup that this phone does not have are added back, as read. " +
                        "Nothing on the phone is changed or removed.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = false
                    viewModel.restore()
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Cancel") } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        val current = settings ?: return@Scaffold
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!ui.isDefault) {
                Section("SMS app") {
                    Text("This is not the phone's SMS app, so it cannot read, receive or send messages.")
                    Button(onClick = { role.launch(DefaultSmsApp.request(context)) }) { Text("Make default") }
                }
            }

            Section("Blocking") {
                if (!ui.isScreening) {
                    Text(
                        "Calls are not screened, so a blocked number can still call. Let this app screen calls " +
                            "to reject them; it only sees calls from numbers that are not contacts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedText,
                    )
                    Button(onClick = { role.launch(CallScreener.request(context)) }) { Text("Screen calls") }
                }
                Blocked(current.blocked, onBlock = viewModel::block, onUnblock = viewModel::unblock)
            }

            Section("Look") {
                Themes(current.theme, onChoose = viewModel::setTheme)
            }

            Section("Messages") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Delivery reports")
                        Text(
                            "Ask the network to confirm each message arrived. Some operators charge for it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedText,
                        )
                    }
                    Switch(checked = current.deliveryReports, onCheckedChange = viewModel::setDeliveryReports)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Delete ads")
                        Text(
                            "An ad is a message with the opt-out line لغو11 and no one-time code. It arrives " +
                                "without a notification and is deleted after the next backup, which keeps it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedText,
                        )
                    }
                    Switch(checked = current.deleteAds, onCheckedChange = viewModel::setDeleteAds)
                }
                AdSenders(current.adSenders, onRemove = viewModel::removeAdSender)
                CallingCode(current, onSave = viewModel::saveCallingCode)
            }

            Section("Backup to git") {
                Text(
                    "Every message is written to a git repository over SSH: one file per conversation, " +
                        "added to and never trimmed. Use a private repository unless you want the messages public.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Repository(current, onSave = viewModel::saveRepository)
                DeployKey(ui.sshPublicKey, current.remoteUrl, busy = ui.busy, onGenerate = viewModel::generateKey)
                GitAuthor(current, onSave = viewModel::saveAuthor)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Back up the call log")
                        Text(
                            "Every call, one file per number under calls/, a few minutes after it ends. " +
                                "Calls are not restored.",
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedText,
                        )
                    }
                    Switch(
                        checked = current.backupCalls,
                        onCheckedChange = { on ->
                            if (!on) {
                                viewModel.setBackupCalls(false)
                            } else if (context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) ==
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                viewModel.setBackupCalls(true)
                            } else {
                                callLog.launch(Manifest.permission.READ_CALL_LOG)
                            }
                        },
                    )
                }
                Status(status)
                ui.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = viewModel::backUpNow,
                        enabled = !ui.busy && current.isConfigured && ui.sshPublicKey != null,
                    ) { Text("Back up now") }
                    OutlinedButton(
                        onClick = { confirmRestore = true },
                        enabled = !ui.busy && current.isConfigured && ui.sshPublicKey != null && ui.isDefault,
                    ) { Text("Restore") }
                }
            }

            Section("About") {
                Text("sms-droid ${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_SHA})")
                TextButton(
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, BuildConfig.REPOSITORY.toUri())) },
                ) {
                    Text(BuildConfig.REPOSITORY)
                }
            }
        }
    }
}

/** The four looks, one line each. */
@Composable
private fun Themes(
    current: ThemeChoice,
    onChoose: (ThemeChoice) -> Unit,
) {
    Column(Modifier.selectableGroup()) {
        ThemeChoice.entries.forEach { choice ->
            val (name, detail) =
                when (choice) {
                    ThemeChoice.DARK -> "Naz" to "notes-droid's dark theme, from naz.vim"
                    ThemeChoice.LIGHT -> "Daylight" to "naz's colours on paper"
                    ThemeChoice.SYSTEM -> "Follow the phone" to "Naz in dark mode, Daylight in light mode"
                    ThemeChoice.WALLPAPER -> "Wallpaper" to "Material You, as in passwords-droid"
                }
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = choice == current, role = Role.RadioButton, onClick = { onChoose(choice) })
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = choice == current, onClick = null)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(name)
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = mutedText)
                }
            }
        }
    }
}

/** The senders whose every message is an ad; they are added from a conversation's menu. */
@Composable
private fun AdSenders(
    senders: Set<String>,
    onRemove: (String) -> Unit,
) {
    Column {
        Text("Ad senders")
        Text(
            if (senders.isEmpty()) {
                "None. Mark a sender with \"Treat as ads\" in a conversation's menu, or select conversations " +
                    "in the list. Everything they send is an ad, except one-time codes."
            } else {
                "Everything they send is an ad, except one-time codes."
            },
            style = MaterialTheme.typography.bodySmall,
            color = mutedText,
        )
        senders.sorted().forEach { key ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(key, modifier = Modifier.weight(1f))
                IconButton(onClick = { onRemove(key) }) { Icon(Icons.Filled.Close, "Not ads") }
            }
        }
    }
}

/** What is blocked, with a field to block a number, a sender name or a range by hand. */
@Composable
private fun Blocked(
    entries: Set<String>,
    onBlock: (String) -> Unit,
    onUnblock: (String) -> Unit,
) {
    val state = rememberTextFieldState()
    val text = state.text.toString()
    Column {
        Text(
            if (entries.isEmpty()) {
                "Nothing is blocked. Block a sender from a conversation's menu, or type one here."
            } else {
                "Their messages and calls are blocked, one-time codes too. The list is blocked.txt in the backup."
            },
            style = MaterialTheme.typography.bodySmall,
            color = mutedText,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                state = state,
                label = { Text("Number, sender name or range") },
                supportingText = { Text("0942 200 0176, ResalatBank, or 0942* for every number starting 0942") },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    onBlock(text)
                    state.clearText()
                },
                enabled = text.isNotBlank(),
            ) { Text("Block") }
        }
        entries.sorted().forEach { entry ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry, modifier = Modifier.weight(1f))
                IconButton(onClick = { onUnblock(entry) }) { Icon(Icons.Filled.Close, "Unblock") }
            }
        }
    }
}

@Composable
private fun Section(
    title: String,
    content: @Composable () -> Unit,
) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun CallingCode(
    settings: Settings,
    onSave: (String) -> Unit,
) {
    val state =
        rememberSaveable(settings.callingCode, saver = TextFieldState.Saver) { TextFieldState(settings.callingCode) }
    val code = state.text.toString()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            state = state,
            label = { Text("Country code") },
            prefix = { Text("+") },
            supportingText = { Text("Makes 0912… and +98912… one number") },
            inputTransformation = DigitsOnly,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(onClick = { onSave(code) }, enabled = code != settings.callingCode) { Text("Save") }
    }
}

@Composable
private fun Repository(
    settings: Settings,
    onSave: (remoteUrl: String, branch: String) -> Unit,
) {
    val urlState =
        rememberSaveable(settings.remoteUrl, saver = TextFieldState.Saver) { TextFieldState(settings.remoteUrl) }
    val branchState =
        rememberSaveable(settings.branch, saver = TextFieldState.Saver) { TextFieldState(settings.branch) }
    val url = urlState.text.toString()
    val branch = branchState.text.toString()
    OutlinedTextField(
        state = urlState,
        label = { Text("Repository") },
        placeholder = { Text("git@github.com:you/sms-backup.git") },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            state = branchState,
            label = { Text("Branch") },
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(
            onClick = { onSave(url, branch) },
            enabled = url.trim() != settings.remoteUrl || branch.trim() != settings.branch,
        ) { Text("Save") }
    }
}

@Composable
private fun DeployKey(
    publicKey: String?,
    remoteUrl: String,
    busy: Boolean,
    onGenerate: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Text("SSH deploy key", style = MaterialTheme.typography.labelLarge)
    if (publicKey == null) {
        Text(
            "Made on this phone; the private half never leaves it. Add the public half to the repository " +
                "as a deploy key and tick \"Allow write access\".",
            style = MaterialTheme.typography.bodySmall,
            color = mutedText,
        )
        OutlinedButton(onClick = onGenerate, enabled = !busy) { Text("Generate key") }
        return
    }
    SelectionContainer {
        Text(publicKey, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("SSH public key", publicKey))) }
        }) { Text("Copy") }
        SettingsViewModel.githubRepository(remoteUrl)?.let { repository ->
            OutlinedButton(onClick = {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, "https://github.com/$repository/settings/keys/new".toUri()),
                )
            }) { Text("Add on GitHub") }
        }
    }
}

/** Who the phone's commits are by. Left empty, they are by `sms-droid`. */
@Composable
private fun GitAuthor(
    settings: Settings,
    onSave: (name: String, email: String) -> Unit,
) {
    val nameState =
        rememberSaveable(settings.authorName, saver = TextFieldState.Saver) { TextFieldState(settings.authorName) }
    val emailState =
        rememberSaveable(settings.authorEmail, saver = TextFieldState.Saver) { TextFieldState(settings.authorEmail) }
    val name = nameState.text.toString()
    val email = emailState.text.toString()
    val emailValid = email.isBlank() || EMAIL.matches(email.trim())
    Text("Commit author", style = MaterialTheme.typography.labelLarge)
    OutlinedTextField(
        state = nameState,
        label = { Text("Name") },
        placeholder = { Text("sms-droid") },
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        state = emailState,
        label = { Text("Email") },
        placeholder = { Text("sms-droid@localhost") },
        lineLimits = TextFieldLineLimits.SingleLine,
        isError = !emailValid,
        supportingText = { if (!emailValid) Text("Not an email address") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedButton(
        onClick = { onSave(name.trim(), email.trim()) },
        enabled = emailValid && (name.trim() != settings.authorName || email.trim() != settings.authorEmail),
    ) { Text("Save author") }
}

@Composable
private fun Status(status: BackupStatus) {
    val last =
        if (status.lastSuccess == 0L) {
            "Never backed up"
        } else {
            val time =
                DateFormat
                    .getDateTimeInstance(
                        DateFormat.MEDIUM,
                        DateFormat.SHORT,
                    ).format(Date(status.lastSuccess))
            "Last backup $time, ${status.lastAdded} new messages"
        }
    Text(last, style = MaterialTheme.typography.bodyMedium, color = mutedText)
    status.lastError?.let { Text("Last attempt failed: $it", color = MaterialTheme.colorScheme.error) }
}

private val EMAIL = Regex("""^[^@\s]+@[^@\s]+$""")
