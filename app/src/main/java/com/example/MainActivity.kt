package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.ApiServerCatalog
import com.example.data.model.ApiToolCatalog
import com.example.data.model.ApiToolId
import com.example.data.model.ToolExecutionState
import com.example.data.network.ResponseParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.ui.components.DeveloperProfileDialog
import com.example.ui.components.EditDisplayNameDialog
import com.example.ui.components.LiveDateTimeBar
import com.example.ui.components.SmoothDecelEasing
import com.example.ui.components.SplashIntroOverlay
import com.example.ui.components.WelcomeNameOverlay
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AudioGapCutterScreen
import com.example.ui.screens.FbProfileViewerScreen
import com.example.ui.screens.MasterDashboardScreen
import com.example.ui.screens.NewsCardStudioScreen
import com.example.ui.screens.NumberLookupHubScreen
import com.example.ui.screens.ScriptSplitterScreen
import com.example.ui.screens.ThumbnailStudioScreen
import com.example.ui.screens.ToolDetailScreen
import com.example.ui.screens.VideoSplitterScreen
import com.example.ui.screens.YouTubeHubScreen
import com.example.ui.theme.SRMasterKitTheme
import com.example.ui.viewmodel.AiChatViewModel
import com.example.ui.viewmodel.AudioGapCutterViewModel
import com.example.ui.viewmodel.DisplayNameState
import com.example.ui.viewmodel.FbProfileViewModel
import com.example.ui.viewmodel.MasterViewModel
import com.example.ui.viewmodel.NewsCardViewModel
import com.example.ui.viewmodel.ScriptSplitterViewModel
import com.example.ui.viewmodel.ThumbnailStudioViewModel
import com.example.ui.viewmodel.VideoSplitterViewModel
import com.example.util.MediaSaver

class MainActivity : ComponentActivity() {
    private var pendingSharedText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        extractSharedText(intent)?.let { pendingSharedText = it }

        enableEdgeToEdge()
        setContent {
            val viewModel: MasterViewModel = viewModel()
            val aiChatViewModel: AiChatViewModel = viewModel()
            val newsCardViewModel: NewsCardViewModel = viewModel()
            val audioGapCutterViewModel: AudioGapCutterViewModel = viewModel()
            val videoSplitterViewModel: VideoSplitterViewModel = viewModel()
            val scriptSplitterViewModel: ScriptSplitterViewModel = viewModel()
            val thumbnailStudioViewModel: ThumbnailStudioViewModel = viewModel()
            val fbProfileViewModel: FbProfileViewModel = viewModel()
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()

            SRMasterKitTheme(darkTheme = isDarkMode) {
                UniqueDlApp(
                    viewModel = viewModel,
                    aiChatViewModel = aiChatViewModel,
                    newsCardViewModel = newsCardViewModel,
                    audioGapCutterViewModel = audioGapCutterViewModel,
                    videoSplitterViewModel = videoSplitterViewModel,
                    scriptSplitterViewModel = scriptSplitterViewModel,
                    thumbnailStudioViewModel = thumbnailStudioViewModel,
                    fbProfileViewModel = fbProfileViewModel,
                    pendingSharedText = pendingSharedText,
                    onConsumeSharedText = { pendingSharedText = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSharedText(intent)?.let { pendingSharedText = it }
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
        return text?.takeIf { it.isNotBlank() }
    }
}

private enum class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DOWNLOAD("download", "Home", Icons.Rounded.Download, Icons.Outlined.Download),
    AI_CHAT("ai_chat", "Chat", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    YOUTUBE("youtube", "YouTube", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle),
    NUMBER_INFO("number_info", "Number", Icons.Rounded.PhoneInTalk, Icons.Outlined.PhoneInTalk)
}

private const val ROUTE_TOOL_DETAIL = "tool/{toolKey}"
private const val ROUTE_NEWS_CARD_STUDIO = "news_card_studio"
private const val ROUTE_AUDIO_GAP_CUTTER = "audio_gap_cutter"
private const val ROUTE_VIDEO_SPLITTER = "video_splitter_studio"
private const val ROUTE_SCRIPT_SPLITTER = "script_splitter_studio"
private const val ROUTE_THUMBNAIL_STUDIO = "thumbnail_studio"
private const val ROUTE_FB_PROFILE_VIEWER = "fb_profile_viewer"

@Composable
private fun UniqueDlApp(
    viewModel: MasterViewModel,
    aiChatViewModel: AiChatViewModel,
    newsCardViewModel: NewsCardViewModel,
    audioGapCutterViewModel: AudioGapCutterViewModel,
    videoSplitterViewModel: VideoSplitterViewModel,
    scriptSplitterViewModel: ScriptSplitterViewModel,
    thumbnailStudioViewModel: ThumbnailStudioViewModel,
    fbProfileViewModel: FbProfileViewModel,
    pendingSharedText: String? = null,
    onConsumeSharedText: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val chatUiState by aiChatViewModel.uiState.collectAsStateWithLifecycle()
    val newsCardUiState by newsCardViewModel.uiState.collectAsStateWithLifecycle()
    val audioCutterUiState by audioGapCutterViewModel.uiState.collectAsStateWithLifecycle()
    val videoSplitterUiState by videoSplitterViewModel.uiState.collectAsStateWithLifecycle()
    val scriptSplitterUiState by scriptSplitterViewModel.uiState.collectAsStateWithLifecycle()
    val thumbnailStudioUiState by thumbnailStudioViewModel.uiState.collectAsStateWithLifecycle()
    val fbProfileUiState by fbProfileViewModel.uiState.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val displayNameState by viewModel.displayNameState.collectAsStateWithLifecycle()
    var showSplash by rememberSaveable { mutableStateOf(pendingSharedText.isNullOrBlank()) }

    // Track foreground active usage duration locally on-device
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(1_000L)
                viewModel.onForegroundSecondTick()
            }
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.flushActiveTime()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.flushActiveTime()
        }
    }

