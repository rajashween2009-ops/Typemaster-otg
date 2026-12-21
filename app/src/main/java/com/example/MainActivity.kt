package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LessonsScreen
import com.example.ui.screens.PracticeScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TypingSessionScreen
import com.example.ui.theme.TypeMasterTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.TypeMasterViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: TypeMasterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            TypeMasterTheme(themeMode = settings.themeMode) {
                TypeMasterApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TypeMasterApp(viewModel: TypeMasterViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val keyboardState by viewModel.keyboardState.collectAsStateWithLifecycle()
    val dashboardStats by viewModel.dashboardStats.collectAsStateWithLifecycle()
    val unlockedLesson by viewModel.unlockedThroughLesson.collectAsStateWithLifecycle()
    val draftSession by viewModel.draftSession.collectAsStateWithLifecycle()
    val paragraphs by viewModel.paragraphs.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val lessonProgress by viewModel.lessonProgress.collectAsStateWithLifecycle()
    val keyStats by viewModel.keyStats.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()

    var practiceInitialSubTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(statusMsg) {
        statusMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // Zero-permission SAF Export / Import Launchers
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val data = viewModel.exportJson()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(data.toByteArray()) }
                }.onSuccess {
                    viewModel.showMessage("JSON backup exported successfully.")
                }.onFailure {
                    viewModel.showMessage("Could not save JSON backup.")
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val data = viewModel.exportCsv()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(data.toByteArray()) }
                }.onSuccess {
                    viewModel.showMessage("CSV report exported successfully.")
                }.onFailure {
                    viewModel.showMessage("Could not save CSV report.")
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { raw ->
                if (raw != null) viewModel.importJson(raw)
            }.onFailure {
                viewModel.showMessage("Could not read selected file.")
            }
        }
    }

    when (val current = screen) {
        is AppScreen.Typing -> {
            TypingSessionScreen(
                config = current.config,
                resumeDraft = current.resumeDraft,
                settings = settings,
                keyboardState = keyboardState,
                soundFeedback = viewModel.soundFeedback,
                onRetryKeyboard = viewModel::refreshKeyboardDetection,
                onToggleSound = { viewModel.updateSettings { it.copy(soundEnabled = !it.soundEnabled) } },
                onToggleKeyboardGuide = { viewModel.updateSettings { it.copy(showKeyboardGuide = !it.showKeyboardGuide) } },
                onSaveDraft = viewModel::saveDraft,
                onExit = viewModel::navigateBackToMain,
                onComplete = { wpm, rawWpm, acc, errs, chars, secs, kAttempts, kErrors ->
                    viewModel.completeSession(current.config, wpm, rawWpm, acc, errs, chars, secs, kAttempts, kErrors)
                },
            )
        }

        is AppScreen.Result -> {
            ResultScreen(
                result = current.result,
                onRetry = { viewModel.retrySession(current.lastConfig) },
                onNext = { viewModel.startNextFromResult(current.result) },
                onHome = viewModel::navigateBackToMain,
            )
        }

        is AppScreen.Settings -> {
            SettingsScreen(
                settings = settings,
                onUpdate = viewModel::updateSettings,
                onExportJson = { exportJsonLauncher.launch("typemaster-backup.json") },
                onExportCsv = { exportCsvLauncher.launch("typemaster-sessions.csv") },
                onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                onResetProgress = viewModel::resetAllProgress,
                onBack = viewModel::navigateBackToMain,
            )
        }

        is AppScreen.Main -> {
            val navItems = listOf(
                Triple("Home", Icons.Filled.Home, Icons.Outlined.Home),
                Triple("Lessons", Icons.Filled.School, Icons.Outlined.School),
                Triple("Practice", Icons.Filled.Keyboard, Icons.Outlined.Keyboard),
                Triple("Reports", Icons.Filled.BarChart, Icons.Outlined.BarChart),
            )
            val topTitle = when (selectedTab) {
                0 -> "TypeMaster OTG"
                1 -> "Lessons"
                2 -> "Practice Library"
                else -> "Progress & Reports"
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = topTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            actions = {
                                IconButton(
                                    onClick = viewModel::openSettings,
                                    modifier = Modifier.testTag("open_settings_button"),
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                            ),
                        )
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(windowInsets = WindowInsets.navigationBars) {
                                navItems.forEachIndexed { idx, (label, filled, outlined) ->
                                    NavigationBarItem(
                                        selected = selectedTab == idx,
                                        onClick = { viewModel.selectTab(idx) },
                                        icon = {
                                            Icon(if (selectedTab == idx) filled else outlined, contentDescription = label)
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("nav_${label.lowercase()}"),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail {
                                navItems.forEachIndexed { idx, (label, filled, outlined) ->
                                    NavigationRailItem(
                                        selected = selectedTab == idx,
                                        onClick = { viewModel.selectTab(idx) },
                                        icon = {
                                            Icon(if (selectedTab == idx) filled else outlined, contentDescription = label)
                                        },
                                        label = { Text(label) },
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (selectedTab) {
                                0 -> HomeScreen(
                                    stats = dashboardStats,
                                    keyboardState = keyboardState,
                                    unlockedLesson = unlockedLesson,
                                    draftSession = draftSession,
                                    onRetryKeyboard = viewModel::refreshKeyboardDetection,
                                    onContinueLesson = viewModel::startLesson,
                                    onOpenLessonsTab = { viewModel.selectTab(1) },
                                    onStartRandomParagraph = { viewModel.startRandomParagraph() },
                                    onStartRandomStory = viewModel::startRandomStory,
                                    onStartTimedTest = viewModel::startTimedTest,
                                    onStartErrorDrill = viewModel::startErrorDrill,
                                    onOpenCustomText = {
                                        practiceInitialSubTab = 3
                                        viewModel.selectTab(2)
                                    },
                                    onStartPlacementTest = viewModel::startPlacementTest,
                                    onResumeDraft = viewModel::resumeDraftSession,
                                    onDiscardDraft = viewModel::discardDraft,
                                )

                                1 -> LessonsScreen(
                                    progressList = lessonProgress,
                                    unlockedThroughLesson = unlockedLesson,
                                    onStartLesson = viewModel::startLesson,
                                    onStartPlacementTest = viewModel::startPlacementTest,
                                )

                                2 -> PracticeScreen(
                                    paragraphs = paragraphs,
                                    stories = stories,
                                    initialSubTab = practiceInitialSubTab,
                                    onStartParagraph = viewModel::startParagraph,
                                    onRandomParagraph = viewModel::startRandomParagraph,
                                    onStartStory = viewModel::startStory,
                                    onRandomStory = viewModel::startRandomStory,
                                    onStartTimedTest = viewModel::startTimedTest,
                                    onStartCustomText = viewModel::startCustomText,
                                    onStartErrorDrill = viewModel::startErrorDrill,
                                )

                                3 -> ReportsScreen(
                                    sessions = sessions,
                                    keyStats = keyStats,
                                    unlockedAchievements = achievements,
                                    onExportJson = { exportJsonLauncher.launch("typemaster-backup.json") },
                                    onExportCsv = { exportCsvLauncher.launch("typemaster-sessions.csv") },
                                    onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
