package app.kirinbok.feature.extensions

import app.kirinbok.data.extensions.ExtensionRepositoryManager
import app.kirinbok.engine.extensions.ExtensionCatalogEntry
import app.kirinbok.engine.extensions.ExtensionKind
import app.kirinbok.engine.extensions.ExtensionRepositorySetting
import app.kirinbok.engine.extensions.ExtensionSigningFingerprint
import app.kirinbok.engine.extensions.ExtensionPackageInstaller
import app.kirinbok.engine.extensions.ExtensionInstallState
import app.kirinbok.engine.extensions.ExtensionInstallStatus
import app.kirinbok.engine.extensions.ExtensionInstallStatusStore
import app.kirinbok.engine.extensions.VerifiedExtensionPackage
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun ExtensionsScreen() {
    val context = LocalContext.current
    val manager = remember(context) { ExtensionRepositoryManager(context.applicationContext) }
    val scope = rememberCoroutineScope()

    var repositories by remember { mutableStateOf(manager.repositories()) }
    var selectedKind by rememberSaveable { mutableStateOf(ExtensionKind.ANIME) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var languageFilter by rememberSaveable { mutableStateOf("") }
    var editingRepository by remember { mutableStateOf<ExtensionRepositorySetting?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ExtensionRepositorySetting?>(null) }
    var pendingTrustKey by remember { mutableStateOf<ExtensionRepositorySetting?>(null) }
    var pendingRevokeKey by remember { mutableStateOf<ExtensionRepositorySetting?>(null) }
    var refreshingId by remember { mutableStateOf<String?>(null) }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val catalogues = remember { mutableStateMapOf<String, List<ExtensionCatalogEntry>>() }
    val verifiedApks = remember { mutableStateMapOf<String, VerifiedExtensionPackage>() }
    val installStatuses by ExtensionInstallStatusStore.statuses.collectAsState()
    var workingExtensionKey by remember { mutableStateOf<String?>(null) }
    var extensionActionMessage by remember { mutableStateOf<String?>(null) }

    fun reload() {
        repositories = manager.repositories()
        repositories.forEach { repository ->
            catalogues[repository.id] = manager.cachedCatalog(repository.id)
        }
    }

    LaunchedEffect(Unit) {
        ExtensionInstallStatusStore.load(context)
        reload()
    }

    val visibleRepositories = repositories.filter { it.kind == selectedKind }
    val filteredRepositories = visibleRepositories.map { repository ->
        repository to catalogues[repository.id].orEmpty().filter { entry ->
            val matchesQuery = searchQuery.isBlank() ||
                entry.name.contains(searchQuery, ignoreCase = true) ||
                entry.packageName.contains(searchQuery, ignoreCase = true)
            val matchesLanguage = languageFilter.isBlank() ||
                entry.language.equals(languageFilter.trim(), ignoreCase = true)
            matchesQuery && matchesLanguage
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Extensions", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Add and refresh external catalogues. Extension packages stay outside KirinBok and are never installed automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            InstalledExtensionsPanel(
                repositories = repositories,
                catalogues = catalogues.toMap(),
                refreshKey = installStatuses.values.maxOfOrNull { it.updatedAt } ?: 0L,
                onUpdate = { _, candidate ->
                    val repository = candidate.repository
                    val entry = candidate.entry
                    val key = extensionInstallKey(repository.id, entry)
                    scope.launch {
                        workingExtensionKey = key
                        extensionActionMessage = null
                        try {
                            val downloaded = manager.downloadAndVerify(repository.id, entry)
                            verifiedApks[key] = downloaded
                            val verified = manager.verifyDownloadedPackage(
                                repository.id,
                                entry,
                                downloaded.apkFile,
                            )
                            if (!ExtensionPackageInstaller.canRequestInstallPermission(context)) {
                                context.startActivity(
                                    ExtensionPackageInstaller.installPermissionIntent(context),
                                )
                                extensionActionMessage =
                                    "Allow KirinBok to install unknown apps, then return and tap Update again."
                            } else {
                                val sessionId = ExtensionPackageInstaller.install(
                                    context,
                                    repository.id,
                                    verified,
                                )
                                extensionActionMessage =
                                    entry.name + " update session " + sessionId +
                                        " started. Confirm the update in Android Package Installer."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            extensionActionMessage = error.message ?: "Unable to update this extension."
                        } finally {
                            workingExtensionKey = null
                        }
                    }
                },
            )
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = selectedKind == ExtensionKind.ANIME,
                    onClick = { selectedKind = ExtensionKind.ANIME },
                    label = { Text("Anime") },
                )
                FilterChip(
                    selected = selectedKind == ExtensionKind.MANGA,
                    onClick = { selectedKind = ExtensionKind.MANGA },
                    label = { Text("Manga") },
                )
                Spacer(Modifier.weight(1f))
                Button(onClick = {
                    editingRepository = null
                    showEditor = true
                }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text("Add")
                }
            }
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search extension name or package") },
            )
        }
        item {
            OutlinedTextField(
                value = languageFilter,
                onValueChange = { languageFilter = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Language filter (e.g. en)") },
            )
        }
        extensionActionMessage?.let { message ->
            item {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (filteredRepositories.isEmpty()) {
            item {
                Text(
                    "No repositories in this section yet. Add an HTTPS repository address to begin.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        items(filteredRepositories, key = { it.first.id }) { (repository, entries) ->
            RepositoryCard(
                repository = repository,
                entries = entries,
                isExpanded = expanded[repository.id] == true,
                isRefreshing = refreshingId == repository.id,
                onExpand = { expanded[repository.id] = expanded[repository.id] != true },
                onEnabledChange = { enabled ->
                    manager.setEnabled(repository.id, enabled)
                    reload()
                },
                onRefresh = {
                    scope.launch {
                        refreshingId = repository.id
                        try {
                            manager.refresh(repository.id)
                        } finally {
                            reload()
                            refreshingId = null
                        }
                    }
                },
                onEdit = {
                    editingRepository = repository
                    showEditor = true
                },
                onDelete = { pendingDelete = repository },
                onTrustSigningKey = { pendingTrustKey = repository },
                onRevokeSigningKey = { pendingRevokeKey = repository },
                verifiedApks = verifiedApks,
                installStatuses = installStatuses,
                workingExtensionKey = workingExtensionKey,
                onDownloadAndVerify = { entry ->
                    val key = extensionInstallKey(repository.id, entry)
                    scope.launch {
                        workingExtensionKey = key
                        extensionActionMessage = null
                        try {
                            val verified = manager.downloadAndVerify(repository.id, entry)
                            verifiedApks[key] = verified
                            extensionActionMessage =
                                entry.name + " passed package, version, and signing checks. Tap Install to continue."
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            extensionActionMessage = error.message ?: "Unable to verify this extension APK."
                        } finally {
                            workingExtensionKey = null
                        }
                    }
                },
                onInstallVerified = { entry ->
                    val key = extensionInstallKey(repository.id, entry)
                    val staged = verifiedApks[key]
                    if (staged == null) {
                        extensionActionMessage = "Download and verify this extension before installing it."
                    } else {
                        try {
                            val verified = manager.verifyDownloadedPackage(
                                repository.id,
                                entry,
                                staged.apkFile,
                            )
                            if (!ExtensionPackageInstaller.canRequestInstallPermission(context)) {
                                context.startActivity(
                                    ExtensionPackageInstaller.installPermissionIntent(context),
                                )
                                extensionActionMessage =
                                    "Allow KirinBok to install unknown apps in Android settings, then tap Install again."
                            } else {
                                val sessionId = ExtensionPackageInstaller.install(
                                    context,
                                    repository.id,
                                    verified,
                                )
                                extensionActionMessage =
                                    "Android installation session " + sessionId +
                                        " started. Confirm the installation on your device."
                            }
                        } catch (error: Exception) {
                            extensionActionMessage = error.message ?: "Unable to open Android Package Installer."
                        }
                    }
                },
            )
        }
    }

    if (showEditor) {
        RepositoryEditorDialog(
            initial = editingRepository,
            defaultKind = selectedKind,
            onDismiss = { showEditor = false },
            onSave = { kind, name, url ->
                manager.saveRepository(editingRepository?.id, kind, name, url)
                selectedKind = kind
                showEditor = false
                reload()
            },
        )
    }

    pendingTrustKey?.let { repository ->
        val fingerprint = repository.signingKeyFingerprint
        AlertDialog(
            onDismissRequest = { pendingTrustKey = null },
            title = { Text("Trust repository signing key?") },
            text = {
                Text(
                    "Trust " + repository.name + " with SHA-256 fingerprint " +
                        (fingerprint ?: "unavailable") +
                        "? KirinBok will only accept extension APKs signed by this key. " +
                        "If the repository publishes a different key later, installation will be blocked until you review it again.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    manager.trustSigningKey(repository.id)
                    pendingTrustKey = null
                    reload()
                }, enabled = !fingerprint.isNullOrBlank()) {
                    Text("Trust key")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTrustKey = null }) { Text("Cancel") }
            },
        )
    }

    pendingRevokeKey?.let { repository ->
        AlertDialog(
            onDismissRequest = { pendingRevokeKey = null },
            title = { Text("Revoke signing-key trust?") },
            text = {
                Text("KirinBok will block extension APK installation from " + repository.name + " until you trust a key again.")
            },
            confirmButton = {
                TextButton(onClick = {
                    manager.revokeSigningKeyTrust(repository.id)
                    pendingRevokeKey = null
                    reload()
                }) { Text("Revoke trust") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRevokeKey = null }) { Text("Cancel") }
            },
        )
    }

    pendingDelete?.let { repository ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove repository?") },
            text = { Text("Remove " + repository.name + " and its cached catalogue from KirinBok?") },
            confirmButton = {
                TextButton(onClick = {
                    manager.removeRepository(repository.id)
                    pendingDelete = null
                    reload()
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}


private fun extensionInstallKey(
    repositoryId: String,
    entry: ExtensionCatalogEntry,
): String = repositoryId + "|" + entry.packageName + "|" + entry.versionCode

@Composable
private fun RepositoryCard(
    repository: ExtensionRepositorySetting,
    entries: List<ExtensionCatalogEntry>,
    isExpanded: Boolean,
    isRefreshing: Boolean,
    onExpand: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTrustSigningKey: () -> Unit,
    onRevokeSigningKey: () -> Unit,
    verifiedApks: Map<String, VerifiedExtensionPackage>,
    installStatuses: Map<String, ExtensionInstallStatus>,
    workingExtensionKey: String?,
    onDownloadAndVerify: (ExtensionCatalogEntry) -> Unit,
    onInstallVerified: (ExtensionCatalogEntry) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(repository.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        repository.kind.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Switch(checked = repository.enabled, onCheckedChange = onEnabledChange)
            }
            Text(
                repository.indexUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                repository.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val publishedFingerprint =
                ExtensionSigningFingerprint.normalize(repository.signingKeyFingerprint)
            val trustedFingerprint =
                ExtensionSigningFingerprint.normalize(repository.trustedSigningKeyFingerprint)
            val hasPublishedKey = publishedFingerprint != null
            val isKeyTrusted = hasPublishedKey && publishedFingerprint == trustedFingerprint
            val keyStatus = when {
                repository.signingKeyFingerprint.isNullOrBlank() ->
                    "Signing key unavailable — extension installation is blocked."
                !hasPublishedKey ->
                    "Repository signing fingerprint is malformed — installation is blocked."
                isKeyTrusted -> "Signing key trusted: " + publishedFingerprint
                trustedFingerprint == null ->
                    "Signing key not trusted yet — review it before installing extensions."
                else -> "Signing key changed since it was trusted — installation is blocked."
            }
            Text(
                keyStatus,
                style = MaterialTheme.typography.bodySmall,
                color = if (isKeyTrusted) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
            if (hasPublishedKey && !isKeyTrusted) {
                TextButton(onClick = onTrustSigningKey) { Text("Review / trust signing key") }
            }
            if (isKeyTrusted) {
                TextButton(onClick = onRevokeSigningKey) { Text("Revoke key trust") }
            }
            Text(
                repository.cachedCount.toString() + " extensions cached",
                style = MaterialTheme.typography.labelMedium,
            )
            repository.lastRefreshedAt?.let { timestamp ->
                Text(
                    "Last refresh: " + DateFormat.getDateTimeInstance().format(Date(timestamp)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            repository.lastError?.let { error ->
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onRefresh, enabled = repository.enabled && !isRefreshing) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                    }
                    Text("Refresh")
                }
                TextButton(onClick = onExpand, enabled = entries.isNotEmpty()) {
                    Text(if (isExpanded) "Hide catalogue" else "View catalogue")
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit repository")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove repository")
                }
            }
            if (isExpanded) {
                if (entries.isEmpty()) {
                    Text(
                        "No cached entries. Refresh the repository to load its catalogue.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    entries.take(200).forEach { entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(entry.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                entry.packageName + " • " + entry.versionName + " • " + entry.language,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (
                                entry.contentWarning.contains("NSFW", ignoreCase = true) ||
                                entry.contentWarning.contains("MIXED", ignoreCase = true)
                            ) {
                                Text(
                                    entry.contentWarning,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            val entryKey = extensionInstallKey(repository.id, entry)
                            val stagedApk = verifiedApks[entryKey]
                            val installStatus = installStatuses[entryKey]
                            installStatus?.let { status ->
                                val statusText = when (status.state) {
                                    ExtensionInstallState.PENDING_USER_ACTION -> "Waiting for Android confirmation"
                                    ExtensionInstallState.INSTALLED -> "Installed"
                                    ExtensionInstallState.CANCELLED -> "Installation cancelled"
                                    ExtensionInstallState.FAILED -> "Installation failed"
                                }
                                Text(
                                    status.message?.let { statusText + ": " + it } ?: statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when (status.state) {
                                        ExtensionInstallState.INSTALLED -> MaterialTheme.colorScheme.primary
                                        ExtensionInstallState.FAILED -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            if (stagedApk != null) {
                                Text(
                                    "Verified APK ready: " + stagedApk.apkFile.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                TextButton(
                                    onClick = { onInstallVerified(entry) },
                                    enabled = workingExtensionKey != entryKey &&
                                        installStatus?.state != ExtensionInstallState.PENDING_USER_ACTION,
                                ) {
                                    Text(
                                        if (installStatus?.state == ExtensionInstallState.INSTALLED) {
                                            "Reinstall"
                                        } else {
                                            "Install"
                                        },
                                    )
                                }
                            } else {
                                TextButton(
                                    onClick = { onDownloadAndVerify(entry) },
                                    enabled = repository.enabled && isKeyTrusted &&
                                        workingExtensionKey != entryKey,
                                ) {
                                    if (workingExtensionKey == entryKey) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.height(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    }
                                    Text(
                                        if (workingExtensionKey == entryKey) {
                                            "Downloading and verifying"
                                        } else if (isKeyTrusted) {
                                            "Download and verify APK"
                                        } else {
                                            "Trust repository key first"
                                        },
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                    if (entries.size > 200) {
                        Text(
                            "Showing the first 200 of " + entries.size.toString() + " cached entries.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepositoryEditorDialog(
    initial: ExtensionRepositorySetting?,
    defaultKind: ExtensionKind,
    onDismiss: () -> Unit,
    onSave: (ExtensionKind, String, String) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember(initial) { mutableStateOf(initial?.indexUrl.orEmpty()) }
    var kind by remember(initial) { mutableStateOf(initial?.kind ?: defaultKind) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add repository" else "Edit repository") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == ExtensionKind.ANIME,
                        onClick = { kind = ExtensionKind.ANIME },
                        label = { Text("Anime") },
                    )
                    FilterChip(
                        selected = kind == ExtensionKind.MANGA,
                        onClick = { kind = ExtensionKind.MANGA },
                        label = { Text("Manga") },
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Repository name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Index URL (HTTPS)") },
                    supportingText = {
                        Text("Anime uses JSON; Manga uses Mihon-compatible protobuf or JSON.")
                    },
                    singleLine = true,
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    onSave(kind, name, url)
                } catch (exception: Exception) {
                    error = exception.message ?: "Unable to save repository."
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
