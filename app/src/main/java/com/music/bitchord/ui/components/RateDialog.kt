package com.music.bitchord.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
 * Star rating dialog, like 1.9.44's "Rate SHORTY PLAY".
 *
 * Five tappable stars (starts at 5); Submit hands the chosen count to
 * [onSubmit], Cancel / dismiss calls [onDismiss] without submitting.
 * Used both by the Settings row and by the app-open auto-prompt.
 */
@Composable
fun RateDialog(
    onSubmit: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedStars by remember { mutableStateOf(5) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate SHORTY PLAY") },
        text = {
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                (1..5).forEach { star ->
                    Icon(
                        imageVector = if (star <= selectedStars) SfIcons.StarFill else SfIcons.Star,
                        contentDescription = null,
                        // Gold for chosen stars, dim grey for the rest. The
                        // theme primary is white in dark mode, which made the
                        // stars look plain white — 1.9.44's are gold.
                        tint = if (star <= selectedStars) GoldStar else UnratedStar,
                        modifier = Modifier
                            .size(36.dp)
                            .clickable { selectedStars = star },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(selectedStars) }) {
                Text(stringResource(R.string.submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
