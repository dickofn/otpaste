package io.github.dickofn.otpaste.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.dickofn.otpaste.BuildConfig
import io.github.dickofn.otpaste.R

/** The update slot at the bottom of the home state. Task 6 adds the check and the download. */
@Composable
fun UpdateSection() {
    Text(
        text = stringResource(R.string.version, BuildConfig.VERSION_NAME),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
