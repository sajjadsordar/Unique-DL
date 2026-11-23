package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.ApiToolCatalog
import com.example.data.model.ApiToolId
import com.example.data.model.ToolExecutionState
import com.example.ui.components.DeveloperProfileDialog
import com.example.ui.components.LiveDateTimeBar
import com.example.ui.components.SecretCodeDialog
import com.example.ui.components.SponsoredAdFullScreenOverlay
import com.example.ui.screens.MasterDashboardScreen
import com.example.ui.screens.SocialHubScreen
import com.example.ui.screens.ToolDetailScreen
import com.example.ui.screens.UtilitiesHubScreen
import com.example.ui.screens.YouTubeHubScreen
import com.example.ui.theme.SRMasterKitTheme
import com.example.ui.viewmodel.MasterViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MasterViewModel = viewModel()
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()

            SRMasterKitTheme(darkTheme = isDarkMode) {
                UniqueDlApp(viewModel = viewModel)
            }
        }
    }
}

private enum class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Master", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    YOUTUBE("youtube", "YouTube", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle),
    SOCIAL("social", "Social", Icons.Rounded.Download, Icons.Outlined.Download),
    UTILITIES("utilities", "Lookup", Icons.Rounded.PhoneInTalk, Icons.Outlined.PhoneInTalk)
}

private const val ROUTE_TOOL_DETAIL = "tool/{toolKey}"

@Composable
private fun UniqueDlApp(viewModel: MasterViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isAdFreeUnlocked by viewModel.isAdFreeUnlocked.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevel = TopLevelDestination.entries.any { it.route == currentRoute }

    val navigateToTool: (ApiToolId) -> Unit = { toolId ->
        // Trigger cooldown-controlled sponsored ad automatically when opening a tool
        viewModel.triggerAdIfReady()
        navController.navigate("tool/${toolId.routeKey}") {
            launchSingleTop = true
        }
    }

    val navigateTopLevel: (TopLevelDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 720.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail && isTopLevel) {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        TopLevelDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest) },
                                modifier = Modifier.testTag("nav_item_${dest.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && isTopLevel) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TopLevelDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Live Date, Day & Time bar always visible at the top
                    LiveDateTimeBar(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp)
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = TopLevelDestination.HOME.route,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(TopLevelDestination.HOME.route) {
                                MasterDashboardScreen(
                                    uiState = uiState,
                                    isAdFreeUnlocked = isAdFreeUnlocked,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onCategorySelect = viewModel::selectCategory,
                                    onToolClick = navigateToTool,
                                    onSmartPasteDetected = { toolId, text ->
                                        viewModel.updateToolInput(toolId, text)
                                        navigateToTool(toolId)
                                    },
                                    onOpenDeveloperDialog = viewModel::openDeveloperDialog,
                                    onOpenSecretDialog = viewModel::openSecretDialog
                                )
                            }

                            composable(TopLevelDestination.YOUTUBE.route) {
                                YouTubeHubScreen(onToolClick = navigateToTool)
                            }

                            composable(TopLevelDestination.SOCIAL.route) {
                                SocialHubScreen(onToolClick = navigateToTool)
                            }

                            composable(TopLevelDestination.UTILITIES.route) {
                                UtilitiesHubScreen(
                                    recentRuns = uiState.recentRuns,
                                    onToolClick = navigateToTool
                                )
                            }

                            composable(
                                route = ROUTE_TOOL_DETAIL,
                                arguments = listOf(navArgument("toolKey") { type = NavType.StringType })
                            ) { entry ->
                                val toolKey = entry.arguments?.getString("toolKey")
                                val toolId = ApiToolId.fromRouteKey(toolKey)
                                val spec = ApiToolCatalog.getSpec(toolId)
                                val input = uiState.toolInputs[toolId].orEmpty()
                                val extra = uiState.toolExtraParams[toolId] ?: spec.defaultExtraParam.orEmpty()
                                val state = uiState.toolStates[toolId] ?: ToolExecutionState.Idle

                                ToolDetailScreen(
                                    toolId = toolId,
                                    inputText = input,
                                    extraParamText = extra,
                                    executionState = state,
                                    onBack = { navController.popBackStack() },
                                    onInputChange = { viewModel.updateToolInput(toolId, it) },
                                    onExtraParamChange = { viewModel.updateToolExtraParam(toolId, it) },
                                    onExecute = { viewModel.executeTool(toolId) },
                                    onClearResult = { viewModel.clearToolResult(toolId) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Secret VIP Code Modal (Code: SR+LOVE)
    SecretCodeDialog(
        visible = uiState.showSecretDialog,
        isAdFreeUnlocked = isAdFreeUnlocked,
        errorMessage = uiState.secretCodeError,
        justUnlocked = uiState.secretJustUnlocked,
        onDismiss = viewModel::closeSecretDialog,
        onSubmitCode = viewModel::verifySecretCode,
        onLockAdFree = viewModel::lockAdFreeMode
    )

    // Developer Profile & Settings Dialog (Sajjad Sordar)
    DeveloperProfileDialog(
        visible = uiState.showDeveloperDialog,
        isAdFreeUnlocked = isAdFreeUnlocked,
        isDarkMode = isDarkMode,
        totalExecutions = uiState.totalExecutions,
        onDismiss = viewModel::closeDeveloperDialog,
        onToggleDarkMode = viewModel::toggleDarkMode,
        onOpenSecretAccess = viewModel::openSecretDialog
    )

    // Cooldown-controlled Full-Screen Sponsored Ad Overlay (disabled completely when SR+LOVE is unlocked)
    SponsoredAdFullScreenOverlay(
        visible = uiState.showSponsoredAdOverlay && !isAdFreeUnlocked,
        onBackDismiss = viewModel::dismissSponsoredAdOverlay,
        onOpenSecretCode = viewModel::openSecretDialog
    )
}
