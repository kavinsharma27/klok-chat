package com.klokchat.api.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.klokchat.api.R
import com.klokchat.api.core.security.AppPreferences
import com.klokchat.api.di.AppContainer
import com.klokchat.api.domain.model.AnalyticsRange
import com.klokchat.api.domain.model.AppMode
import com.klokchat.api.domain.model.ModelSpec
import com.klokchat.api.domain.model.ModelTier
import com.klokchat.api.domain.model.Persona
import com.klokchat.api.domain.model.ProviderPresetCatalog
import com.klokchat.api.domain.model.ProviderProfile
import com.klokchat.api.domain.model.ProviderType
import com.klokchat.api.ui.components.FloatingSubpageTopBar
import com.klokchat.api.ui.components.KlokBottomNavBar
import com.klokchat.api.ui.components.MainNavTab
import com.klokchat.api.ui.components.ProviderWebIcon
import com.klokchat.api.ui.components.TierBadge
import com.klokchat.api.ui.components.WatermarkedCanvas
import com.klokchat.api.ui.theme.AnalyticsGreen
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun SettingsHomeScreen(
    container: AppContainer,
    prefs: AppPreferences,
    onBackToChat: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenAddProvider: (String?) -> Unit,
    onOpenModels: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenPersonas: () -> Unit,
    onOpenMore: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var activeProfile by remember { mutableStateOf<ProviderProfile?>(null) }
    var configuredKeyCount by remember { mutableStateOf(0) }
    var modelCount by remember { mutableStateOf(0) }
    var analyticsRequests by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        val profiles = container.database.getProfiles()
        activeProfile = profiles.firstOrNull { it.isActive } ?: profiles.firstOrNull()
        configuredKeyCount = profiles.count { container.keyVault.getKeyMetas(it.id).isNotEmpty() }
        modelCount = container.database.getModels().size
        analyticsRequests = container.database.getAnalyticsSnapshot(AnalyticsRange.DAYS_7).totalRequests
    }

    Scaffold(
        topBar = { FloatingSubpageTopBar(title = "Settings", onBack = onBackToChat) },
        bottomBar = {
            KlokBottomNavBar(
                current = MainNavTab.SETTINGS,
                onSelect = { tab ->
                    when (tab) {
                        MainNavTab.CHAT -> onBackToChat()
                        MainNavTab.MODELS -> onOpenModels()
                        MainNavTab.ANALYTICS -> onOpenAnalytics()
                        MainNavTab.SETTINGS -> Unit
                    }
                }
            )
        }
    ) { padding ->
        WatermarkedCanvas(
            watermarkOpacity = prefs.watermarkOpacity,
            modifier = Modifier.padding(padding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.klok_chat_mark),
                                contentDescription = "KLOK CHAT",
                                modifier = Modifier.size(40.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text("KLOK CHAT API", fontWeight = FontWeight.Bold)
                                Text(
                                    "${activeProfile?.name ?: "Google AI Studio"} • $configuredKeyCount key(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TierBadge(if (activeProfile?.hasPaidBilling == true) ModelTier.PAID else ModelTier.FREE)
                        }
                    }
                }

                item { SectionHeader("1. AI PROVIDERS & MODELS") }

                item {
                    SettingsGroupCard {
                        SettingsActionRow(
                            leading = { ProviderWebIcon(providerId = activeProfile?.id ?: "google", size = 34.dp) },
                            title = "Providers",
                            subtitle = "${activeProfile?.name ?: "Google AI Studio"} • 9 presets",
                            onClick = onOpenProviders
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        SettingsActionRow(
                            leading = { IconBadge(Icons.Default.Layers, AnalyticsGreen) },
                            title = "Models",
                            subtitle = "$modelCount models • Test latency & edit list",
                            onClick = onOpenModels
                        )
                        Button(
                            onClick = { onOpenAddProvider(null) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Provider / Custom Endpoint")
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        SettingsSwitchRow(
                            icon = Icons.Default.CreditCard,
                            tint = Color(0xFFFFC266),
                            title = "Paid Billing Enabled",
                            subtitle = "Unlock 4K Image, Video & Search Grounding",
                            checked = activeProfile?.hasPaidBilling == true,
                            onCheckedChange = { checked ->
                                val current = activeProfile ?: return@SettingsSwitchRow
                                val updated = current.copy(hasPaidBilling = checked)
                                activeProfile = updated
                                scope.launch { container.database.upsertProfile(updated) }
                            }
                        )
                    }
                }

                item { SectionHeader("2. ANALYTICS & APPEARANCE") }

                item {
                    SettingsGroupCard {
                        SettingsActionRow(
                            leading = { IconBadge(Icons.Default.BarChart, AnalyticsGreen) },
                            title = "Analytics",
                            subtitle = "$analyticsRequests requests (7d) • On-device usage",
                            onClick = onOpenAnalytics
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        SettingsSwitchRow(
                            icon = Icons.Default.DarkMode,
                            tint = MaterialTheme.colorScheme.primary,
                            title = "OLED Dark Theme",
                            subtitle = "Switch OLED Navy Dark / Clean Light",
                            checked = prefs.darkTheme,
                            onCheckedChange = { scope.launch { container.preferences.setDarkTheme(it) } }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        SettingsSwitchRow(
                            icon = Icons.Default.Palette,
                            tint = MaterialTheme.colorScheme.primary,
                            title = "Material You Dynamic Color",
                            subtitle = "Android 12+ adaptive wallpaper tint",
                            checked = prefs.dynamicColor,
                            onCheckedChange = { scope.launch { container.preferences.setDynamicColor(it) } }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Background Logo Opacity", fontWeight = FontWeight.SemiBold)
                                Text("Subtle watermark behind app canvas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                "${(prefs.watermarkOpacity * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = prefs.watermarkOpacity,
                            onValueChange = { v -> scope.launch { container.preferences.setWatermarkOpacity(v) } },
                            valueRange = 0.03f..0.18f
                        )
                    }
                }

                item { SectionHeader("3. WORKSPACE, RECOVERY & MORE") }

                item {
                    SettingsGroupCard {
                        SettingsActionRow(
                            leading = { IconBadge(Icons.Default.Person, MaterialTheme.colorScheme.primary) },
                            title = "Custom Personas",
                            subtitle = "Manage system prompts",
                            onClick = onOpenPersonas
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        SettingsActionRow(
                            leading = { IconBadge(Icons.Default.Info, MaterialTheme.colorScheme.primary) },
                            title = "More (Recovery, About & Data)",
                            subtitle = "Developer Kavin Sharma • License • Wipe device",
                            onClick = onOpenMore
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProvidersScreen(
    container: AppContainer,
    watermarkOpacity: Float,
    onBack: () -> Unit,
    onAddOrEditProvider: (String?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var profiles by remember { mutableStateOf<List<ProviderProfile>>(emptyList()) }
    var keyPreviews by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        val loaded = container.database.getProfiles()
        val masks = mutableMapOf<String, String>()
        loaded.forEach { p ->
            container.keyVault.getKeyMetas(p.id).firstOrNull()?.let { masks[p.id] = it.maskedPreview }
        }
        profiles = loaded
        keyPreviews = masks
    }

    LaunchedEffect(Unit) { reload() }

    Scaffold(
        topBar = { FloatingSubpageTopBar(title = "Providers", onBack = onBack) }
    ) { padding ->
        WatermarkedCanvas(watermarkOpacity = watermarkOpacity, modifier = Modifier.padding(padding)) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                statusBanner?.let { msg ->
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(10.dp))
                        }
                    }
                }

                items(profiles, key = { it.id }) { profile ->
                    val mask = keyPreviews[profile.id]
                    val hasKey = !mask.isNullOrBlank()
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (profile.isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, if (profile.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!hasKey) {
                                    onAddOrEditProvider(profile.id)
                                } else {
                                    scope.launch {
                                        container.database.setActiveProfile(profile.id)
                                        reload()
                                        statusBanner = "Switched active provider to ${profile.name}"
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                ProviderWebIcon(providerId = profile.id, size = 36.dp)
                                Column {
                                    Text(profile.name, fontWeight = FontWeight.SemiBold)
                                    if (hasKey) {
                                        Text(mask!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (profile.isActive) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            "Active",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (hasKey) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("key set", style = MaterialTheme.typography.labelSmall, color = AnalyticsGreen, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.width(2.dp))
                                        Icon(Icons.Default.Check, contentDescription = null, tint = AnalyticsGreen, modifier = Modifier.size(14.dp))
                                    }
                                } else {
                                    TextButton(onClick = { onAddOrEditProvider(profile.id) }) {
                                        Text("add key", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        OutlinedButton(
                            onClick = { onAddOrEditProvider(null) },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add custom endpoint", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddProviderScreen(
    container: AppContainer,
    initialPresetId: String?,
    watermarkOpacity: Float,
    onSaved: () -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val initialPreset = remember(initialPresetId) { initialPresetId?.let { ProviderPresetCatalog.findById(it) } }

    var selectedPresetId by remember { mutableStateOf(initialPreset?.id) }
    var label by remember { mutableStateOf(initialPreset?.name ?: "") }
    var baseUrl by remember { mutableStateOf(initialPreset?.baseUrl ?: "") }
    var apiKey by remember { mutableStateOf("") }
    var showKeyPlain by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = { FloatingSubpageTopBar(title = "Add provider", onBack = onBack) }
    ) { padding ->
        WatermarkedCanvas(watermarkOpacity = watermarkOpacity, modifier = Modifier.padding(padding).imePadding()) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                errorMessage?.let { err ->
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(err, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(10.dp))
                        }
                    }
                }

                item {
                    SettingsGroupCard {
                        Text("PRESETS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        ProviderPresetCatalog.addScreenOrder.forEach { preset ->
                            val isSelected = selectedPresetId == preset.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedPresetId = preset.id
                                        label = preset.name
                                        baseUrl = preset.baseUrl
                                        errorMessage = null
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                                ) {
                                    ProviderWebIcon(providerId = preset.id, size = 34.dp)
                                    Text(preset.name, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }

                item {
                    SettingsGroupCard {
                        Text("Label", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it; errorMessage = null },
                            placeholder = { Text("e.g. My OpenRouter") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(4.dp))
                        Text("Base URL", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it; errorMessage = null },
                            placeholder = { Text("https://api.example.com/v1") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = if (selectedPresetId == "google") "Google AI Studio native Gemini endpoint" else "must end in /v1",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(4.dp))
                        Text("API key", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it; errorMessage = null },
                            placeholder = { Text(if (selectedPresetId == "google") "AIzaSy..." else "sk-...") },
                            singleLine = true,
                            visualTransformation = if (showKeyPlain) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKeyPlain = !showKeyPlain }) {
                                    Icon(
                                        imageVector = if (showKeyPlain) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    Button(
                        onClick = {
                            val cleanLabel = label.trim()
                            val cleanUrl = baseUrl.trim().trimEnd('/')
                            val cleanKey = apiKey.trim()
                            when {
                                cleanLabel.isBlank() -> errorMessage = "Please enter a Label (e.g. My OpenRouter)."
                                !cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://") ->
                                    errorMessage = "Base URL must start with https://"
                                selectedPresetId != "google" && !cleanUrl.endsWith("/v1") ->
                                    errorMessage = "Base URL must end in /v1"
                                cleanKey.length < 6 -> errorMessage = "Enter a valid API key (6+ characters)."
                                else -> {
                                    scope.launch {
                                        val isGoogle = selectedPresetId == "google"
                                        val profileId = selectedPresetId ?: "custom_${UUID.randomUUID().toString().take(8)}"
                                        val preset = selectedPresetId?.let { ProviderPresetCatalog.findById(it) }
                                        val profile = ProviderProfile(
                                            id = profileId,
                                            name = cleanLabel,
                                            type = if (isGoogle) ProviderType.GEMINI_NATIVE else ProviderType.OPENAI_COMPATIBLE,
                                            baseUrl = cleanUrl,
                                            customModelId = preset?.defaultModelId ?: "custom-model",
                                            hasPaidBilling = false,
                                            isActive = true
                                        )
                                        runCatching { container.database.upsertProfile(profile) }
                                        val saved = runCatching { container.keyVault.setKey(profileId, cleanLabel, cleanKey) }.isSuccess
                                        if (!saved) {
                                            errorMessage = "Could not store the API key securely. Please try again."
                                            return@launch
                                        }
                                        if (preset == null) {
                                            container.database.upsertModel(
                                                ModelSpec(
                                                    id = "custom-${profileId}",
                                                    displayName = "$cleanLabel Model",
                                                    providerId = profileId,
                                                    providerType = ProviderType.OPENAI_COMPATIBLE,
                                                    tier = ModelTier.FREE,
                                                    supportedModes = setOf(AppMode.CHAT, AppMode.CODE),
                                                    notes = cleanUrl
                                                )
                                            )
                                        }
                                        onSaved()
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun PersonaManagerScreen(
    container: AppContainer,
    watermarkOpacity: Float,
    onSelectPersona: (Persona) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var personas by remember { mutableStateOf<List<Persona>>(emptyList()) }
    var newTitle by remember { mutableStateOf("") }
    var newPrompt by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { personas = container.database.getPersonas() }

    Scaffold(
        topBar = { FloatingSubpageTopBar(title = "Custom Personas", onBack = onBack) }
    ) { padding ->
        WatermarkedCanvas(watermarkOpacity = watermarkOpacity, modifier = Modifier.padding(padding)) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(personas, key = { it.id }) { p ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPersona(p); onBack() }
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(p.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            Text(p.systemPrompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                item {
                    SettingsGroupCard {
                        Text("Create Persona", fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            label = { Text("Persona Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newPrompt,
                            onValueChange = { newPrompt = it },
                            label = { Text("System Prompt") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (newTitle.isNotBlank() && newPrompt.isNotBlank()) {
                                    scope.launch {
                                        val created = Persona(title = newTitle.trim(), systemPrompt = newPrompt.trim())
                                        container.database.upsertPersona(created)
                                        personas = container.database.getPersonas()
                                        newTitle = ""
                                        newPrompt = ""
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Persona")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
internal fun SettingsGroupCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
    }
}

@Composable
internal fun IconBadge(icon: ImageVector, tint: Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.size(34.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun SettingsActionRow(
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            leading()
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            IconBadge(icon, tint)
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
