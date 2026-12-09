package com.genoma.mines.life.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.genoma.mines.life.R

@Composable
fun EmptyLivesToast(
    visible: Boolean,
    recoveryAd: LifeRecoveryAdUi?,
    onWatchAd: () -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
    ) {
        Snackbar(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
            action = {
                recoveryAd?.let { ad ->
                    TextButton(onClick = onWatchAd, enabled = visible && ad.enabled) {
                        Text(ad.label, color = if (ad.enabled) SnackbarDefaults.actionColor else SnackbarDefaults.contentColor)
                    }
                }
            },
            dismissAction = {
                IconButton(onClick = onDismiss, enabled = visible) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.dismiss_life_prompt))
                }
            }
        ) {
            Text(stringResource(R.string.empty_lives_prompt))
        }
    }
}
