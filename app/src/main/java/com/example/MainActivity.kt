package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.components.SplashIntroOverlay
import com.example.ui.components.bounceClick
import com.example.ui.screens.MasterDashboardScreen
import com.example.ui.screens.NumberLookupHubScreen
import com.example.ui.screens.ToolDetailScreen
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
    DOWNLOAD("download", "Download", Icons.Rounded.Download, Icons.Outlined.Download),
    YOUTUBE("youtube", "YouTube", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle),
    NUMBER_INFO("number_info", "Number", Icons.Rounded.PhoneInTalk, Icons.Outlined.PhoneInTalk)
}

private const val ROUTE_TOOL_DETAIL = "tool/{toolKey}"

@Composable
private fun UniqueDlApp(viewModel: MasterViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    var showSplash by rememberSaveable { mutableStateOf(true) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevel = TopLevelDestination.entries.any { it.route == currentRoute }

    val navigateToTool: (ApiToolId) -> Unit = { toolId ->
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

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 720.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavRail && isTopLevel) {
                        FloatingSaasBottomDock(
                            currentRoute = currentRoute,
                            onSelect = navigateTopLevel
                        )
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

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        LiveDateTimeBar(
                            isDarkMode = isDarkMode,
                            onToggleTheme = viewModel::toggleDarkMode,
                            onOpenAbout = viewModel::openDeveloperDialog
                        )

                        Box(modifier = Modifier.weight(1f)) {
                            NavHost(
                                navController = navController,
                                startDestination = TopLevelDestination.DOWNLOAD.route,
                                modifier = Modifier.fillMaxSize(),
                                enterTransition = {
                                    fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing))
                                },
                                exitTransition = {
                                    fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing))
                                }
                            ) {
                                composable(TopLevelDestination.DOWNLOAD.route) {
                                    MasterDashboardScreen(
                                        uiState = uiState,
                                        onToolClick = navigateToTool,
                                        onQuickDownload = { toolId, link ->
                                            viewModel.updateToolInput(toolId, link)
                                            viewModel.executeTool(toolId, link)
                                            navigateToTool(toolId)
                                        },
                                        onOpenNumberTab = {
                                            navigateTopLevel(TopLevelDestination.NUMBER_INFO)
                                        }
                                    )
                                }

                                composable(TopLevelDestination.YOUTUBE.route) {
                                    YouTubeHubScreen(onToolClick = navigateToTool)
                                }

                                composable(TopLevelDestination.NUMBER_INFO.route) {
                                    val numberInput = uiState.toolInputs[ApiToolId.NUMBER_INFO].orEmpty()
                                    val numberState = uiState.toolStates[ApiToolId.NUMBER_INFO] ?: ToolExecutionState.Idle
                                    NumberLookupHubScreen(
                                        inputText = numberInput,
                                        executionState = numberState,
                                        recentRuns = uiState.recentRuns,
                                        onInputChange = { viewModel.updateToolInput(ApiToolId.NUMBER_INFO, it) },
                                        onExecute = { viewModel.executeTool(ApiToolId.NUMBER_INFO) }
                                    )
                                }

                                composable(
                                    route = ROUTE_TOOL_DETAIL,
                                    arguments = listOf(navArgument("toolKey") { type = NavType.StringType }),
                                    enterTransition = {
                                        slideInHorizontally(
                                            initialOffsetX = { fullWidth -> fullWidth / 4 },
                                            animationSpec = tween(220, easing = FastOutSlowInEasing)
                                        ) + fadeIn(animationSpec = tween(220))
                                    },
                                    exitTransition = {
                                        fadeOut(animationSpec = tween(140))
                                    },
                                    popEnterTransition = {
                                        fadeIn(animationSpec = tween(180))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { fullWidth -> fullWidth / 4 },
                                            animationSpec = tween(200, easing = FastOutSlowInEasing)
                                        ) + fadeOut(animationSpec = tween(180))
                                    }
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
                                        onClearResult = { viewModel.clearToolResult(toolId) },
                                        onSwitchTool = { targetTool, link ->
                                            viewModel.updateToolInput(targetTool, link)
                                            viewModel.executeTool(targetTool, link)
                                            navController.navigate("tool/${targetTool.routeKey}") {
                                                popUpTo("tool/${toolId.routeKey}") { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Animated UDL Logo Launch Splash Intro
        SplashIntroOverlay(
            visible = showSplash,
            onFinished = { showSplash = false }
        )
    }

    DeveloperProfileDialog(
        visible = uiState.showDeveloperDialog,
        isDarkMode = isDarkMode,
        totalExecutions = uiState.totalExecutions,
        onDismiss = viewModel::closeDeveloperDialog,
        onToggleDarkMode = viewModel::toggleDarkMode
    )
}

@Composable
private fun FloatingSaasBottomDock(
    currentRoute: String?,
    onSelect: (TopLevelDestination) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TopLevelDestination.entries.forEach { dest ->
                    val selected = currentRoute == dest.route
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(200),
                        label = "dock_pill_bg"
                    )
                    val tintColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(200),
                        label = "dock_tint"
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .bounceClick(scaleDown = 0.94f) { onSelect(dest) }
                            .clip(RoundedCornerShape(16.dp))
                            .background(pillColor)
                            .testTag("nav_item_${dest.route}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = dest.label,
                            tint = tintColor,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = tintColor
                        )
                    }
                }
            }
        }
    }
}
