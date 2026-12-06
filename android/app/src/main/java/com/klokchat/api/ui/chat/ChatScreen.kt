package com.klokchat.api.ui.chat

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.klokchat.api.R
import com.klokchat.api.core.export.ParsedCodeBlock
import com.klokchat.api.core.export.ProjectZipExporter
import com.klokchat.api.domain.model.AppMode
import com.klokchat.api.domain.model.ChatMessage
import com.klokchat.api.domain.model.Formatters
import com.klokchat.api.domain.model.MessageRole
import com.klokchat.api.domain.model.ThinkingLevel
import com.klokchat.api.ui.components.CodeBlockCard
import com.klokchat.api.ui.components.GeneratedImageCard
import com.klokchat.api.ui.components.GeneratedVideoCard
import com.klokchat.api.ui.components.GroundingCitationsRow
import com.klokchat.api.ui.components.KlokBottomNavBar
import com.klokchat.api.ui.components.MainNavTab
import com.klokchat.api.ui.components.ProviderWebIcon
import com.klokchat.api.ui.components.TierBadge
import com.klokchat.api.ui.components.WatermarkedCanvas
import com.klokchat.api.ui.components.WebPreviewSandboxDialog
import com.klokchat.api.ui.theme.AnalyticsGreen
import com.klokchat.api.ui.theme.DangerRed
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    watermarkOpacity: Float,
    onOpenSettings: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenPersonas: () -> Unit,
    onOpenLive: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var showModelSheet by remember { mutableStateOf(false) }
    var sandboxHtml by remember { mutableStateOf<String?>(null) }
    var pendingZipBlocks by remember { mutableStateOf<List<ParsedCodeBlock>>(emptyList()) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) viewModel.addAttachments(uris)
    }

    val zipExporterLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { destUri ->
        if (destUri != null && pendingZipBlocks.isNotEmpty()) {
            scope.launch {
                val ok = ProjectZipExporter.writeZipToUri(context, destUri, pendingZipBlocks)
                viewModel.showBanner(if (ok) "Exported project ZIP successfully" else "Could not export ZIP")
                pendingZipBlocks = emptyList()
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.klok_chat_mark),
                            contentDescription = "KLOK CHAT",
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("KLOK CHAT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = {
                        viewModel.startNewSession()
                        scope.launch { drawerState.close() }
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "New Chat")
                        Text("New")
                    }
                }

                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::updateOfflineSearch,
                    placeholder = { Text("Search your chats offline...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                )
                Spacer(Modifier.height(10.dp))

                if (state.searchQuery.isNotBlank()) {
                    Text(
                        "Matches",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    state.searchResults.forEach { (sid, snippet) ->
                        NavigationDrawerItem(
                            label = { Text(snippet, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            selected = sid == state.activeSessionId,
                            onClick = {
                                viewModel.openSession(sid)
                                scope.launch { drawerState.close() }
                            }
                        )
                    }
                } else {
                    Text(
                        "RECENT CHATS (TIME • MODEL • LATENCY)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    state.sessions.take(8).forEach { session ->
                        NavigationDrawerItem(
                            label = {
                                Column {
                                    Text(session.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val metaParts = buildList {
                                        add(Formatters.formatTimestamp(session.updatedAtMillis))
                                        if (session.lastModelId.isNotBlank()) add(session.lastModelId)
                                        if (session.lastLatencyMs != null) add(Formatters.formatLatency(session.lastLatencyMs))
                                    }.joinToString(" • ")
                                    Text(
                                        text = metaParts,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            selected = session.id == state.activeSessionId,
                            onClick = {
                                viewModel.openSession(session.id)
                                scope.launch { drawerState.close() }
                            }
                        )
                    }
                }

                Spacer(Modifier.weight(1f))
                HorizontalDivider()
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Dns, contentDescription = null) },
                    label = { Text("Providers") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; onOpenProviders() }
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Layers, contentDescription = null) },
                    label = { Text("Models & Latency Test") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; onOpenModels() }
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                    label = { Text("Analytics") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; onOpenAnalytics() }
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    label = { Text("Personas") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; onOpenPersonas() }
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("App Settings") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; onOpenSettings() }
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Info, contentDescription = null) },
                    label = { Text("More & About") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; onOpenMore() }
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    },
                    title = {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.clickable { showModelSheet = true }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(start = 5.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                ProviderWebIcon(
                                    providerId = state.selectedModel.providerId,
                                    size = 22.dp
                                )
                                Text(
                                    text = state.selectedModel.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(116.dp)
                                )
                                TierBadge(state.selectedModel.tier)
                            }
                        }
                    },
                    actions = {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .clickable(onClick = onOpenSettings)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Settings", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                )
            },
            bottomBar = {
                KlokBottomNavBar(
                    current = MainNavTab.CHAT,
                    onSelect = { tab ->
                        when (tab) {
                            MainNavTab.CHAT -> Unit
                            MainNavTab.MODELS -> onOpenModels()
                            MainNavTab.ANALYTICS -> onOpenAnalytics()
                            MainNavTab.SETTINGS -> onOpenSettings()
                        }
                    }
                )
            }
        ) { innerPadding ->
            WatermarkedCanvas(
                watermarkOpacity = watermarkOpacity,
                subtle = state.messages.isEmpty(),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Mode Strip (Chat, Code, Image, Video, Live + Search Grounding — NO Maps option)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.activeMode == mode,
                                onClick = {
                                    if (mode == AppMode.LIVE) onOpenLive() else viewModel.selectMode(mode)
                                },
                                label = { Text(mode.label) }
                            )
                        }
                        FilterChip(
                            selected = state.enableSearchGrounding,
                            onClick = viewModel::toggleSearchGrounding,
                            label = { Text("Search") }
                        )
                    }

                    // Inline status/error banner
                    state.bannerMessage?.let { msg ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = viewModel::dismissBanner, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Message List or Welcome Hero
                    if (state.messages.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.klok_chat_logo),
                                contentDescription = "KLOK CHAT API",
                                modifier = Modifier
                                    .fillMaxWidth(0.68f)
                                    .height(140.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Chat • Code • 4K Image • Video • Files • Live",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AssistChip(onClick = onOpenProviders, label = { Text("Providers") })
                                AssistChip(onClick = onOpenModels, label = { Text("Test Models") })
                                AssistChip(onClick = onOpenAnalytics, label = { Text("Analytics") })
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.messages, key = { it.id }) { msg ->
                                MessageRow(
                                    msg = msg,
                                    onRunPreview = { html -> sandboxHtml = html },
                                    onCodeCopied = { name -> viewModel.showBanner("Copied $name to clipboard") },
                                    onExportZip = { blocks ->
                                        pendingZipBlocks = blocks
                                        zipExporterLauncher.launch("klokchat_project.zip")
                                    },
                                    onSaveImage = viewModel::saveImageToGallery,
                                    onSaveVideo = viewModel::saveVideoToGallery
                                )
                            }
                        }
                    }

                    // Contextual Mode Parameter Strip
                    ModeParamStrip(state = state, viewModel = viewModel)

                    // Pending Attachments Preview
                    if (state.pendingAttachments.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.pendingAttachments.forEach { att ->
                                AssistChip(
                                    onClick = { viewModel.removeAttachment(att.id) },
                                    label = {
                                        val sizeMb = String.format(java.util.Locale.US, "%.1fMB", att.sizeBytes / (1024.0 * 1024.0))
                                        val route = if (att.requiresFilesApi) "Files API" else "Inline"
                                        Text("${att.displayName.take(18)} ($sizeMb • $route)")
                                    },
                                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp)) }
                                )
                            }
                        }
                    }

                    // Bottom Composer Row
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(onClick = { filePicker.launch(arrayOf("*/*")) }) {
                                Icon(Icons.Default.AttachFile, contentDescription = "Attach file")
                            }
                            OutlinedTextField(
                                value = state.composerText,
                                onValueChange = viewModel::onComposerTextChanged,
                                placeholder = { Text("Ask KLOK CHAT...") },
                                maxLines = 4,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.weight(1f)
                            )
                            FilledIconButton(
                                onClick = {
                                    if (state.isStreaming) viewModel.stopStreaming() else viewModel.sendPrompt()
                                }
                            ) {
                                Icon(
                                    imageVector = if (state.isStreaming) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                                    contentDescription = if (state.isStreaming) "Stop" else "Send"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showModelSheet) {
        ModalBottomSheet(onDismissRequest = { showModelSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Select Model", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showModelSheet = false; onOpenModels() }) {
                        Text("Test & Edit Models")
                    }
                }
                state.models.forEach { m ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (m.id == state.selectedModel.id) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (m.id == state.selectedModel.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.selectModel(m)
                                showModelSheet = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                ProviderWebIcon(providerId = m.providerId, size = 28.dp)
                                Column {
                                    Text(m.displayName, fontWeight = FontWeight.SemiBold)
                                    Text(m.id, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            TierBadge(m.tier)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    sandboxHtml?.let { html ->
        WebPreviewSandboxDialog(htmlContent = html, onDismiss = { sandboxHtml = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageRow(
    msg: ChatMessage,
    onRunPreview: (String) -> Unit,
    onCodeCopied: (String) -> Unit,
    onExportZip: (List<ParsedCodeBlock>) -> Unit,
    onSaveImage: (String) -> Unit,
    onSaveVideo: (String) -> Unit
) {
    val isUser = msg.role == MessageRole.USER
    var thinkingExpanded by remember(msg.id) { mutableStateOf(false) }

    if (isUser) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(0.86f)
            ) {
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = Formatters.formatTimestamp(msg.timestampMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (msg.thinkingText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { thinkingExpanded = !thinkingExpanded }
            ) {
                Column(Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Thinking", style = MaterialTheme.typography.labelSmall, color = AnalyticsGreen, fontWeight = FontWeight.Bold)
                        Icon(
                            if (thinkingExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (thinkingExpanded) {
                        Spacer(Modifier.height(6.dp))
                        Text(msg.thinkingText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Parse fenced code blocks vs prose so every code output gets Copy to Clipboard + HTML Preview
        val blocks = remember(msg.text) { ProjectZipExporter.extractCodeBlocks(msg.text) }
        val plainText = remember(msg.text) {
            msg.text.replace(Regex("""```[a-zA-Z0-9_+\-.]*\s*
[\s\S]*?```"""), "").trim()
        }

        if (plainText.isNotBlank()) {
            Text(
                text = plainText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (msg.isError) DangerRed else MaterialTheme.colorScheme.onBackground
            )
        }

        blocks.forEach { block ->
            CodeBlockCard(
                block = block,
                onRunPreview = onRunPreview,
                onCopied = onCodeCopied
            )
        }

        if (blocks.size >= 2) {
            TextButton(onClick = { onExportZip(blocks) }) {
                Icon(Icons.Default.FolderZip, contentDescription = "Export ZIP")
                Spacer(Modifier.width(6.dp))
                Text("Export ${blocks.size} files as ZIP")
            }
        }

        msg.imageLocalPath?.let { path ->
            GeneratedImageCard(localPath = path, onSaveToGallery = { onSaveImage(path) })
        }

        if (msg.videoUrl != null || msg.videoJobId != null) {
            GeneratedVideoCard(
                videoUrl = msg.videoUrl,
                statusLabel = msg.videoStatusLabel,
                onSaveMp4 = onSaveVideo
            )
        }

        GroundingCitationsRow(sources = msg.citations)

        // Per-Chat Metadata Footer under every AI message: Time • Model • Latency
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(top = 2.dp)
        ) {
            ChatMetaPill(
                icon = Icons.Default.AccessTime,
                label = Formatters.formatTimestamp(msg.timestampMillis),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (msg.modelId.isNotBlank()) {
                ChatMetaPill(
                    icon = Icons.Default.Memory,
                    label = msg.modelId,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            if (msg.latencyMs != null) {
                ChatMetaPill(
                    icon = Icons.Default.Bolt,
                    label = Formatters.formatLatency(msg.latencyMs),
                    tint = if (msg.isError) DangerRed else AnalyticsGreen
                )
            }
        }
    }
}

@Composable
private fun ChatMetaPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint, fontSize = 10.sp)
        }
    }
}

@Composable
private fun ModeParamStrip(state: ChatUiState, viewModel: ChatViewModel) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when (state.activeMode) {
            AppMode.IMAGE -> {
                Text("Size:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf("1K", "2K", "4K").forEach { res ->
                    FilterChip(
                        selected = state.imageConfig.resolution == res,
                        onClick = { viewModel.updateImageConfig { it.copy(resolution = res) } },
                        label = { Text(res) }
                    )
                }
                Text("Ratio:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf("1:1", "16:9", "9:16", "9:20").forEach { ratio ->
                    FilterChip(
                        selected = state.imageConfig.aspectRatio == ratio,
                        onClick = { viewModel.updateImageConfig { it.copy(aspectRatio = ratio) } },
                        label = { Text(ratio) }
                    )
                }
            }
            AppMode.VIDEO -> {
                val cfg = state.videoConfig
                Text("Keyframes (10s cap)", style = MaterialTheme.typography.labelSmall)
                Switch(
                    checked = cfg.isKeyframeInterpolation,
                    onCheckedChange = { enabled ->
                        viewModel.updateVideoConfig {
                            if (enabled) it.copy(startKeyframeUri = "keyframe_start", endKeyframeUri = "keyframe_end")
                            else it.copy(startKeyframeUri = null, endKeyframeUri = null)
                        }
                    }
                )
                Slider(
                    value = cfg.durationSeconds.toFloat(),
                    onValueChange = { secs -> viewModel.updateVideoConfig { it.copy(durationSeconds = secs.toInt()) } },
                    valueRange = 3f..cfg.maxAllowedSeconds.toFloat(),
                    modifier = Modifier.width(120.dp)
                )
                Text("${cfg.durationSeconds}s / ${cfg.maxAllowedSeconds}s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            else -> {
                Text("Thinking:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ThinkingLevel.entries.forEach { lvl ->
                    FilterChip(
                        selected = state.thinkingLevel == lvl,
                        onClick = { viewModel.selectThinkingLevel(lvl) },
                        label = { Text(lvl.label) }
                    )
                }
            }
        }
    }
}
