package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.StudyNoteRepository
import com.example.data.TutorMode
import com.example.data.UiState
import com.example.data.configureAppCheck
import com.example.reminders.StudyReminderConfig
import com.example.reminders.StudyReminderPreferences
import com.example.reminders.StudyReminderScheduler
import com.example.ui.screens.AiTutorScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateHandbookScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DoubtAssistantSheet
import com.example.ui.screens.ExamPlannerScreen
import com.example.ui.screens.FlashcardsScreen
import com.example.ui.screens.HandbookReaderScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MindMapScreen
import com.example.ui.screens.ProfileSetupSheet
import com.example.ui.screens.QuickQuizScreen
import com.example.ui.screens.QuickRevisionScreen
import com.example.ui.screens.StudyRemindersDialog
import com.example.ui.theme.AppPreferences
import com.example.ui.theme.ReviseNoteTheme
import com.example.ui.theme.StudentLocalPrefs
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.StudyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home_tab"),
    STUDIO("Studio", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_studio_tab"),
    TUTOR("Tutor", Icons.Rounded.Psychology, Icons.Outlined.Psychology, "nav_tutor_tab"),
    PLAN("Plan", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_plan_tab"),
    LIBRARY("Library", Icons.AutoMirrored.Rounded.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, "nav_library_tab")
}

private enum class ReaderOverlay {
    NONE,
    MIND_MAP,
    QUIZ,
    FLASHCARDS,
    QUICK_REVISION
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val appPrefs = remember(context) { AppPreferences(context) }
            val localPrefs by appPrefs.prefsFlow.collectAsStateWithLifecycle(
                initialValue = StudentLocalPrefs()
            )
            val isDark = when (localPrefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val toggleTheme: () -> Unit = {
                scope.launch {
                    appPrefs.setThemeMode(if (isDark) ThemeMode.LIGHT else ThemeMode.DARK)
                }
            }
            val setThemeMode: (ThemeMode) -> Unit = { mode ->
                scope.launch {
                    appPrefs.setThemeMode(mode)
                }
            }

            ReviseNoteTheme(darkTheme = isDark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    EduGeniusRoot(
                        darkTheme = isDark,
                        localPrefs = localPrefs,
                        onToggleTheme = toggleTheme,
                        onSetThemeMode = setThemeMode,
                        onSaveStudentExtras = { category, language ->
                            scope.launch {
                                appPrefs.saveStudentExtras(category, language)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EduGeniusRoot(
    darkTheme: Boolean,
    localPrefs: StudentLocalPrefs,
    onToggleTheme: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSaveStudentExtras: (category: String, language: String) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        val authDark = localPrefs.themeMode != ThemeMode.LIGHT
        AuthScreen(
            darkTheme = darkTheme,
            themeMode = localPrefs.themeMode,
            onToggleTheme = {
                onSetThemeMode(if (authDark) ThemeMode.LIGHT else ThemeMode.DARK)
            },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            initialRememberMe = localPrefs.rememberMe,
            initialRememberedIdentifier = localPrefs.rememberedIdentifier
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedWorkspace(
                userId = uid,
                userDisplayName = user.displayName ?: user.email?.substringBefore("@") ?: "Student",
                userEmail = user.email.orEmpty(),
                userPhotoUrl = user.photoUrl?.toString(),
                darkTheme = darkTheme,
                localPrefs = localPrefs,
                onToggleTheme = onToggleTheme,
                onSaveStudentExtras = onSaveStudentExtras
            )
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    userId: String,
    userDisplayName: String,
    userEmail: String,
    userPhotoUrl: String?,
    darkTheme: Boolean,
    localPrefs: StudentLocalPrefs,
    onToggleTheme: () -> Unit,
    onSaveStudentExtras: (category: String, language: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val repository = remember(context, userId) {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        StudyNoteRepository(FirebaseFirestore.getInstance(dbId))
    }

    val viewModel: StudyViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer { StudyViewModel(repository = repository) }
        }
    )

    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val youtubeMeta by viewModel.youtubeMeta.collectAsStateWithLifecycle()
    val isFetchingMeta by viewModel.isFetchingMeta.collectAsStateWithLifecycle()
    val metaError by viewModel.metaError.collectAsStateWithLifecycle()
    val selectedNoteId by viewModel.selectedNoteId.collectAsStateWithLifecycle()
    val messages by viewModel.messagesState.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isChatLoading by viewModel.isChatLoading.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val isExportingPdf by viewModel.isExportingPdf.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfileState.collectAsStateWithLifecycle()
    val userProfileLoaded by viewModel.userProfileLoaded.collectAsStateWithLifecycle()
    val quizAttempts by viewModel.quizAttemptsState.collectAsStateWithLifecycle()
    val quizGenState by viewModel.quizGenState.collectAsStateWithLifecycle()
    val mindMapImageState by viewModel.mindMapImageState.collectAsStateWithLifecycle()
    val flashcardStates by viewModel.flashcardStates.collectAsStateWithLifecycle()

    val studyTasks by viewModel.studyTasksState.collectAsStateWithLifecycle()
    val examGoals by viewModel.examGoalsState.collectAsStateWithLifecycle()
    val tutorMessages by viewModel.tutorMessagesState.collectAsStateWithLifecycle()
    val tutorStreamingReply by viewModel.tutorStreamingReply.collectAsStateWithLifecycle()
    val isTutorLoading by viewModel.isTutorLoading.collectAsStateWithLifecycle()
    val tutorError by viewModel.tutorError.collectAsStateWithLifecycle()
    val usageQuota by viewModel.usageQuotaState.collectAsStateWithLifecycle()

    val reminderPrefs = remember(context) { StudyReminderPreferences(context) }
    val reminderConfig by reminderPrefs.configFlow.collectAsStateWithLifecycle(
        initialValue = StudyReminderConfig()
    )

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var tutorInitialMode by remember { mutableStateOf(TutorMode.TUTOR) }
    var readerOverlay by remember { mutableStateOf(ReaderOverlay.NONE) }
    var showDoubtSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var didAutoPromptProfile by rememberSaveable(userId) { mutableStateOf(false) }
    var showRemindersDialog by remember { mutableStateOf(false) }

    LaunchedEffect(userProfileLoaded, userProfile) {
        if (userProfileLoaded && userProfile == null && !didAutoPromptProfile) {
            didAutoPromptProfile = true
            showProfileSheet = true
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val effectiveName = userProfile?.fullName?.ifBlank { userDisplayName } ?: userDisplayName
    val effectiveExam = userProfile?.targetExam?.ifBlank { "UPSC" } ?: "UPSC"
    val notesList = (notesState as? UiState.Success)?.data ?: emptyList()
    val selectedNote = selectedNoteId?.let { id -> notesList.firstOrNull { it.id == id } }

    if (selectedNote != null) {
        when (readerOverlay) {
            ReaderOverlay.MIND_MAP -> {
                MindMapScreen(
                    note = selectedNote,
                    imageState = mindMapImageState,
                    onGenerateAiImage = { viewModel.generateMindMapImage(selectedNote) },
                    onResetAiImage = { viewModel.resetMindMapImage() },
                    onBack = { readerOverlay = ReaderOverlay.NONE }
                )
            }

            ReaderOverlay.QUIZ -> {
                QuickQuizScreen(
                    note = selectedNote,
                    quizState = quizGenState,
                    onStartQuiz = { count, diff, timed, secPerQ ->
                        viewModel.generateQuiz(selectedNote, count, diff, timed, secPerQ)
                    },
                    onRetakeQuestions = { qs, diff, timed, secPerQ ->
                        viewModel.startRetakeQuiz(qs, diff, timed, secPerQ)
                    },
                    onResetQuiz = { viewModel.resetQuiz() },
                    onFinishQuiz = { total, correct ->
                        viewModel.recordQuizResult(selectedNote, total, correct)
                    },
                    onBack = {
                        viewModel.resetQuiz()
                        readerOverlay = ReaderOverlay.NONE
                    }
                )
            }

            ReaderOverlay.FLASHCARDS -> {
                FlashcardsScreen(
                    note = selectedNote,
                    progressMap = flashcardStates,
                    onToggleFavorite = { idx, fav, mastered ->
                        viewModel.toggleFlashcardFavorite(selectedNote.id, idx, fav, mastered)
                    },
                    onSetMastered = { idx, fav, mastered ->
                        viewModel.setFlashcardMastered(selectedNote.id, idx, fav, mastered)
                    },
                    onResetProgress = { viewModel.resetFlashcardStates(selectedNote.id) },
                    onBack = { readerOverlay = ReaderOverlay.NONE }
                )
            }

            ReaderOverlay.QUICK_REVISION -> {
                QuickRevisionScreen(
                    note = selectedNote,
                    onSharePdf = { viewModel.exportA4Pdf(context, selectedNote, printMode = false) },
                    onPrintPdf = { viewModel.exportA4Pdf(context, selectedNote, printMode = true) },
                    onBack = { readerOverlay = ReaderOverlay.NONE }
                )
            }

            ReaderOverlay.NONE -> {
                HandbookReaderScreen(
                    note = selectedNote,
                    isExportingPdf = isExportingPdf,
                    onBack = {
                        showDoubtSheet = false
                        readerOverlay = ReaderOverlay.NONE
                        viewModel.selectNote(null)
                    },
                    onToggleBookmark = { viewModel.toggleBookmark(selectedNote) },
                    onToggleRevised = { viewModel.toggleRevised(selectedNote) },
                    onUpdateTitleExam = { title, exam ->
                        viewModel.updateTitleAndExam(selectedNote.id, title, exam)
                    },
                    onSharePdf = { viewModel.exportA4Pdf(context, selectedNote, printMode = false) },
                    onPrintPdf = { viewModel.exportA4Pdf(context, selectedNote, printMode = true) },
                    onOpenDoubtChat = { showDoubtSheet = true },
                    onOpenMindMap = { readerOverlay = ReaderOverlay.MIND_MAP },
                    onOpenQuiz = {
                        viewModel.resetQuiz()
                        readerOverlay = ReaderOverlay.QUIZ
                    },
                    onOpenFlashcards = { readerOverlay = ReaderOverlay.FLASHCARDS },
                    onOpenQuickRevision = { readerOverlay = ReaderOverlay.QUICK_REVISION }
                )

                if (showDoubtSheet) {
                    DoubtAssistantSheet(
                        note = selectedNote,
                        messages = messages,
                        streamingReply = streamingReply,
                        isLoading = isChatLoading,
                        errorMessage = chatError,
                        onAsk = { q -> viewModel.askDoubt(selectedNote, q) },
                        onClearHistory = { viewModel.clearDoubtHistory(selectedNote.id) },
                        onDismiss = { showDoubtSheet = false }
                    )
                }
            }
        }
        return
    }

    BackHandler(enabled = currentTab != MainTab.HOME) {
        currentTab = MainTab.HOME
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                when (currentTab) {
                    MainTab.HOME -> {
                        val reminderSummary = remember(reminderConfig) {
                            if (reminderConfig.enabled) {
                                val amPm = if (reminderConfig.hour >= 12) "PM" else "AM"
                                val h12 = when {
                                    reminderConfig.hour == 0 -> 12
                                    reminderConfig.hour > 12 -> reminderConfig.hour - 12
                                    else -> reminderConfig.hour
                                }
                                "Daily at %d:%02d %s  •  Goal %dm".format(
                                    h12,
                                    reminderConfig.minute,
                                    amPm,
                                    reminderConfig.dailyGoalMinutes
                                )
                            } else {
                                "Tap to schedule offline daily notifications"
                            }
                        }
                        DashboardScreen(
                            userDisplayName = effectiveName,
                            userPhotoUrl = userPhotoUrl,
                            targetExam = effectiveExam,
                            notes = notesList,
                            quizAttempts = quizAttempts,
                            tasks = studyTasks,
                            examGoals = examGoals,
                            usageQuota = usageQuota,
                            reminderSummary = reminderSummary,
                            onOpenReminders = { showRemindersDialog = true },
                            onOpenStudio = { currentTab = MainTab.STUDIO },
                            onOpenTutor = { mode ->
                                tutorInitialMode = mode
                                currentTab = MainTab.TUTOR
                            },
                            onOpenPlanner = { currentTab = MainTab.PLAN },
                            onOpenLibrary = { currentTab = MainTab.LIBRARY },
                            onOpenNote = { id -> viewModel.selectNote(id) },
                            onEditProfile = { showProfileSheet = true },
                            isDarkTheme = darkTheme,
                            onToggleTheme = onToggleTheme,
                            onSignOut = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    MainTab.STUDIO -> CreateHandbookScreen(
                        userDisplayName = effectiveName,
                        userPhotoUrl = userPhotoUrl,
                        youtubeMeta = youtubeMeta,
                        isFetchingMeta = isFetchingMeta,
                        metaError = metaError,
                        generationState = generationState,
                        recentNotes = notesList,
                        onFetchYouTubeMeta = viewModel::fetchYouTubeMeta,
                        onClearYouTubeMeta = viewModel::clearYouTubeMeta,
                        onGenerate = { topicOrNotes, url, lang, style, exam, img ->
                            viewModel.generateHandbook(
                                topicOrNotes = topicOrNotes,
                                youtubeUrl = url,
                                language = lang,
                                style = style,
                                examTag = exam,
                                attachedImage = img,
                                onOpenNote = { noteId -> viewModel.selectNote(noteId) }
                            )
                        },
                        onDismissGenerationError = viewModel::clearGenerationState,
                        onOpenNote = { id -> viewModel.selectNote(id) },
                        onOpenLibrary = { currentTab = MainTab.LIBRARY },
                        onEditProfile = { showProfileSheet = true },
                        onSignOut = {
                            signOut(credentialManager = credentialManager, scope = scope)
                        },
                        modifier = Modifier.weight(1f)
                    )

                    MainTab.TUTOR -> AiTutorScreen(
                        messages = tutorMessages,
                        streamingReply = tutorStreamingReply,
                        isLoading = isTutorLoading,
                        errorMessage = tutorError,
                        initialMode = tutorInitialMode,
                        onAsk = viewModel::askTutor,
                        onClearError = viewModel::clearTutorError,
                        onClearHistory = viewModel::clearTutorHistory,
                        modifier = Modifier.weight(1f)
                    )

                    MainTab.PLAN -> ExamPlannerScreen(
                        tasks = studyTasks,
                        examGoals = examGoals,
                        quizAttempts = quizAttempts,
                        onAddTask = viewModel::addTask,
                        onToggleTask = viewModel::toggleTask,
                        onDeleteTask = viewModel::deleteTask,
                        onAddExamGoal = viewModel::addExamGoal,
                        onDeleteExamGoal = viewModel::deleteExamGoal,
                        modifier = Modifier.weight(1f)
                    )

                    MainTab.LIBRARY -> LibraryScreen(
                        notesState = notesState,
                        onOpenNote = { id -> viewModel.selectNote(id) },
                        onCreateNew = { currentTab = MainTab.STUDIO },
                        onToggleBookmark = viewModel::toggleBookmark,
                        onDeleteNote = { id -> viewModel.deleteNote(id) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showProfileSheet) {
        ProfileSetupSheet(
            initialName = userProfile?.fullName?.ifBlank { userDisplayName } ?: userDisplayName,
            initialEmail = userProfile?.email?.ifBlank { userEmail } ?: userEmail,
            initialPhone = userProfile?.phoneNumber.orEmpty(),
            initialExam = userProfile?.targetExam ?: "UPSC",
            initialCategory = localPrefs.studentCategory,
            initialLanguage = localPrefs.preferredLanguage,
            isFirstTime = userProfile == null,
            onSave = { name, email, phone, exam, category, language ->
                onSaveStudentExtras(category, language)
                viewModel.saveProfile(name, email, phone, exam) {
                    showProfileSheet = false
                }
            },
            onDismiss = { showProfileSheet = false }
        )
    }

    if (showRemindersDialog) {
        StudyRemindersDialog(
            initialConfig = reminderConfig,
            onSave = { updated ->
                scope.launch {
                    reminderPrefs.saveConfig(updated)
                    if (updated.enabled) {
                        StudyReminderScheduler.scheduleDaily(context, updated)
                        snackbarHostState.showSnackbar("Daily study reminder scheduled!")
                    } else {
                        StudyReminderScheduler.cancelDaily(context)
                        snackbarHostState.showSnackbar("Study reminders turned off")
                    }
                    showRemindersDialog = false
                }
            },
            onDismiss = { showRemindersDialog = false }
        )
    }
}
