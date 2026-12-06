package com.klokchat.api.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.klokchat.api.di.AppContainer
import com.klokchat.api.domain.model.AnalyticsEvent
import com.klokchat.api.domain.model.AppMode
import com.klokchat.api.domain.model.Formatters
import com.klokchat.api.domain.model.ModelSpec
import com.klokchat.api.domain.model.ModelTestResult
import com.klokchat.api.domain.model.ModelTier
import com.klokchat.api.domain.model.ProviderProfile
import com.klokchat.api.domain.model.ProviderType
import com.klokchat.api.domain.model.RequestOutcome
import com.klokchat.api.domain.model.RequestSource
import com.klokchat.api.ui.components.FloatingSubpageTopBar
import com.klokchat.api.ui.components.KlokBottomNavBar
import com.klokchat.api.ui.components.MainNavTab
import com.klokchat.api.ui.components.ProviderWebIcon
import com.klokchat.api.ui.components.TierBadge
import com.klokchat.api.ui.components.WatermarkedCanvas
import com.klokchat.api.ui.theme.AnalyticsGreen
import com.klokchat.api.ui.theme.DangerBgDark
import com.klokchat.api.ui.theme.DangerRed
import com.klokchat.api.ui.theme.FreeTierBadgeBg
import com.klokchat.api.ui.theme.FreeTierBadgeText
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelsScreen(
    container: AppContainer,
    activeModelId: String,
    watermarkOpacity: Float,
    onSelectModel: (ModelSpec) -> Unit,
    onNavigateTab: (MainNavTab) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var models by remember { mutableStateOf<List<ModelSpec>>(emptyList()) }
    var profiles by remember { mutableStateOf<List<ProviderProfile>>(emptyList()) }
    var editMode by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    val testResults = remember { mutableStateMapOf<String, ModelTestResult>() }

    suspend fun reload() {
        models = container.database.getModels()
        profiles = container.database.getProfiles()
    }

    LaunchedEffect(Unit) { reload() }

    fun runModelTest(model: ModelSpec) {
        testResults[model.id] = ModelTestResult(isTesting = true, message = "Testing endpoint...")
        scope.launch {
            val profile = profiles.firstOrNull { it.id == model.providerId }
                ?: ProviderProfile(
                    id = model.providerId,
                    name = model.providerId,
                    type = model.providerType,
                    baseUrl = "https://generativelanguage.googleapis.com"
                )
            val key = container.keyVault.getPrimaryKey(profile.id)?.secret
            val res = container.modelProbeClient.probeModel(profile, key, model)
            testResults[model.id] = res
            container.database.logAnalyticsEvent(
                AnalyticsEvent(
                    source = RequestSource.CHAT,
                    outcome = if (res.isSuccess == true) RequestOutcome.SUCCESS else RequestOutcome.FAILED,
                    latencyMs = res.latencyMs ?: 1L
                )
            )
        }
    }

    Scaffold(
        topBar = {
            FloatingSubpageTopBar(
                title = "Models",
                onBack = onBack,
                trailing = {
                    TextButton(onClick = { editMode = !editMode }) {
                        Text(
                            text = if (editMode) "Done" else "Edit",
                            color = if (editMode) DangerRed else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )
        },
        bottomBar = {
            KlokBottomNavBar(current = MainNavTab.MODELS, onSelect = onNavigateTab)
        }
    ) { padding ->
        WatermarkedCanvas(watermarkOpacity = watermarkOpacity, modifier = Modifier.padding(padding)) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${models.size} MODEL(S)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!editMode && models.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { models.forEach { runModelTest(it) } },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Test all")
                                }
                            }
                            FilledTonalButton(
                                onClick = { showAddDialog = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                }

                if (models.isEmpty()) {
                    item {
                        SettingsGroupCard {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text("No models in list", fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Add a custom model or restore the default catalog.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        container.database.restoreDefaultModels()
                                        editMode = false
                                        reload()
                                    }
                                }) {
                                    Text("Restore Default Models")
                                }
                            }
                        }
                    }
                }

                items(models, key = { it.id }) { model ->
                    val isSelected = model.id == activeModelId && !editMode
                    val res = testResults[model.id]
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(enabled = !editMode) { onSelectModel(model) }
                                ) {
                                    ProviderWebIcon(providerId = model.providerId, size = 34.dp)
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = model.displayName,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = model.id,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            TierBadge(model.tier)
                                        }
                                    }
                                }

                                Spacer(Modifier.width(8.dp))

                                if (editMode) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                container.database.deleteModel(model.id)
                                                testResults.remove(model.id)
                                                reload()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = DangerBgDark,
                                            contentColor = DangerRed
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove model", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Remove")
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = { runModelTest(model) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Test model", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Test")
                                    }
                                }
                            }

                            if (res != null) {
                                val bg = when {
                                    res.isTesting -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    res.isSuccess == true -> FreeTierBadgeBg
                                    else -> DangerBgDark
                                }
                                val fg = when {
                                    res.isTesting -> MaterialTheme.colorScheme.primary
                                    res.isSuccess == true -> FreeTierBadgeText
                                    else -> DangerRed
                                }
                                val prefix = when {
                                    res.isTesting -> "◌"
                                    res.isSuccess == true -> "✓"
                                    else -> "✕"
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = bg,
                                    border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$prefix ${res.message}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (res.isTesting) "..." else Formatters.formatLatency(res.latencyMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var providerExpanded by remember { mutableStateOf(false) }
        var selectedProfile by remember(profiles) { mutableStateOf(profiles.firstOrNull { it.isActive } ?: profiles.firstOrNull()) }
        var modelIdInput by remember { mutableStateOf("") }
        var modelNameInput by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Model") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = providerExpanded,
                        onExpandedChange = { providerExpanded = !providerExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedProfile?.name ?: "Select Provider",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Provider") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = providerExpanded,
                            onDismissRequest = { providerExpanded = false }
                        ) {
                            profiles.forEach { prof ->
                                DropdownMenuItem(
                                    text = { Text(prof.name) },
                                    onClick = {
                                        selectedProfile = prof
                                        providerExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = modelIdInput,
                        onValueChange = { modelIdInput = it },
                        label = { Text("Model ID") },
                        placeholder = { Text("e.g. meta/llama-3.3-70b-instruct") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modelNameInput,
                        onValueChange = { modelNameInput = it },
                        label = { Text("Display Name") },
                        placeholder = { Text("e.g. Llama 3.3 70B") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = modelIdInput.trim()
                        val prof = selectedProfile
                        if (id.isNotBlank() && prof != null) {
                            scope.launch {
                                container.database.upsertModel(
                                    ModelSpec(
                                        id = id,
                                        displayName = modelNameInput.trim().ifBlank { id },
                                        providerId = prof.id,
                                        providerType = prof.type,
                                        tier = ModelTier.FREE,
                                        supportedModes = setOf(AppMode.CHAT, AppMode.CODE),
                                        notes = "Added by user"
                                    )
                                )
                                reload()
                                showAddDialog = false
                            }
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}
