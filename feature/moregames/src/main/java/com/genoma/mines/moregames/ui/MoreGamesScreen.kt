package com.genoma.mines.moregames.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import coil.compose.AsyncImage
import com.genoma.mines.core.theme.MinesPreviews
import com.genoma.mines.core.theme.MinesTheme
import com.genoma.mines.core.ui.components.ScreenSurface
import com.genoma.mines.core.ui.components.ScreenTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MoreGamesScreen(
    playStoreUrl: String = "",
    onPlayClick: () -> Unit = {}
) {
    val listingUrl = canonicalPlayStoreUrl(playStoreUrl)
    ScreenSurface(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            ScreenTopBar(title = "More Games")

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) content@{
                if (listingUrl != null) {
                    key(listingUrl) { FeaturedGame(listingUrl) }
                    return@content
                }

                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.SportsEsports,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(56.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "More games are coming",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "We're building more puzzle games in the same style. " +
                            "Until then, keep your Mines skills sharp.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(onClick = onPlayClick) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Play Mines")
                }
            }
        }
    }
}

@Composable
private fun FeaturedGame(url: String) {
    val uriHandler = LocalUriHandler.current
    val result by produceState<Pair<Boolean, PlayStoreListing?>>(false to null) {
        value = true to withContext(Dispatchers.IO) { fetchPlayStoreListing(url) }
    }
    val (loaded, listing) = result

    if (!loaded) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
    }
    if (listing?.iconUrl != null) {
        AsyncImage(
            model = listing.iconUrl,
            contentDescription = null,
            modifier = Modifier.size(112.dp).clip(RoundedCornerShape(24.dp))
        )
        Spacer(Modifier.height(16.dp))
    }
    if (loaded) {
        Text(
            text = listing?.name ?: "Game preview unavailable",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
    }
    Button(onClick = { uriHandler.openUri(url) }) {
        Text("View on Google Play")
    }
}

@MinesPreviews
@Composable
private fun MoreGamesScreenPreview() {
    MinesTheme {
        MoreGamesScreen()
    }
}
