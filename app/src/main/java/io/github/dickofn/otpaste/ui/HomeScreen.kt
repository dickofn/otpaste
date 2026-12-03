package io.github.dickofn.otpaste.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.dickofn.otpaste.R
import io.github.dickofn.otpaste.detect.OtpExtractor

private val notificationChoices = listOf(1, 5, 15)
private val clipboardChoices = listOf(0, 1, 3, 5)

/** "After setup": status, the detector tryout, the two settings and the update slot. */
@Composable
fun HomeScreen(
    showUnusedWarning: Boolean,
    onOpenUnusedSettings: () -> Unit,
    notificationMinutes: Int,
    onNotificationMinutes: (Int) -> Unit,
    clipboardClearMinutes: Int,
    onClipboardClearMinutes: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        StatusLine()
        if (showUnusedWarning) UnusedAppWarning(onOpenUnusedSettings)
        TryDetector()
        HorizontalDivider()
        SettingRow(
            label = stringResource(R.string.set_notif_timeout),
            note = null,
            choices = notificationChoices,
            selected = notificationMinutes,
            onSelect = onNotificationMinutes,
        )
        // OWN_CLIP_CHECK = no (docs/spike-clipboard.md): clearing cannot tell its own clip from a
        // later one, so the warning always sits under the setting, before anyone turns it on.
        SettingRow(
            label = stringResource(R.string.set_clip_clear),
            note = stringResource(R.string.set_clip_clear_warn),
            choices = clipboardChoices,
            selected = clipboardClearMinutes,
            onSelect = onClipboardClearMinutes,
        )
        HorizontalDivider()
        UpdateSection()
    }
}

@Composable
private fun StatusLine() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.status_active), style = MaterialTheme.typography.titleMedium)
    }
}

/** Shown only while Android may pause the app for not being opened; the button opens that setting. */
@Composable
private fun UnusedAppWarning(onOpen: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.unused_warn), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onOpen) { Text(stringResource(R.string.unused_open)) }
        }
    }
}

/**
 * Runs the detector on pasted text as it changes. The text lives in plain `remember`, never in
 * saved instance state, so nothing from a pasted SMS can be written to disk.
 */
@Composable
private fun TryDetector() {
    var text by remember { mutableStateOf("") }
    val code = remember(text) { if (text.isBlank()) null else OtpExtractor.extract(text) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.try_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.try_hint)) },
            minLines = 3,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        )
        when {
            text.isBlank() -> Unit
            code == null -> Text(
                text = stringResource(R.string.try_none),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> FoundLine(code)
        }
    }
}

/** "Code found: 482913", with only the code in the code style. */
@Composable
private fun FoundLine(code: String) {
    val full = stringResource(R.string.try_found, code)
    val at = full.lastIndexOf(code)
    val line = buildAnnotatedString {
        if (at < 0) {
            append(full)
        } else {
            append(full.substring(0, at))
            withStyle(CodeStyle) { append(code) }
            append(full.substring(at + code.length))
        }
    }
    Text(line, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun SettingRow(
    label: String,
    note: String?,
    choices: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        MinutesPicker(choices, selected, onSelect)
    }
}

@Composable
private fun minutesLabel(minutes: Int): String =
    if (minutes == 0) stringResource(R.string.off) else stringResource(R.string.minutes, minutes)

@Composable
private fun MinutesPicker(choices: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.widthIn(min = 112.dp)) {
            Text(minutesLabel(selected))
            Icon(painterResource(R.drawable.ic_arrow_drop_down), contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (minutes in choices) {
                DropdownMenuItem(
                    text = { Text(minutesLabel(minutes)) },
                    onClick = {
                        open = false
                        onSelect(minutes)
                    },
                    trailingIcon = if (minutes == selected) {
                        { Icon(painterResource(R.drawable.ic_check), contentDescription = null) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
