package com.klokchat.api.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.svg.SvgDecoder
import com.klokchat.api.domain.model.ProviderPresetCatalog

/**
 * Renders the original official AI provider icon directly from the web
 * (@lobehub/icons-static-svg across jsDelivr -> unpkg -> npmmirror -> official domain favicon),
 * with a crisp high-contrast circular backdrop and offline monogram fallback.
 */
@Composable
fun ProviderWebIcon(
    providerId: String,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val meta = remember(providerId) { ProviderPresetCatalog.findById(providerId) }

    val urls = remember(providerId) {
        if (meta == null) emptyList()
        else buildList {
            add("https://cdn.jsdelivr.net/npm/@lobehub/icons-static-svg@latest/icons/${meta.iconSlug}.svg")
            add("https://unpkg.com/@lobehub/icons-static-svg@latest/icons/${meta.iconSlug}.svg")
            add("https://registry.npmmirror.com/@lobehub/icons-static-svg/latest/files/icons/${meta.iconSlug}.svg")
            meta.fallbackIconSlug?.let {
                add("https://cdn.jsdelivr.net/npm/@lobehub/icons-static-svg@latest/icons/$it.svg")
            }
            add("https://www.google.com/s2/favicons?domain=${meta.domain}&sz=128")
        }
    }

    val svgImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components { add(SvgDecoder.Factory()) }
            .build()
    }

    var attemptIndex by remember(providerId) { mutableIntStateOf(0) }
    val bgTint = remember(providerId) {
        when (providerId) {
            "google" -> Color(0xFFEEF6FF)
            "anthropic" -> Color(0xFFFFF3EC)
            "nvidia" -> Color(0xFFF2FAE9)
            "deepseek" -> Color(0xFFEEF4FF)
            "qwen" -> Color(0xFFF3F0FF)
            "mistral" -> Color(0xFFFFF7ED)
            else -> Color.White
        }
    }

    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = bgTint,
        border = BorderStroke(1.dp, Color(0x4794A3B8)),
        shadowElevation = 2.dp
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(bgTint)
                .padding((size.value * 0.16f).dp)
        ) {
            if (urls.isNotEmpty() && attemptIndex < urls.size) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(urls[attemptIndex])
                        .build(),
                    imageLoader = svgImageLoader,
                    contentDescription = meta?.name ?: providerId,
                    contentScale = ContentScale.Fit,
                    onError = { attemptIndex++ },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = meta?.abbr ?: "API",
                    color = Color(0xFF0F172A),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (size <= 24.dp) 8.sp else 11.sp
                )
            }
        }
    }
}
