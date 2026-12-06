package com.klokchat.api.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.klokchat.api.core.security.AppPreferences
import com.klokchat.api.di.AppContainer
import com.klokchat.api.ui.components.FloatingSubpageTopBar
import com.klokchat.api.ui.components.WatermarkedCanvas
import com.klokchat.api.ui.theme.DangerRed
import kotlinx.coroutines.launch

@Composable
fun MoreScreen(
    container: AppContainer,
    prefs: AppPreferences,
    onDataWiped: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var aboutExpanded by remember { mutableStateOf(true) }
    var showRedeemDialog by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    fun openExternal(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { Toast.makeText(context, "Could not open $url", Toast.LENGTH_SHORT).show() }
    }

    Scaffold(
        topBar = { FloatingSubpageTopBar(title = "More", onBack = onBack) }
    ) { padding ->
        WatermarkedCanvas(watermarkOpacity = prefs.watermarkOpacity, modifier = Modifier.padding(padding)) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item { SectionHeader("PURCHASE & RECOVERY") }
                item {
                    SettingsGroupCard {
                        MoreListRow(
                            icon = Icons.Default.Restore,
                            title = "Restore purchases",
                            onClick = {
                                Toast.makeText(context, "License status: ${prefs.licenseStatus}", Toast.LENGTH_SHORT).show()
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        MoreListRow(
                            icon = Icons.Default.Key,
                            title = "Redeem a license key",
                            onClick = { showRedeemDialog = true }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        MoreListRow(
                            icon = Icons.Default.HelpOutline,
                            title = "Lost your license key?",
                            onClick = {
                                Toast.makeText(context, "Check your purchase receipt email to recover your key.", Toast.LENGTH_LONG).show()
                            }
                        )
                    }
                }

                item { SectionHeader("HELP & ABOUT") }
                item {
                    SettingsGroupCard {
                        MoreListRow(
                            icon = Icons.Default.Feedback,
                            title = "Send feedback",
                            onClick = { showFeedbackDialog = true }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { aboutExpanded = !aboutExpanded }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(20.dp))
                                Text("About", fontWeight = FontWeight.SemiBold)
                            }
                            Icon(
                                if (aboutExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (aboutExpanded) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp)
                            ) {
                                Text(
                                    text = "Developer: Kavin Sharma",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "KLOK CHAT API mobile: open source, self-contained. Your provider keys stay in this device's encrypted Android Keystore; requests go directly to providers.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                UnderlinedLink("GitHub (kavinsharma27/APICHAT)") {
                                    openExternal("https://github.com/kavinsharma27/APICHAT")
                                }
                                UnderlinedLink("klokchat.api") {
                                    openExternal("https://github.com/kavinsharma27/APICHAT")
                                }
                                UnderlinedLink("Terms") {
                                    Toast.makeText(context, "BYOK open-source license terms apply.", Toast.LENGTH_SHORT).show()
                                }
                                UnderlinedLink("Privacy") {
                                    Toast.makeText(context, "Zero server telemetry — all keys & chats stay on this device.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                }

                item { SectionHeader("DEVICE DATA") }
                item {
                    SettingsGroupCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showDeleteDialog = true }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = DangerRed, modifier = Modifier.padding(top = 2.dp))
                                Column {
                                    Text("Delete account and data", color = DangerRed, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "Removes everything from this device: provider keys, chats, analytics, license, sign-in, and settings. There is no server account to delete; all data lives here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showRedeemDialog) {
        var keyInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRedeemDialog = false },
            title = { Text("Redeem a license key") },
            text = {
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    placeholder = { Text("KLOK-XXXX-XXXX-XXXX") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (keyInput.trim().length >= 6) {
                        scope.launch {
                            container.preferences.setLicenseStatus("Pro License Active")
                            Toast.makeText(context, "License key redeemed locally.", Toast.LENGTH_SHORT).show()
                            showRedeemDialog = false
                        }
                    } else {
                        Toast.makeText(context, "Enter a valid license key (6+ characters).", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Redeem") }
            },
            dismissButton = { TextButton(onClick = { showRedeemDialog = false }) { Text("Cancel") } }
        )
    }

    if (showFeedbackDialog) {
        var feedback by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFeedbackDialog = false },
            title = { Text("Send feedback") },
            text = {
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { feedback = it },
                    placeholder = { Text("Report a bug or suggest a provider...") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    Toast.makeText(context, "Thank you for your feedback!", Toast.LENGTH_SHORT).show()
                    showFeedbackDialog = false
                }) { Text("Send") }
            },
            dismissButton = { TextButton(onClick = { showFeedbackDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete account and data?", color = DangerRed) },
            text = {
                Text("This permanently deletes all provider API keys from Android Keystore, local chat history, analytics logs, license, and app preferences on this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            container.keyVault.clearAllKeys()
                            container.preferences.clearAll()
                            container.database.wipeAllUserData()
                            showDeleteDialog = false
                            Toast.makeText(context, "All device data deleted.", Toast.LENGTH_SHORT).show()
                            onDataWiped()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Delete Everything") }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MoreListRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(title, fontWeight = FontWeight.Medium)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun UnderlinedLink(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        textDecoration = TextDecoration.Underline,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    )
}
