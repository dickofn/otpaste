package io.github.dickofn.otpaste.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.dickofn.otpaste.R

/** "First open": the two permission steps, plus the restricted-settings help when spec 4.3 applies. */
@Composable
fun SetupScreen(
    state: PermissionState,
    onAllowSms: () -> Unit,
    onAllowNotifications: () -> Unit,
    onOpenAppInfo: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Text(
            text = stringResource(if (state.stepsLeft == 1) R.string.setup_title_one else R.string.setup_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        SetupStep(number = 1, title = stringResource(R.string.perm_sms), done = state.sms, onAllow = onAllowSms)
        SetupStep(
            number = 2,
            title = stringResource(R.string.perm_notif),
            done = state.notifications,
            onAllow = onAllowNotifications,
        )
        if (state.showRestrictedHelp) RestrictedHelp(onOpenAppInfo)
    }
}

@Composable
private fun SetupStep(number: Int, title: String, done: Boolean, onAllow: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        StepBadge(number, done)
        Column(
            modifier = Modifier.weight(1f).padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (!done) {
                Button(onClick = onAllow) { Text(stringResource(R.string.allow)) }
            }
        }
    }
}

/** The step number in a ring while pending, a filled check once granted. */
@Composable
private fun StepBadge(number: Int, done: Boolean) {
    val colors = MaterialTheme.colorScheme
    val shape = CircleShape
    val modifier = Modifier.size(32.dp).let {
        if (done) it.background(colors.primary, shape) else it.border(2.dp, colors.primary, shape)
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (done) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = stringResource(R.string.step_done),
                tint = colors.onPrimary,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.titleSmall,
                color = colors.primary,
            )
        }
    }
}

@Composable
private fun RestrictedHelp(onOpenAppInfo: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.restricted_help), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onOpenAppInfo) { Text(stringResource(R.string.open_app_info)) }
        }
    }
}