    val userDisplayName = (displayNameState as? DisplayNameState.Saved)?.name

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevel = TopLevelDestination.entries.any { it.route == currentRoute }
    val isOnChat = currentRoute == TopLevelDestination.AI_CHAT.route

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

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

    // Handle incoming "Share to Unique DL" links or phone numbers from other apps
    LaunchedEffect(pendingSharedText, showSplash, currentRoute != null) {
        val shared = pendingSharedText?.trim() ?: return@LaunchedEffect
        if (showSplash) {
            showSplash = false
            return@LaunchedEffect
        }
        if (currentRoute == null) return@LaunchedEffect
        val extractedUrl = ResponseParser.extractFirstUrl(shared)
        val detectedTool = ResponseParser.detectToolFromUrl(extractedUrl ?: shared)
        if (detectedTool != null) {
            val payload = if (detectedTool == ApiToolId.NUMBER_INFO) {
                ResponseParser.extractPhoneNumber(shared) ?: shared
            } else {
                extractedUrl ?: shared
            }
            viewModel.updateToolInput(detectedTool, payload)
            viewModel.executeTool(detectedTool, payload)
            if (detectedTool == ApiToolId.NUMBER_INFO) {
                navigateTopLevel(TopLevelDestination.NUMBER_INFO)
            } else {
                navigateToTool(detectedTool)
            }
        } else {
            aiChatViewModel.updateInput(shared)
            navigateTopLevel(TopLevelDestination.AI_CHAT)
        }
        onConsumeSharedText()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (showSplash) Color(0xFF0A0B0E) else MaterialTheme.colorScheme.background)
    ) {
        AnimatedVisibility(
            visible = !showSplash,
            enter = fadeIn(animationSpec = tween(220, easing = SmoothDecelEasing))
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 720.dp
            // Hide bottom bar while typing in Chat so the composer sits flush right above the keyboard
            val showBottomBar = !useNavRail && isTopLevel && !(isOnChat && isImeVisible)

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                // Apply only top/horizontal safe insets here so IME padding is never double-applied in Chat
                contentWindowInsets = WindowInsets.statusBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                bottomBar = {
                    if (showBottomBar) {
                        StudioBottomTabBar(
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
                            userDisplayName = userDisplayName,
                            isDarkMode = isDarkMode,
                            onEditName = viewModel::openEditNameDialog,
                            onToggleTheme = viewModel::toggleDarkMode,
                            onOpenAbout = viewModel::openDeveloperDialog
                        )

                        Box(modifier = Modifier.weight(1f)) {
                            NavHost(
                                navController = navController,
                                startDestination = TopLevelDestination.DOWNLOAD.route,
                                modifier = Modifier.fillMaxSize(),
                                enterTransition = {
                                    fadeIn(animationSpec = tween(210, easing = SmoothDecelEasing)) +
                                        scaleIn(
                                            initialScale = 0.975f,
                                            animationSpec = tween(210, easing = SmoothDecelEasing)
                                        )
                                },
                                exitTransition = {
                                    fadeOut(animationSpec = tween(140, easing = SmoothDecelEasing))
                                }
                            ) {
                                composable(TopLevelDestination.DOWNLOAD.route) {
                                    MasterDashboardScreen(
                                        uiState = uiState,
                                        userDisplayName = userDisplayName,
                                        onToolClick = navigateToTool,
                                        onQuickDownload = { toolId, link ->
                                            viewModel.updateToolInput(toolId, link)
                                            viewModel.executeTool(toolId, link)
                                            if (toolId == ApiToolId.NUMBER_INFO) {
                                                navigateTopLevel(TopLevelDestination.NUMBER_INFO)
                                            } else {
                                                navigateToTool(toolId)
                                            }
                                        },
                                        onOpenAiChat = {
                                            navigateTopLevel(TopLevelDestination.AI_CHAT)
                                        },
                                        onOpenNumberTab = {
                                            navigateTopLevel(TopLevelDestination.NUMBER_INFO)
                                        },
                                        onOpenNewsCardStudio = {
                                            navController.navigate(ROUTE_NEWS_CARD_STUDIO) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenAudioGapCutter = {
                                            navController.navigate(ROUTE_AUDIO_GAP_CUTTER) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenVideoSplitter = {
                                            navController.navigate(ROUTE_VIDEO_SPLITTER) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenScriptSplitter = {
                                            navController.navigate(ROUTE_SCRIPT_SPLITTER) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenThumbnailStudio = {
                                            thumbnailStudioViewModel.refreshSavedCustomFonts()
                                            thumbnailStudioViewModel.refreshSavedProjects()
                                            navController.navigate(ROUTE_THUMBNAIL_STUDIO) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenFbProfileViewer = {
                                            navController.navigate(ROUTE_FB_PROFILE_VIEWER) {
                                                launchSingleTop = true
                                            }
                                        }
                                    )
                                }

                                composable(TopLevelDestination.AI_CHAT.route) {
                                    AiChatScreen(
                                        uiState = chatUiState,
                                        userDisplayName = userDisplayName,
                                        isImeVisible = isImeVisible,
                                        onInputChange = aiChatViewModel::updateInput,
                                        onSend = { overrideText ->
                                            val candidate = (overrideText ?: chatUiState.inputText).trim()
                                            if (candidate.isNotBlank() && !chatUiState.isBusy) {
                                                viewModel.recordAiChatInteraction()
                                            }
                                            aiChatViewModel.sendMessage(overrideText)
                                        },
                                        onRetry = aiChatViewModel::retryMessage,
                                        onClearChat = aiChatViewModel::clearChat,
                                        onToggleAutoCaption = aiChatViewModel::toggleAutoCaption,
                                        onVideoCaptionAction = { msgId, style ->
                                            if (!chatUiState.isBusy) {
                                                viewModel.recordAiChatInteraction()
                                            }
                                            aiChatViewModel.generateVideoCaptionAction(msgId, style)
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
                                            initialOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(230, easing = SmoothDecelEasing)
                                        ) + fadeIn(animationSpec = tween(190, easing = SmoothDecelEasing))
                                    },
                                    exitTransition = {
                                        fadeOut(animationSpec = tween(130, easing = SmoothDecelEasing))
                                    },
                                    popEnterTransition = {
                                        fadeIn(animationSpec = tween(170, easing = SmoothDecelEasing))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(200, easing = SmoothDecelEasing)
                                        ) + fadeOut(animationSpec = tween(150, easing = SmoothDecelEasing))
                                    }
                                ) { entry ->
                                    val toolKey = entry.arguments?.getString("toolKey")
                                    val toolId = ApiToolId.fromRouteKey(toolKey)
                                    val spec = ApiToolCatalog.getSpec(toolId)
                                    val input = uiState.toolInputs[toolId].orEmpty()
                                    val extra = uiState.toolExtraParams[toolId] ?: spec.defaultExtraParam.orEmpty()
                                    val state = uiState.toolStates[toolId] ?: ToolExecutionState.Idle

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .navigationBarsPadding()
                                            .imePadding()
                                    ) {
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
                                            selectedServerId = uiState.selectedServers[toolId]
                                                ?: ApiServerCatalog.AUTO_SERVER_ID,
                                            onSelectServer = { serverId ->
                                                viewModel.selectServer(toolId, serverId)
                                            },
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

                                composable(
                                    route = ROUTE_NEWS_CARD_STUDIO,
                                    enterTransition = {
                                        slideInHorizontally(
                                            initialOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(230, easing = SmoothDecelEasing)
                                        ) + fadeIn(animationSpec = tween(190, easing = SmoothDecelEasing))
                                    },
                                    exitTransition = {
                                        fadeOut(animationSpec = tween(130, easing = SmoothDecelEasing))
                                    },
                                    popEnterTransition = {
                                        fadeIn(animationSpec = tween(170, easing = SmoothDecelEasing))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(200, easing = SmoothDecelEasing)
                                        ) + fadeOut(animationSpec = tween(150, easing = SmoothDecelEasing))
                                    }
                                ) {
                                    NewsCardStudioScreen(
                                        uiState = newsCardUiState,
                                        onBack = { navController.popBackStack() },
                                        onInputChange = newsCardViewModel::updateInputText,
                                        onTopicModeChange = newsCardViewModel::setTopicMode,
                                        onToggleAutoMix = newsCardViewModel::toggleAutoMixStyle,
                                        onSelectLayout = newsCardViewModel::selectLayout,
                                        onSelectTheme = newsCardViewModel::selectTheme,
                                        onSelectFont = newsCardViewModel::selectFont,
                                        onSelectVisualMode = newsCardViewModel::selectVisualMode,
                                        onSelectAspectRatio = newsCardViewModel::selectAspectRatio,
                                        onShuffleDesign = newsCardViewModel::shuffleDesignInstantly,
                                        onCycleScene = newsCardViewModel::cycleScenicBackdrop,
                                        onGenerate = newsCardViewModel::generateNewsCard,
                                        onRegeneratePhoto = newsCardViewModel::regeneratePhotoOnly,
                                        onHeadlineChange = newsCardViewModel::updateHeadline,
                                        onSubtextChange = newsCardViewModel::updateSubtext,
                                        onCategoryTagChange = newsCardViewModel::updateCategoryTag,
                                        onHighlightWordChange = newsCardViewModel::updateHighlightWord,
                                        onBrandNameChange = newsCardViewModel::updateBrandName,
                                        onSaveToGallery = { newsCardViewModel.saveCardToGallery() },
                                        onShareCard = {
                                            newsCardViewModel.saveAndShareCard { uri, caption ->
                                                MediaSaver.shareImageUri(context, uri, caption)
                                            }
                                        }
                                    )
                                }

                                composable(
                                    route = ROUTE_AUDIO_GAP_CUTTER,
                                    enterTransition = {
                                        slideInHorizontally(
                                            initialOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(230, easing = SmoothDecelEasing)
                                        ) + fadeIn(animationSpec = tween(190, easing = SmoothDecelEasing))
                                    },
                                    exitTransition = {
                                        fadeOut(animationSpec = tween(130, easing = SmoothDecelEasing))
                                    },
                                    popEnterTransition = {
                                        fadeIn(animationSpec = tween(170, easing = SmoothDecelEasing))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(200, easing = SmoothDecelEasing)
                                        ) + fadeOut(animationSpec = tween(150, easing = SmoothDecelEasing))
                                    }
                                ) {
                                    AudioGapCutterScreen(
                                        uiState = audioCutterUiState,
                                        onBack = { navController.popBackStack() },
                                        onPickAudioUri = audioGapCutterViewModel::loadAudioFile,
                                        onApplyPreset = audioGapCutterViewModel::applyPreset,
                                        onThresholdChange = audioGapCutterViewModel::updateThresholdDb,
                                        onMinGapChange = audioGapCutterViewModel::updateMinGapMs,
                                        onPaddingChange = audioGapCutterViewModel::updatePaddingMs,
                                        onExportNameChange = audioGapCutterViewModel::updateExportBaseName,
                                        onSelectFormat = audioGapCutterViewModel::selectExportFormat,
                                        onPreviewModeChange = audioGapCutterViewModel::setPreviewMode,
                                        onTogglePlayback = audioGapCutterViewModel::togglePlayback,
                                        onSeekPlayback = audioGapCutterViewModel::seekPlayback,
                                        onStopPlayback = audioGapCutterViewModel::stopPlayback,
                                        onExportAudio = audioGapCutterViewModel::exportCleanedAudio
                                    )
                                }

                                composable(
                                    route = ROUTE_VIDEO_SPLITTER,
                                    enterTransition = {
                                        slideInHorizontally(
                                            initialOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(230, easing = SmoothDecelEasing)
                                        ) + fadeIn(animationSpec = tween(190, easing = SmoothDecelEasing))
                                    },
                                    exitTransition = {
                                        fadeOut(animationSpec = tween(130, easing = SmoothDecelEasing))
                                    },
                                    popEnterTransition = {
                                        fadeIn(animationSpec = tween(170, easing = SmoothDecelEasing))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(200, easing = SmoothDecelEasing)
                                        ) + fadeOut(animationSpec = tween(150, easing = SmoothDecelEasing))
                                    }
                                ) {
                                    VideoSplitterScreen(
                                        uiState = videoSplitterUiState,
                                        onBack = { navController.popBackStack() },
                                        onPickVideoUri = videoSplitterViewModel::loadVideoUri,
                                        onSelectPart = videoSplitterViewModel::selectPart,
                                        onSelectSplitMode = videoSplitterViewModel::setSplitMode,
                                        onCustomMinutesChange = videoSplitterViewModel::setCustomMinutes,
                                        onToggleSilenceCut = videoSplitterViewModel::toggleSmartSilenceCut,
                                        onToggleGlobalHook = videoSplitterViewModel::toggleGlobalHookIntro,
                                        onSelectHookDuration = videoSplitterViewModel::setHookDurationSec,
                                        onTogglePartHook = videoSplitterViewModel::togglePartHookEnabled,
                                        onUpdatePartHookStart = videoSplitterViewModel::updatePartHookStartMs,
                                        onSelectRatio = videoSplitterViewModel::selectFrameRatio,
                                        onApplyPreset = videoSplitterViewModel::applyFramePreset,
                                        onSelectFont = videoSplitterViewModel::selectFontStyle,
                                        onImportCustomFontUri = videoSplitterViewModel::importCustomFontUri,
                                        onSelectCustomFont = videoSplitterViewModel::selectCustomFont,
                                        onDeleteCustomFont = videoSplitterViewModel::deleteCustomFont,
                                        onSetTopBarColor = videoSplitterViewModel::setTopBarColor,
                                        onSetBottomBarColor = videoSplitterViewModel::setBottomBarColor,
                                        onSetTopTextColor = videoSplitterViewModel::setTopTextColor,
                                        onSetBottomTextColor = videoSplitterViewModel::setBottomTextColor,
                                        onSetBgStyle = videoSplitterViewModel::setBannerBgStyle,
                                        onSetDividerStyle = videoSplitterViewModel::setDividerStyle,
                                        onToggleOutline = videoSplitterViewModel::toggleTextOutline,
                                        onTogglePartBadge = videoSplitterViewModel::togglePartBadge,
                                        onSetPartBadgePosition = videoSplitterViewModel::setPartBadgePosition,
                                        onSetBarHeightScale = videoSplitterViewModel::setBarHeightScale,
                                        onSetTextScale = videoSplitterViewModel::setTextScale,
                                        onSetVideoZoom = videoSplitterViewModel::setVideoZoom,
                                        onSetWatermark = videoSplitterViewModel::setPageWatermark,
                                        onSetWatermarkCorner = videoSplitterViewModel::setWatermarkCorner,
                                        onSetWatermarkColor = videoSplitterViewModel::setWatermarkColor,
                                        onSetWatermarkAlpha = videoSplitterViewModel::setWatermarkAlpha,
                                        onToggleSyncText = videoSplitterViewModel::toggleSyncTextAcrossAllParts,
                                        onUpdateTopText = videoSplitterViewModel::updateActiveTopText,
                                        onUpdateBottomText = videoSplitterViewModel::updateActiveBottomText,
                                        onApplyViralHookTemplate = videoSplitterViewModel::applyViralHookTemplate,
                                        onUpdateBaseName = videoSplitterViewModel::updateOutputBaseName,
                                        onSetPreviewPlayback = videoSplitterViewModel::setPreviewPlayback,
                                        onAnalyzeActivePartAi = videoSplitterViewModel::analyzeActivePartWithAi,
                                        onAnalyzeAllPartsAi = videoSplitterViewModel::analyzeAllPartsWithAi,
                                        onExportSinglePart = videoSplitterViewModel::exportSinglePart,
                                        onExportAllParts = videoSplitterViewModel::exportAllParts,
                                        onCancelExport = videoSplitterViewModel::cancelExport,
                                        onDismissError = videoSplitterViewModel::dismissError
                                    )
                                }

                                composable(
                                    route = ROUTE_SCRIPT_SPLITTER,
                                    enterTransition = {
                                        slideInHorizontally(
                                            initialOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(230, easing = SmoothDecelEasing)
                                        ) + fadeIn(animationSpec = tween(190, easing = SmoothDecelEasing))
                                    },
                                    exitTransition = {
                                        fadeOut(animationSpec = tween(130, easing = SmoothDecelEasing))
                                    },
                                    popEnterTransition = {
                                        fadeIn(animationSpec = tween(170, easing = SmoothDecelEasing))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(200, easing = SmoothDecelEasing)
                                        ) + fadeOut(animationSpec = tween(150, easing = SmoothDecelEasing))
                                    }
                                ) {
                                    ScriptSplitterScreen(
                                        uiState = scriptSplitterUiState,
                                        onBack = { navController.popBackStack() },
                                        onRawScriptChange = scriptSplitterViewModel::updateRawScript,
                                        onPasteAndSplit = scriptSplitterViewModel::pasteFromClipboardAndSplit,
                                        onClearAll = scriptSplitterViewModel::clearAll,
                                        onSplitOffline = { scriptSplitterViewModel.splitScriptOffline() },
                                        onOptimizeWithAi = scriptSplitterViewModel::optimizeCutsWithAi,
                                        onSelectPace = scriptSplitterViewModel::selectVoicePace,
                                        onSelectTargetWords = scriptSplitterViewModel::selectTargetWords,
                                        onSelectMaxWords = scriptSplitterViewModel::selectMaxAllowedWords,
                                        onSelectSpacingStyle = scriptSplitterViewModel::selectSpacingStyle,
                                        onSelectHeaderStyle = scriptSplitterViewModel::selectHeaderStyle,
                                        onToggleIncludeDuration = scriptSplitterViewModel::toggleIncludeDurationInHeader,
                                        onCustomCueWordsChange = scriptSplitterViewModel::updateCustomCueWords,
                                        onNudgePartBoundary = scriptSplitterViewModel::nudgePartStartBoundary,
                                        onTogglePartDone = scriptSplitterViewModel::togglePartDone,
                                        onCopyPart = scriptSplitterViewModel::copySinglePart,
                                        onCopyAllForNotepad = scriptSplitterViewModel::copyAllForNotepad,
                                        onShareAllForNotepad = scriptSplitterViewModel::shareAllForNotepad,
                                        onSaveTxtToDownloads = scriptSplitterViewModel::saveTxtToDownloads,
                                        onDismissError = scriptSplitterViewModel::dismissError
                                    )
                                }

                                composable(
                                    route = ROUTE_THUMBNAIL_STUDIO,
                                    enterTransition = {
                                        slideInHorizontally(
                                            initialOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(230, easing = SmoothDecelEasing)
                                        ) + fadeIn(animationSpec = tween(190, easing = SmoothDecelEasing))
                                    },
                                    exitTransition = {
                                        fadeOut(animationSpec = tween(130, easing = SmoothDecelEasing))
                                    },
                                    popEnterTransition = {
                                        fadeIn(animationSpec = tween(170, easing = SmoothDecelEasing))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(200, easing = SmoothDecelEasing)
                                        ) + fadeOut(animationSpec = tween(150, easing = SmoothDecelEasing))
                                    }
                                ) {
                                    ThumbnailStudioScreen(
                                        uiState = thumbnailStudioUiState,
                                        onBack = { navController.popBackStack() },
                                        onPickPhotoUri = thumbnailStudioViewModel::loadPhotoUri,
                                        onApplyPreset = thumbnailStudioViewModel::applyPreset,
                                        onSelectLayout = thumbnailStudioViewModel::selectLayout,
                                        onPrimaryTextChange = thumbnailStudioViewModel::updatePrimaryText,
                                        onSecondaryTextChange = thumbnailStudioViewModel::updateSecondaryText,
                                        onApplySampleTexts = thumbnailStudioViewModel::applySampleTexts,
                                        onAddExtraLayer = thumbnailStudioViewModel::addExtraTextLayer,
                                        onSelectExtraLayer = thumbnailStudioViewModel::selectExtraTextLayer,
                                        onUpdateExtraLayer = thumbnailStudioViewModel::updateExtraTextLayer,
                                        onMoveExtraLayer = thumbnailStudioViewModel::moveExtraTextLayer,
                                        onDuplicateExtraLayer = thumbnailStudioViewModel::duplicateExtraTextLayer,
                                        onDeleteExtraLayer = thumbnailStudioViewModel::deleteExtraTextLayer,
                                        onSwapColors = thumbnailStudioViewModel::swapPrimarySecondaryColors,
                                        onSelectFont = thumbnailStudioViewModel::selectFont,
                                        onSelectKickerFont = thumbnailStudioViewModel::selectKickerFont,
                                        onImportCustomFontUri = thumbnailStudioViewModel::importCustomFontUri,
                                        onSelectCustomFont = thumbnailStudioViewModel::selectCustomFont,
                                        onDeleteCustomFont = thumbnailStudioViewModel::deleteCustomFont,
                                        onDownloadOnlineFont = thumbnailStudioViewModel::downloadOnlineFont,
                                        onSetBox1Bg = thumbnailStudioViewModel::setBox1BgColor,
                                        onSetBox1Text = thumbnailStudioViewModel::setBox1TextColor,
                                        onSetBox2Bg = thumbnailStudioViewModel::setBox2BgColor,
                                        onSetBox2Text = thumbnailStudioViewModel::setBox2TextColor,
                                        onToggleBorder = thumbnailStudioViewModel::toggleBorder,
                                        onSetBorderColor = thumbnailStudioViewModel::setBorderColor,
                                        onSetBorderThickness = thumbnailStudioViewModel::setBorderThickness,
                                        onToggleOutline = thumbnailStudioViewModel::toggleTextOutline,
                                        onSetOutlineColor = thumbnailStudioViewModel::setTextOutlineColor,
                                        onToggleGlossy3D = thumbnailStudioViewModel::toggleGlossy3D,
                                        onSetShadowIntensity = thumbnailStudioViewModel::setShadowIntensity,
                                        onSetTextScale = thumbnailStudioViewModel::setTextScale,
                                        onSetHeroWordScale = thumbnailStudioViewModel::setHeroWordScale,
                                        onToggleBoxAutoFit = thumbnailStudioViewModel::toggleBoxAutoFit,
                                        onSetManualBoxWidth = thumbnailStudioViewModel::setManualBoxWidthRatio,
                                        onSetBoxHeightScale = thumbnailStudioViewModel::setBoxHeightScale,
                                        onSetBoxPaddingScale = thumbnailStudioViewModel::setBoxPaddingScale,
                                        onSetBoxCornerRadius = thumbnailStudioViewModel::setBoxCornerRadius,
                                        onSetTextPosition = thumbnailStudioViewModel::setTextPosition,
                                        onToggleCornerBadge = thumbnailStudioViewModel::toggleCornerBadge,
                                        onCornerBadgeTopChange = thumbnailStudioViewModel::updateCornerBadgeTop,
                                        onCornerBadgeBottomChange = thumbnailStudioViewModel::updateCornerBadgeBottom,
                                        onCornerBadgeTopColorChange = thumbnailStudioViewModel::setCornerBadgeTopColor,
                                        onSetPhotoZoom = thumbnailStudioViewModel::setPhotoZoom,
                                        onSetPhotoOffset = thumbnailStudioViewModel::setPhotoOffset,
                                        onSetPhotoContrast = thumbnailStudioViewModel::setPhotoContrast,
                                        onSetPhotoSaturation = thumbnailStudioViewModel::setPhotoSaturation,
                                        onSetVignette = thumbnailStudioViewModel::setVignetteIntensity,
                                        onSetWatermarkText = thumbnailStudioViewModel::setWatermarkText,
                                        onSetWatermarkColor = thumbnailStudioViewModel::setWatermarkColor,
                                        onSetWatermarkAlpha = thumbnailStudioViewModel::setWatermarkAlpha,
                                        onProjectTitleChange = thumbnailStudioViewModel::updateActiveProjectTitle,
                                        onSaveProject = { asCopy -> thumbnailStudioViewModel.saveCurrentProject(saveAsNewCopy = asCopy) },
                                        onLoadProject = thumbnailStudioViewModel::loadSavedProject,
                                        onDeleteProject = thumbnailStudioViewModel::deleteSavedProject,
                                        onExportProjectFileToDownloads = { thumbnailStudioViewModel.exportCurrentProjectFileToPhone() },
                                        onExportSavedProjectToDownloads = thumbnailStudioViewModel::exportSavedProjectToPhone,
                                        onImportProjectFileUri = thumbnailStudioViewModel::importProjectFileUri,
                                        onSaveHd = thumbnailStudioViewModel::saveThumbnailToGallery,
                                        onDismissMessages = thumbnailStudioViewModel::dismissMessages
                                    )
                                }

                                composable(
                                    route = ROUTE_FB_PROFILE_VIEWER,
                                    enterTransition = {
                                        slideInHorizontally(
                                            initialOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(230, easing = SmoothDecelEasing)
                                        ) + fadeIn(animationSpec = tween(190, easing = SmoothDecelEasing))
                                    },
                                    exitTransition = {
                                        fadeOut(animationSpec = tween(130, easing = SmoothDecelEasing))
                                    },
                                    popEnterTransition = {
                                        fadeIn(animationSpec = tween(170, easing = SmoothDecelEasing))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(
                                            targetOffsetX = { fullWidth -> fullWidth / 5 },
                                            animationSpec = tween(200, easing = SmoothDecelEasing)
                                        ) + fadeOut(animationSpec = tween(150, easing = SmoothDecelEasing))
                                    }
                                ) {
                                    FbProfileViewerScreen(
                                        uiState = fbProfileUiState,
                                        onBack = { navController.popBackStack() },
                                        onSetMode = fbProfileViewModel::setMode,
                                        onSingleUrlChange = fbProfileViewModel::updateSingleUrl,
                                        onBatchUrlsChange = fbProfileViewModel::updateBatchUrls,
                                        onToggleCookiePanel = fbProfileViewModel::toggleCookiePanel,
                                        onCookieChange = fbProfileViewModel::updateSessionCookie,
                                        onSaveCookie = fbProfileViewModel::saveCookieOnDevice,
                                        onClearCookie = fbProfileViewModel::clearSessionCookie,
                                        onOpenServerDialog = fbProfileViewModel::openServerDialog,
                                        onCloseServerDialog = fbProfileViewModel::closeServerDialog,
                                        onSaveBackendUrl = fbProfileViewModel::saveBackendUrl,
                                        onCheckHealth = { fbProfileViewModel.checkServerHealth() },
                                        onOpenDisclaimer = fbProfileViewModel::openDisclaimerDialog,
                                        onCloseDisclaimer = fbProfileViewModel::closeDisclaimerDialog,
                                        onClearCache = fbProfileViewModel::clearCache,
                                        onDismissNotice = fbProfileViewModel::dismissNotice,
                                        onFetchSingle = fbProfileViewModel::fetchSingleProfile,
                                        onFetchPublicPreview = fbProfileViewModel::fetchDirectPublicPreview,
                                        onFetchBatch = fbProfileViewModel::fetchBatchProfiles,
                                        onOpenBatchDetail = fbProfileViewModel::openBatchItemDetail,
                                        onCloseBatchDetail = fbProfileViewModel::closeBatchItemDetail,
                                        onOpenPhoto = fbProfileViewModel::openFullscreenPhoto,
                                        onClosePhoto = fbProfileViewModel::closeFullscreenPhoto
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }

        // First-launch display name setup shown once after splash until saved
        if (!showSplash && displayNameState is DisplayNameState.Unset) {
            WelcomeNameOverlay(
                onConfirmName = viewModel::saveUserDisplayName
            )
        }

        // Animated Obsidian-Crimson Splash Intro rendered exclusively on cold start
        if (showSplash) {
            SplashIntroOverlay(
                onFinished = { showSplash = false }
            )
        }
    }

    EditDisplayNameDialog(
        visible = uiState.showEditNameDialog,
        currentName = userDisplayName.orEmpty(),
        onDismiss = viewModel::closeEditNameDialog,
        onSave = viewModel::saveUserDisplayName
    )

    DeveloperProfileDialog(
        visible = uiState.showDeveloperDialog,
        isDarkMode = isDarkMode,
        totalExecutions = uiState.totalExecutions,
        onDismiss = viewModel::closeDeveloperDialog,
        onToggleDarkMode = viewModel::toggleDarkMode
    )
}

/**
 * Spring-animated M3 docked navigation bar with Botanical Emerald active indicator pill.
 */
@Composable
private fun StudioBottomTabBar(
    currentRoute: String?,
    onSelect: (TopLevelDestination) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TopLevelDestination.entries.forEach { dest ->
                    val selected = currentRoute == dest.route
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(200, easing = SmoothDecelEasing),
                        label = "nav_pill_color"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(200, easing = SmoothDecelEasing),
                        label = "nav_icon_tint"
                    )
                    val iconScaleState = animateFloatAsState(
                        targetValue = if (selected) 1.09f else 1f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
                        label = "nav_icon_scale"
                    )

                    Surface(
                        onClick = {
                            if (!selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelect(dest)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("nav_item_${dest.route}"),
                        color = Color.Transparent
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = pillColor
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                        tint = contentColor,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer {
                                                val s = iconScaleState.value
                                                scaleX = s
                                                scaleY = s
                                            }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
