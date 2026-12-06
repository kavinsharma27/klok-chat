package com.klokchat.api.ui.live

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.res.painterResource
import com.klokchat.api.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.klokchat.api.core.audio.LiveAudioEngine
import com.klokchat.api.di.AppContainer
import com.klokchat.api.ui.theme.OledBackground
import kotlinx.coroutines.launch

@Composable
fun LiveSessionScreen(
    container: AppContainer,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val audioEngine = remember { LiveAudioEngine() }

    var statusText by remember { mutableStateOf("KLOK CHAT Live — Tap Mic to start") }
    var isMuted by remember { mutableStateOf(false) }
    var isActive by remember { mutableStateOf(false) }
    var translateMode by remember { mutableStateOf(false) }
    var sourceLang by remember { mutableStateOf("English") }
    var targetLang by remember { mutableStateOf("Tamil") }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            statusText = "Microphone permission required for Live Voice"
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val activeProfile = container.database.getProfiles().firstOrNull { it.isActive }
            val key = activeProfile?.let { container.keyVault.getDecryptedKeys(it.id).firstOrNull()?.secret }
            if (key == null) {
                statusText = "Add a Gemini API key in Settings first"
                return@launch
            }
            isActive = true
            container.liveClient.connect(
                apiKey = key,
                translateMode = translateMode,
                sourceLang = sourceLang,
                targetLang = targetLang,
                onStatus = { statusText = it },
                onAudioBase64 = { audioEngine.playPcmBase64(it) },
                onTextDelta = {},
                onError = { statusText = it }
            )
            audioEngine.startCapture(scope) { pcmBase64 ->
                if (!isMuted) container.liveClient.sendAudioChunkBase64(pcmBase64)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioEngine.stop()
            container.liveClient.disconnect()
        }
    }

    Surface(color = OledBackground, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(statusText, color = Color.White, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = translateMode,
                        onClick = { translateMode = !translateMode },
                        label = { Text("Live Translate") }
                    )
                    if (translateMode) {
                        Text("$sourceLang → $targetLang", color = Color.LightGray)
                        IconButton(onClick = {
                            val tmp = sourceLang
                            sourceLang = targetLang
                            targetLang = tmp
                        }) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = "Swap languages", tint = Color.White)
                        }
                    }
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(180.dp)
                    .clip(CircleShape)
                    .background(if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color(0xFF1E232D))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(id = R.drawable.klok_chat_mark),
                        contentDescription = "KLOK CHAT Live",
                        modifier = Modifier.size(84.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isActive) (if (isMuted) "MUTED" else "LIVE") else "READY",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = {
                        if (!isActive) {
                            micPermission.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            isMuted = !isMuted
                        }
                    },
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Microphone"
                    )
                }

                FilledIconButton(
                    onClick = {
                        audioEngine.stop()
                        container.liveClient.disconnect()
                        onClose()
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFD93025)),
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = "End live session", tint = Color.White)
                }
            }
        }
    }
}
