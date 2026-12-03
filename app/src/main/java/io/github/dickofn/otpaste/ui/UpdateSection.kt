package io.github.dickofn.otpaste.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.ViewModelProvider
import io.github.dickofn.otpaste.BuildConfig
import io.github.dickofn.otpaste.R
import io.github.dickofn.otpaste.update.UpdateState

/** The version line, the update status and its buttons, at the bottom of the home state. */
@Composable
fun UpdateSection() {
    val context = LocalContext.current
    // Scoped to the activity so a rotation or a language change does not cancel a download.
    val model = remember(context) { ViewModelProvider(context.findActivity())[UpdateViewModel::class.java] }
    LaunchedEffect(Unit) { model.autoCheck() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.onResume(context) }

    val check = model.check
    val download = model.download
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (download) {
            is DownloadUi.Running -> Note(stringResource(R.string.update_downloading, download.percent))
            is DownloadUi.Ready -> {
                Note(stringResource(R.string.update_available, download.apk.version))
                Button(onClick = { model.install(context) }) { Text(stringResource(R.string.update_install)) }
            }
            is DownloadUi.NeedsPermission -> {
                Note(stringResource(R.string.update_allow_install))
                Button(onClick = { model.install(context) }) { Text(stringResource(R.string.update_install)) }
            }
            DownloadUi.Failed -> {
                Note(stringResource(R.string.update_download_failed), error = true)
                (check as? UpdateState.Available)?.let { DownloadButton(model, it) }
            }
            DownloadUi.None -> when (check) {
                null -> Unit
                UpdateState.Checking -> Note(stringResource(R.string.update_checking))
                UpdateState.UpToDate -> Note(stringResource(R.string.update_latest))
                is UpdateState.Available -> {
                    Note(stringResource(R.string.update_available, check.version))
                    DownloadButton(model, check)
                }
                UpdateState.Offline -> Note(stringResource(R.string.update_offline))
                is UpdateState.RateLimited -> Note(
                    check.minutes?.let { stringResource(R.string.update_rate_limited_minutes, it) }
                        ?: stringResource(R.string.update_rate_limited),
                )
                is UpdateState.Failed -> Note(stringResource(R.string.update_failed, check.reason), error = true)
            }
        }
        OutlinedButton(
            onClick = model::checkNow,
            enabled = check != UpdateState.Checking && download !is DownloadUi.Running,
        ) {
            Text(stringResource(R.string.update_check))
        }
    }
}

@Composable
private fun Note(text: String, error: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun DownloadButton(model: UpdateViewModel, available: UpdateState.Available) {
    Button(onClick = { model.startDownload(available) }) { Text(stringResource(R.string.update_download)) }
}

private fun Context.findActivity(): ComponentActivity {
    var current = this
    while (current is ContextWrapper) {
        if (current is ComponentActivity) return current
        current = current.baseContext
    }
    error("UpdateSection needs to run inside a ComponentActivity")
}
