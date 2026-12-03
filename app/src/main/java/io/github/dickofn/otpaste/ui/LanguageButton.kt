package io.github.dickofn.otpaste.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.dickofn.otpaste.R

/** Picker choices: null follows the phone. Labels for the three languages are endonyms. */
private val languageChoices: List<Pair<String?, Int>> = listOf(
    null to R.string.language_system,
    "en" to R.string.language_en,
    "id" to R.string.language_id,
    "zh" to R.string.language_zh,
)

/**
 * The language control in the top bar, shown in both states. The globe icon lets someone who cannot
 * read the current language still find it.
 */
@Composable
fun LanguageButton(currentTag: String?, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = languageChoices.firstOrNull { it.first == currentTag } ?: languageChoices.first()
    val language = stringResource(R.string.language)
    Box {
        TextButton(onClick = { open = true }) {
            Icon(
                painter = painterResource(R.drawable.ic_language),
                contentDescription = language,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(current.second))
            Icon(painterResource(R.drawable.ic_arrow_drop_down), contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for ((tag, label) in languageChoices) {
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        open = false
                        if (tag != currentTag) onPick(tag)
                    },
                    trailingIcon = if (tag == currentTag) {
                        { Icon(painterResource(R.drawable.ic_check), contentDescription = null) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
