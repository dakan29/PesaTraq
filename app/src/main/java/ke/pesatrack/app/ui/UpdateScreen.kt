package ke.pesatrack.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import ke.pesatrack.app.BuildConfig
import ke.pesatrack.app.R
import ke.pesatrack.app.data.update.UpdateCheckResult
import ke.pesatrack.app.data.update.UpdateChecker
import ke.pesatrack.app.data.update.UpdateInfo
import ke.pesatrack.app.ui.theme.spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun UpdateScreen(
    checker: UpdateChecker,
    onBack: () -> Unit,
    onBeforeInstall: suspend () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var attempt by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var downloadError by remember { mutableStateOf<String?>(null) }
    var canInstall by remember { mutableStateOf(checker.canInstallPackages()) }

    LaunchedEffect(attempt) {
        result = checker.check()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstall = checker.canInstallPackages()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun startDownload(info: UpdateInfo) {
        if (downloading) return
        downloading = true
        progress = 0
        downloadError = null
        scope.launch {
            try {
                downloadedFile = checker.download(info) { received, total ->
                    if (total > 0) {
                        val percent = ((received * 100) / total).coerceIn(0, 100).toInt()
                        withContext(Dispatchers.Main) { progress = percent }
                    }
                }
            } catch (error: Exception) {
                downloadError = error.localizedMessage ?: error.javaClass.simpleName
            } finally {
                downloading = false
            }
        }
    }

    fun install(file: File) {
        if (!checker.canInstallPackages()) {
            checker.openInstallPermissionSettings()
            return
        }
        // Save a verified encrypted snapshot before handing over to Android's installer.
        scope.launch {
            runCatching { onBeforeInstall() }
            if (!checker.install(file)) {
                Toast.makeText(context, R.string.update_open_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    ScreenColumn {
        DetailHeader(stringResource(R.string.update_title), onBack)
        Text(
            stringResource(R.string.update_current_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when (val current = result) {
            null -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.update_checking))
                }
            }
            is UpdateCheckResult.UpToDate -> {
                Text(
                    stringResource(R.string.update_up_to_date, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.titleMedium
                )
                Button(onClick = { attempt++ }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.update_check))
                }
            }
            is UpdateCheckResult.Failed -> {
                Text(
                    stringResource(R.string.update_failed, current.message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                Button(onClick = { attempt++ }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.update_retry))
                }
            }
            is UpdateCheckResult.Available -> {
                val info = current.info
                Text(
                    stringResource(R.string.update_available_title, info.versionName),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(MaterialTheme.spacing.medium),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            stringResource(R.string.update_release_notes),
                            style = MaterialTheme.typography.titleMedium
                        )
                        val notes = if (isSwahili()) info.notesSw else info.notes
                        if (notes.isEmpty()) {
                            Text(
                                stringResource(R.string.update_notes_empty),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            notes.forEach { note ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("•")
                                    Text(note)
                                }
                            }
                        }
                    }
                }
                val file = downloadedFile
                if (file != null) {
                    Text(
                        stringResource(R.string.update_downloaded),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!canInstall) {
                        Text(
                            stringResource(R.string.update_install_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { install(file) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(
                                if (canInstall) R.string.update_install else R.string.update_allow_installs
                            )
                        )
                    }
                    Text(
                        stringResource(R.string.update_verified),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    downloadError?.let { message ->
                        Text(
                            stringResource(R.string.update_download_failed, message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (downloading) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            stringResource(R.string.update_downloading, progress),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Button(
                            onClick = { startDownload(info) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                stringResource(
                                    if (downloadError != null) R.string.update_retry
                                    else R.string.update_download
                                )
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.update_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        checker.decline(info.versionCode)
                        downloadedFile?.delete()
                        downloadedFile = null
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.update_decline))
                }
            }
        }
    }
}
