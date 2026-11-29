package com.music.bitchord.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.ui.icons.SfIcons

/** Gold for a chosen star, dim grey for one not yet chosen. */
private val GoldStar = Color(0xFFFFB300)
private val UnratedStar = Color(0xFF8A8A8A)

/**
 * Star rating dialog, exactly like 1.9.44's "Rate SHORTY PLAY".
 *
 * Title, then the "How is SHORTY PLAY working for you? Tap a star to rate
 * it." line, then five stars that start as outlines — tapping one fills it
 * and every star before it gold. "Not now" dismisses, "Submit" sends the
 * chosen count to [onSubmit]. Used both by the Settings row and by the
 * app-open auto-prompt.
 */
@Composable
fun RateDialog(
    onSubmit: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedStars by remember { mutableStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate SHORTY PLAY") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "How is SHORTY PLAY working for you? Tap a star to rate it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    (1..5).forEach { star ->
                        Icon(
                            imageVector = if (star <= selectedStars) SfIcons.StarFill else SfIcons.Star,
                            contentDescription = null,
                            tint = if (star <= selectedStars) GoldStar else UnratedStar,
                            modifier = Modifier
                                .size(32.dp)
                                .clickable { selectedStars = star },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (selectedStars > 0) onSubmit(selectedStars) },
                enabled = selectedStars > 0,
            ) {
                Text(stringResource(R.string.submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Not now")
            }
        },
    )
}
