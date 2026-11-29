package app.kirinbok.feature.extensions
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.kirinbok.engine.extensions.ExtensionCatalogEntry
import app.kirinbok.engine.extensions.ExtensionCompatibilityState
import app.kirinbok.engine.extensions.ExtensionControlStore
import app.kirinbok.engine.extensions.ExtensionRepositorySetting
import app.kirinbok.engine.extensions.ExtensionUpdateCandidate
import app.kirinbok.engine.extensions.InstalledExtensionInfo
import app.kirinbok.engine.extensions.InstalledExtensionInventory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun InstalledExtensionsPanel(
    repositories: List<ExtensionRepositorySetting>,
    catalogues: Map<String, List<ExtensionCatalogEntry>>,
    refreshKey: Long,
    onUpdate: (InstalledExtensionInfo, ExtensionUpdateCandidate) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var installed by remember { mutableStateOf<List<InstalledExtensionInfo>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var resumeCount by remember { mutableStateOf(0L) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeCount += 1L
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(repositories, catalogues, refreshKey, resumeCount) {
        scanning = true
        val result = withContext(Dispatchers.IO) {
            runCatching { InstalledExtensionInventory.scan(context, repositories, catalogues) }
        }
        installed = result.getOrDefault(emptyList())
        scanError = result.exceptionOrNull()?.message
        scanning = false
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Installed extensions", style = MaterialTheme.typography.titleLarge)
        Text(
            "KirinBok checks Anime and Manga package metadata separately. Disable here only hides the source from KirinBok; it does not disable the Android package for other apps.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (scanning) Text("Checking installed packages…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        scanError?.let { Text("Unable to scan packages: " + it, color = MaterialTheme.colorScheme.error) }
        if (!scanning && installed.isEmpty() && scanError == null) {
            Text("No Anime or Manga extension packages detected.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        installed.forEach { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                    Text(item.kind.name + " • " + item.versionName + " (" + item.versionCode + ")", style = MaterialTheme.typography.bodySmall)
                    val compatibilityText = if (item.compatibility.state == ExtensionCompatibilityState.COMPATIBLE) "API compatible" else "Incompatible"
                    Text(
                        compatibilityText + " • " +
                            if (item.isDisabledInKirinBok) "Disabled in KirinBok" else "Enabled in KirinBok",
                        color = if (item.compatibility.isCompatible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    item.compatibility.reason?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Text(
                        if (item.isTrusted) "Signature trusted by an enabled repository."
                        else "Untrusted: no enabled repository key matches this extension signature.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (item.isDisabledInAndroid) {
                        Text("This package is disabled in Android app settings.", color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    item.updateCandidate?.let {
                        Text("Update available: " + it.entry.versionName + " (" + it.entry.versionCode + ")",
                            color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (item.compatibility.isCompatible && item.isTrusted && !item.isDisabledInAndroid) {
                            TextButton(onClick = {
                                val disabled = !item.isDisabledInKirinBok
                                ExtensionControlStore.setDisabled(context, item.packageName, disabled)
                                installed = installed.map { current ->
                                    if (current.packageName == item.packageName) current.copy(isDisabledInKirinBok = disabled) else current
                                }
                            }) { Text(if (item.isDisabledInKirinBok) "Enable" else "Disable") }
                        }
                        item.updateCandidate?.let { candidate ->
                            TextButton(onClick = { onUpdate(item, candidate) }) { Text("Update") }
                        }
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(
                                    ExtensionControlStore.uninstallIntent(item.packageName)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        }) { Text("Uninstall") }
                    }
                    item.upstreamRepositoryUrl?.let { url ->
                        OutlinedButton(onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }) { Text("Open upstream repository") }
                    }
                }
            }
        }
    }
}
