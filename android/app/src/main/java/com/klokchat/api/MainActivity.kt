package com.klokchat.api

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.klokchat.api.core.security.AppPreferences
import com.klokchat.api.ui.chat.ChatScreen
import com.klokchat.api.ui.chat.ChatViewModel
import com.klokchat.api.ui.components.MainNavTab
import com.klokchat.api.ui.live.LiveSessionScreen
import com.klokchat.api.ui.settings.AddProviderScreen
import com.klokchat.api.ui.settings.AnalyticsScreen
import com.klokchat.api.ui.settings.ModelsScreen
import com.klokchat.api.ui.settings.MoreScreen
import com.klokchat.api.ui.settings.PersonaManagerScreen
import com.klokchat.api.ui.settings.ProvidersScreen
import com.klokchat.api.ui.settings.SettingsHomeScreen
import com.klokchat.api.ui.theme.KlokChatTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as KlokChatApplication).container
        val sharedPayload = extractShareIntent(intent)

        setContent {
            val prefs by container.preferences.preferencesFlow.collectAsState(initial = AppPreferences())

            KlokChatTheme(
                darkTheme = prefs.darkTheme,
                dynamicColor = prefs.dynamicColor
            ) {
                val navController = rememberNavController()
                val chatViewModel = remember { ChatViewModel(applicationContext, container) }
                val chatState by chatViewModel.uiState.collectAsState()

                LaunchedEffect(sharedPayload) {
                    if (sharedPayload.first != null || sharedPayload.second.isNotEmpty()) {
                        chatViewModel.ingestSharedContent(sharedPayload.first, sharedPayload.second)
                    }
                }

                fun navigateBottomTab(tab: MainNavTab) {
                    val target = when (tab) {
                        MainNavTab.CHAT -> "chat"
                        MainNavTab.MODELS -> "models"
                        MainNavTab.ANALYTICS -> "analytics"
                        MainNavTab.SETTINGS -> "settings"
                    }
                    if (target == "chat") chatViewModel.refreshWorkspace()
                    navController.navigate(target) {
                        popUpTo("chat") { inclusive = (target == "chat") }
                        launchSingleTop = true
                    }
                }

                NavHost(navController = navController, startDestination = "chat") {
                    composable("chat") {
                        ChatScreen(
                            viewModel = chatViewModel,
                            watermarkOpacity = prefs.watermarkOpacity,
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenProviders = { navController.navigate("providers") },
                            onOpenModels = { navController.navigate("models") },
                            onOpenAnalytics = { navController.navigate("analytics") },
                            onOpenMore = { navController.navigate("more") },
                            onOpenPersonas = { navController.navigate("personas") },
                            onOpenLive = { navController.navigate("live") }
                        )
                    }
                    composable("settings") {
                        SettingsHomeScreen(
                            container = container,
                            prefs = prefs,
                            onBackToChat = {
                                chatViewModel.refreshWorkspace()
                                navController.popBackStack("chat", inclusive = false)
                            },
                            onOpenProviders = { navController.navigate("providers") },
                            onOpenAddProvider = { presetId ->
                                val route = if (presetId != null) "add_provider?presetId=$presetId" else "add_provider"
                                navController.navigate(route)
                            },
                            onOpenModels = { navController.navigate("models") },
                            onOpenAnalytics = { navController.navigate("analytics") },
                            onOpenPersonas = { navController.navigate("personas") },
                            onOpenMore = { navController.navigate("more") }
                        )
                    }
                    composable("providers") {
                        ProvidersScreen(
                            container = container,
                            watermarkOpacity = prefs.watermarkOpacity,
                            onBack = {
                                chatViewModel.refreshWorkspace()
                                navController.popBackStack()
                            },
                            onAddOrEditProvider = { presetId ->
                                val route = if (presetId != null) "add_provider?presetId=$presetId" else "add_provider"
                                navController.navigate(route)
                            }
                        )
                    }
                    composable(
                        route = "add_provider?presetId={presetId}",
                        arguments = listOf(navArgument("presetId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        })
                    ) { entry ->
                        AddProviderScreen(
                            container = container,
                            initialPresetId = entry.arguments?.getString("presetId"),
                            watermarkOpacity = prefs.watermarkOpacity,
                            onSaved = {
                                chatViewModel.refreshWorkspace()
                                navController.popBackStack()
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("models") {
                        ModelsScreen(
                            container = container,
                            activeModelId = chatState.selectedModel.id,
                            watermarkOpacity = prefs.watermarkOpacity,
                            onSelectModel = { model ->
                                chatViewModel.selectModel(model)
                                navController.navigate("chat") {
                                    popUpTo("chat") { inclusive = true }
                                }
                            },
                            onNavigateTab = ::navigateBottomTab,
                            onBack = {
                                chatViewModel.refreshWorkspace()
                                navController.popBackStack()
                            }
                        )
                    }
                    composable("analytics") {
                        AnalyticsScreen(
                            container = container,
                            watermarkOpacity = prefs.watermarkOpacity,
                            onNavigateTab = ::navigateBottomTab,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("more") {
                        MoreScreen(
                            container = container,
                            prefs = prefs,
                            onDataWiped = {
                                chatViewModel.refreshWorkspace()
                                navController.navigate("chat") {
                                    popUpTo("chat") { inclusive = true }
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("personas") {
                        PersonaManagerScreen(
                            container = container,
                            watermarkOpacity = prefs.watermarkOpacity,
                            onSelectPersona = chatViewModel::selectPersona,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("live") {
                        LiveSessionScreen(
                            container = container,
                            onClose = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    private fun extractShareIntent(intent: Intent?): Pair<String?, List<Uri>> {
        if (intent == null) return null to emptyList()
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                text to listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                null to (uris ?: emptyList())
            }
            else -> null to emptyList()
        }
    }
}
