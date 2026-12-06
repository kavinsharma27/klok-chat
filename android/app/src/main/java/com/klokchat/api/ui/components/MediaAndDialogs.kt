package com.klokchat.api.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.klokchat.api.domain.model.GroundingSource
import com.klokchat.api.domain.model.ModelTier
import com.klokchat.api.ui.theme.FreeTierBadgeBg
import com.klokchat.api.ui.theme.FreeTierBadgeText
import com.klokchat.api.ui.theme.PaidTierBadgeBg
import com.klokchat.api.ui.theme.PaidTierBadgeText
import java.io.File

@Composable
fun TierBadge(tier: ModelTier) {
    val bg = if (tier == ModelTier.FREE) FreeTierBadgeBg else PaidTierBadgeBg
    val fg = if (tier == ModelTier.FREE) FreeTierBadgeText else PaidTierBadgeText
    Surface(color = bg, shape = RoundedCornerShape(999.dp)) {
        Text(
            text = if (tier == ModelTier.FREE) "FREE" else "PAID",
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun GeneratedImageCard(
    localPath: String,
    onSaveToGallery: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column {
            AsyncImage(
                model = File(localPath),
                contentDescription = "Generated image",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onSaveToGallery) {
                    Icon(Icons.Default.Download, contentDescription = "Save to gallery")
                    Spacer(Modifier.width(6.dp))
                    Text("Save to Gallery")
                }
            }
        }
    }
}

@Composable
fun GeneratedVideoCard(
    videoUrl: String?,
    statusLabel: String?,
    onSaveMp4: (String) -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            if (videoUrl.isNullOrBlank()) {
                Text(statusLabel ?: "Generating video via Interactions API...", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                val player = remember(videoUrl) {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(videoUrl))
                        prepare()
                    }
                }
                DisposableEffect(player) {
                    onDispose { player.release() }
                }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onSaveMp4(videoUrl) }) {
                        Icon(Icons.Default.Download, contentDescription = "Save MP4")
                        Spacer(Modifier.width(4.dp))
                        Text("Save MP4")
                    }
                }
            }
        }
    }
}

@Composable
fun GroundingCitationsRow(sources: List<GroundingSource>) {
    if (sources.isEmpty()) return
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        sources.forEach { src ->
            AssistChip(
                onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url))) }
                },
                leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                label = { Text(src.title.take(28)) }
            )
        }
    }
}
