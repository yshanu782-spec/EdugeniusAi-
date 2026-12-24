package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ClassLevel
import com.example.data.DoubtMessage
import com.example.data.ExamGoal
import com.example.data.FlashcardProgress
import com.example.data.GenerationState
import com.example.data.ImageGenUiState
import com.example.data.NoteLanguage
import com.example.data.NoteStyle
import com.example.data.PdfGenerator
import com.example.data.QuizAttempt
import com.example.data.QuizDifficulty
import com.example.data.QuizGenState
import com.example.data.QuizQuestion
import com.example.data.QuizRating
import com.example.data.StudyAiService
import com.example.data.StudyNote
import com.example.data.StudyNoteRepository
import com.example.data.StudyTask
import com.example.data.TaskPriority
import com.example.data.TutorLanguage
import com.example.data.TutorMessage
import com.example.data.TutorMode
import com.example.data.UiState
import com.example.data.UsageKind
import com.example.data.UsageQuota
import com.example.data.UserProfile
import com.example.data.YouTubeMeta
import com.example.data.YouTubeMetadataFetcher
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "StudyViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class StudyViewModel(
    private val repository: StudyNoteRepository,
    private val aiService: StudyAiService = StudyAiService()
) : ViewModel() {

    val notesState: StateFlow<UiState<List<StudyNote>>> = repository.observeNotes()
        .map<List<StudyNote>, UiState<List<StudyNote>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load your study handbooks."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UiState.Loading
        )

    private val _selectedNoteId = MutableStateFlow<String?>(null)
    val selectedNoteId: StateFlow<String?> = _selectedNoteId.asStateFlow()

    val messagesState: StateFlow<List<DoubtMessage>> = _selectedNoteId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(id).catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val flashcardStates: StateFlow<Map<Int, FlashcardProgress>> = _selectedNoteId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyMap())
            else repository.observeFlashcardStates(id).catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyMap())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyMap()
        )

    private val _generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val generationState: StateFlow<GenerationState> = _generationState.asStateFlow()

    private val _youtubeMeta = MutableStateFlow<YouTubeMeta?>(null)
    val youtubeMeta: StateFlow<YouTubeMeta?> = _youtubeMeta.asStateFlow()

    private val _isFetchingMeta = MutableStateFlow(false)
    val isFetchingMeta: StateFlow<Boolean> = _isFetchingMeta.asStateFlow()

    private val _metaError = MutableStateFlow<String?>(null)
    val metaError: StateFlow<String?> = _metaError.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _isExportingPdf = MutableStateFlow(false)
    val isExportingPdf: StateFlow<Boolean> = _isExportingPdf.asStateFlow()

    private val _userProfileLoaded = MutableStateFlow(false)
    val userProfileLoaded: StateFlow<Boolean> = _userProfileLoaded.asStateFlow()

    val userProfileState: StateFlow<UserProfile?> = repository.observeProfile()
        .onEach { _userProfileLoaded.value = true }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            _userProfileLoaded.value = true
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    val quizAttemptsState: StateFlow<List<QuizAttempt>> = repository.observeQuizAttempts()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private val _quizGenState = MutableStateFlow<QuizGenState>(QuizGenState.Setup)
    val quizGenState: StateFlow<QuizGenState> = _quizGenState.asStateFlow()

    private val _mindMapImageState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val mindMapImageState: StateFlow<ImageGenUiState> = _mindMapImageState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents = _toastEvents.asSharedFlow()

    // --- EduGenius AI State ---

    val studyTasksState: StateFlow<List<StudyTask>> = repository.observeStudyTasks()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val examGoalsState: StateFlow<List<ExamGoal>> = repository.observeExamGoals()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val tutorMessagesState: StateFlow<List<TutorMessage>> = repository.observeTutorMessages()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val usageQuotaState: StateFlow<UsageQuota> = repository.observeUsageQuota()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UsageQuota())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UsageQuota()
        )

    private val _tutorStreamingReply = MutableStateFlow<String?>(null)
    val tutorStreamingReply: StateFlow<String?> = _tutorStreamingReply.asStateFlow()

    private val _isTutorLoading = MutableStateFlow(false)
    val isTutorLoading: StateFlow<Boolean> = _isTutorLoading.asStateFlow()

    private val _tutorError = MutableStateFlow<String?>(null)
    val tutorError: StateFlow<String?> = _tutorError.asStateFlow()

    fun selectNote(noteId: String?) {
        _selectedNoteId.value = noteId
        _chatError.value = null
        _streamingReply.value = null
        _quizGenState.value = QuizGenState.Setup
        _mindMapImageState.value = ImageGenUiState.Idle
    }

    fun saveProfile(fullName: String, email: String, phoneNumber: String, targetExam: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveProfile(fullName, email, phoneNumber, targetExam)
                .onSuccess {
                    _toastEvents.tryEmit("Profile saved!")
                    onDone()
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not save profile.")
                }
        }
    }

    fun generateQuiz(
        note: StudyNote,
        questionCount: Int,
        difficulty: QuizDifficulty = QuizDifficulty.MIXED,
        timedMode: Boolean = false,
        secondsPerQuestion: Int = 45
    ) {
        viewModelScope.launch {
            _quizGenState.value = QuizGenState.Loading
            try {
                val questions = aiService.generateQuizQuestions(note, questionCount, difficulty)
                if (questions.isEmpty()) {
                    _quizGenState.value = QuizGenState.Error("Could not generate questions. Please try again.")
                } else {
                    _quizGenState.value = QuizGenState.Active(
                        questions = questions,
                        difficulty = difficulty,
                        timedMode = timedMode,
                        secondsPerQuestion = secondsPerQuestion
                    )
                    repository.incrementUsage(UsageKind.QUIZ)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Quiz generation timed out", e)
                _quizGenState.value = QuizGenState.Error("Quiz generation timed out. Try fewer questions.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz generation failed", e)
                _quizGenState.value = QuizGenState.Error(
                    e.localizedMessage ?: "Failed to generate quiz questions."
                )
            }
        }
    }

    fun startRetakeQuiz(
        questions: List<QuizQuestion>,
        difficulty: QuizDifficulty,
        timedMode: Boolean,
        secondsPerQuestion: Int
    ) {
        if (questions.isEmpty()) return
        _quizGenState.value = QuizGenState.Active(
            questions = questions,
            difficulty = difficulty,
            timedMode = timedMode,
            secondsPerQuestion = secondsPerQuestion
        )
    }

    fun toggleFlashcardFavorite(noteId: String, cardIndex: Int, currentFav: Boolean, currentMastered: Boolean) {
        viewModelScope.launch {
            repository.upsertFlashcardState(
                noteId = noteId,
                cardIndex = cardIndex,
                favorite = !currentFav,
                mastered = currentMastered
            ).onFailure {
                _toastEvents.tryEmit("Could not update favorite status")
            }
        }
    }

    fun setFlashcardMastered(noteId: String, cardIndex: Int, currentFav: Boolean, mastered: Boolean) {
        viewModelScope.launch {
            repository.upsertFlashcardState(
                noteId = noteId,
                cardIndex = cardIndex,
                favorite = currentFav,
                mastered = mastered
            ).onFailure {
                _toastEvents.tryEmit("Could not update flashcard status")
            }
        }
    }

    fun resetFlashcardStates(noteId: String) {
        viewModelScope.launch {
            repository.resetFlashcardStates(noteId)
                .onSuccess { _toastEvents.tryEmit("Flashcard progress reset") }
                .onFailure { _toastEvents.tryEmit("Could not reset flashcards") }
        }
    }

    fun resetQuiz() {
        _quizGenState.value = QuizGenState.Setup
    }

    fun recordQuizResult(note: StudyNote, totalQuestions: Int, correctCount: Int) {
        val rating = QuizRating.fromScore(correctCount, totalQuestions)
        viewModelScope.launch {
            repository.recordQuizAttempt(
                noteId = note.id,
                noteTitle = note.title,
                totalQuestions = totalQuestions,
                correctCount = correctCount,
                rating = rating
            )
        }
    }

    fun generateMindMapImage(note: StudyNote) {
        viewModelScope.launch {
            _mindMapImageState.value = ImageGenUiState.Loading
            try {
                val bitmap = aiService.generateMindMapImage(note)
                if (bitmap != null) {
                    _mindMapImageState.value = ImageGenUiState.Success(bitmap)
                    repository.incrementUsage(UsageKind.AI_REQUEST)
                } else {
                    _mindMapImageState.value = ImageGenUiState.Error("No image was returned by the model.")
                }
            } catch (e: TimeoutCancellationException) {
                _mindMapImageState.value = ImageGenUiState.Error("Image generation timed out after 60 seconds.")
            } catch (e: QuotaExceededException) {
                _mindMapImageState.value = ImageGenUiState.Error("Image quota exceeded or Blaze billing plan required.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mind map image generation failed", e)
                _mindMapImageState.value = ImageGenUiState.Error(
                    e.localizedMessage ?: "AI image generation failed. Ensure Firebase Blaze plan is active."
                )
            }
        }
    }

    fun resetMindMapImage() {
        _mindMapImageState.value = ImageGenUiState.Idle
    }

    fun clearGenerationState() {
        _generationState.value = GenerationState.Idle
    }

    fun clearYouTubeMeta() {
        _youtubeMeta.value = null
        _metaError.value = null
    }

    fun fetchYouTubeMeta(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            _metaError.value = "Paste a YouTube lecture link first."
            return
        }
        if (!YouTubeMetadataFetcher.isValidYouTubeUrl(trimmed)) {
            _metaError.value = "That doesn't look like a valid YouTube link."
            return
        }
        viewModelScope.launch {
            _isFetchingMeta.value = true
            _metaError.value = null
            val result = YouTubeMetadataFetcher.fetchMetadata(trimmed)
            result.onSuccess { meta ->
                _youtubeMeta.value = meta
            }.onFailure { err ->
                _metaError.value = err.localizedMessage ?: "Could not fetch video preview."
            }
            _isFetchingMeta.value = false
        }
    }

    fun generateHandbook(
        topicOrNotes: String,
        youtubeUrl: String,
        language: NoteLanguage,
        style: NoteStyle,
        examTag: String,
        attachedImage: Bitmap?,
        onOpenNote: (String) -> Unit
    ) {
        val trimmedNotes = topicOrNotes.trim()
        val trimmedUrl = youtubeUrl.trim()
        if (trimmedNotes.isEmpty() && trimmedUrl.isEmpty() && attachedImage == null) {
            _generationState.value = GenerationState.Error(
                "Add a YouTube link, paste lecture text/topic, or attach a page photo."
            )
            return
        }

        viewModelScope.launch {
            _generationState.value = GenerationState.Generating("Preparing lecture material…")
            try {
                // Auto-fetch YouTube metadata if a link was entered without clicking Fetch
                var meta = _youtubeMeta.value
                if (trimmedUrl.isNotEmpty() && (meta == null || !meta.videoUrl.contains(YouTubeMetadataFetcher.extractVideoId(trimmedUrl) ?: "__none__"))) {
                    if (YouTubeMetadataFetcher.isValidYouTubeUrl(trimmedUrl)) {
                        _generationState.value = GenerationState.Generating("Fetching YouTube lecture details…")
                        YouTubeMetadataFetcher.fetchMetadata(trimmedUrl).onSuccess {
                            meta = it
                            _youtubeMeta.value = it
                        }
                    }
                }

                _generationState.value = GenerationState.Generating(
                    if (language == NoteLanguage.HI) "हिंदी हैंडबुक तैयार हो रही है…" else "Structuring exam handbook…"
                )

                val generated = aiService.generateHandbook(
                    topicOrNotes = trimmedNotes,
                    language = language,
                    style = style,
                    examTag = examTag,
                    youtubeMeta = meta,
                    attachedImage = attachedImage,
                    onProgressChars = { count ->
                        val stage = when {
                            count < 400 -> if (language == NoteLanguage.HI) "मुख्य टॉपिक्स निकाले जा रहे हैं…" else "Extracting key topics…"
                            count < 1400 -> if (language == NoteLanguage.HI) "उदाहरण और टिप्स जोड़े जा रहे हैं…" else "Writing worked examples & exam tips…"
                            else -> if (language == NoteLanguage.HI) "फ़्लैशकार्ड और सारांश बन रहा है…" else "Polishing flashcards & summary…"
                        }
                        _generationState.value = GenerationState.Generating(stage, count)
                    }
                )

                _generationState.value = GenerationState.Generating("Saving to your library…")
                val saveResult = repository.createNote(generated)
                saveResult.onSuccess { noteId ->
                    _selectedNoteId.value = noteId
                    _generationState.value = GenerationState.Success(noteId)
                    repository.incrementUsage(UsageKind.NOTE)
                    onOpenNote(noteId)
                }.onFailure { err ->
                    _generationState.value = GenerationState.Error(
                        err.localizedMessage ?: "Generated notes could not be saved."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Handbook generation timed out", e)
                _generationState.value = GenerationState.Error(
                    "Generation took too long and timed out. Try a shorter note or Quick Revision style."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Handbook generation failed", e)
                _generationState.value = GenerationState.Error(
                    e.localizedMessage ?: "Could not generate study notes. Please try again."
                )
            }
        }
    }

    fun toggleBookmark(note: StudyNote) {
        viewModelScope.launch {
            val next = !note.bookmarked
            repository.toggleBookmark(note.id, next).onSuccess {
                _toastEvents.tryEmit(if (next) "Bookmarked for revision" else "Removed bookmark")
            }.onFailure {
                _toastEvents.tryEmit("Could not update bookmark")
            }
        }
    }

    fun toggleRevised(note: StudyNote) {
        viewModelScope.launch {
            val next = !note.revised
            repository.toggleRevised(note.id, next).onSuccess {
                _toastEvents.tryEmit(if (next) "Marked as revised!" else "Marked for re-revision")
            }.onFailure {
                _toastEvents.tryEmit("Could not update revision status")
            }
        }
    }

    fun updateTitleAndExam(noteId: String, title: String, examTag: String) {
        viewModelScope.launch {
            repository.updateTitleAndExam(noteId, title, examTag).onSuccess {
                _toastEvents.tryEmit("Handbook updated")
            }.onFailure {
                _toastEvents.tryEmit("Failed to update handbook")
            }
        }
    }

    fun deleteNote(noteId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteNote(noteId).onSuccess {
                if (_selectedNoteId.value == noteId) {
                    _selectedNoteId.value = null
                }
                _toastEvents.tryEmit("Handbook deleted")
                onDeleted()
            }.onFailure {
                _toastEvents.tryEmit("Could not delete handbook")
            }
        }
    }

    fun askDoubt(note: StudyNote, rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isEmpty() || _isChatLoading.value) return
        val history = messagesState.value

        viewModelScope.launch {
            _isChatLoading.value = true
            _chatError.value = null
            _streamingReply.value = ""
            try {
                repository.addMessage(note.id, "user", question)
                val fullReply = aiService.askDoubtStream(
                    note = note,
                    previousMessages = history,
                    userQuestion = question,
                    onChunk = { accumulated ->
                        _streamingReply.value = accumulated
                    }
                )
                if (fullReply.isNotBlank()) {
                    repository.addMessage(note.id, "model", fullReply)
                    repository.incrementUsage(UsageKind.AI_REQUEST)
                } else {
                    _chatError.value = "Assistant returned an empty response."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Doubt chat timed out", e)
                _chatError.value = "Response timed out. Please ask again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Doubt chat failed", e)
                _chatError.value = e.localizedMessage ?: "Failed to answer doubt."
            } finally {
                _streamingReply.value = null
                _isChatLoading.value = false
            }
        }
    }

    fun clearDoubtHistory(noteId: String) {
        viewModelScope.launch {
            repository.clearMessages(noteId).onSuccess {
                _toastEvents.tryEmit("Chat history cleared")
            }
        }
    }

    fun exportA4Pdf(context: Context, note: StudyNote, printMode: Boolean) {
        if (_isExportingPdf.value) return
        viewModelScope.launch {
            _isExportingPdf.value = true
            val result = PdfGenerator.generateA4Pdf(context, note)
            result.onSuccess { pdfFile ->
                if (printMode) {
                    PdfGenerator.printPdf(context, pdfFile, note.title)
                } else {
                    PdfGenerator.sharePdf(context, pdfFile, note.title)
                }
                _toastEvents.tryEmit("A4 PDF ready!")
            }.onFailure { err ->
                Log.e(TAG, "PDF export failed", err)
                _toastEvents.tryEmit("PDF export failed: ${err.localizedMessage ?: "error"}")
            }
            _isExportingPdf.value = false
        }
    }

    // --- EduGenius AI Actions ---

    fun addTask(title: String, subject: String, dueLabel: String, priority: TaskPriority) {
        viewModelScope.launch {
            repository.addStudyTask(title, subject, dueLabel, priority)
                .onSuccess { _toastEvents.tryEmit("Task added to planner") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not add task") }
        }
    }

    fun toggleTask(task: StudyTask) {
        viewModelScope.launch {
            repository.toggleStudyTask(task.id, !task.done)
                .onFailure { _toastEvents.tryEmit("Could not update task") }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteStudyTask(taskId)
                .onSuccess { _toastEvents.tryEmit("Task removed") }
                .onFailure { _toastEvents.tryEmit("Could not remove task") }
        }
    }

    fun addExamGoal(examName: String, examDateMillis: Long, targetScore: String) {
        viewModelScope.launch {
            repository.addExamGoal(examName, examDateMillis, targetScore)
                .onSuccess { _toastEvents.tryEmit("Exam goal saved") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not save exam goal") }
        }
    }

    fun deleteExamGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteExamGoal(goalId)
                .onSuccess { _toastEvents.tryEmit("Exam goal removed") }
                .onFailure { _toastEvents.tryEmit("Could not remove exam goal") }
        }
    }

    fun askTutor(
        mode: TutorMode,
        classLevel: ClassLevel,
        language: TutorLanguage,
        rawQuestion: String,
        attachedImage: Bitmap?
    ) {
        val question = rawQuestion.trim()
        if ((question.isEmpty() && attachedImage == null) || _isTutorLoading.value) return
        val displayQuestion = question.ifBlank { "[Photo question attached]" }
        val history = tutorMessagesState.value

        viewModelScope.launch {
            _isTutorLoading.value = true
            _tutorError.value = null
            _tutorStreamingReply.value = ""
            try {
                repository.addTutorMessage("user", mode, displayQuestion)
                val reply = aiService.askTutorStream(
                    mode = mode,
                    classLevel = classLevel,
                    language = language,
                    history = history,
                    userQuestion = question,
                    attachedImage = attachedImage,
                    onChunk = { accumulated ->
                        _tutorStreamingReply.value = accumulated
                    }
                )
                if (reply.isNotBlank()) {
                    repository.addTutorMessage("model", mode, reply)
                    repository.incrementUsage(UsageKind.AI_REQUEST)
                } else {
                    _tutorError.value = "Tutor returned an empty response. Please try again."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor timed out", e)
                _tutorError.value = "Response timed out. Please try a shorter question."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor failed", e)
                _tutorError.value = e.localizedMessage ?: "Could not reach AI Tutor."
            } finally {
                _tutorStreamingReply.value = null
                _isTutorLoading.value = false
            }
        }
    }

    fun clearTutorError() {
        _tutorError.value = null
    }

    fun clearTutorHistory() {
        viewModelScope.launch {
            repository.clearTutorMessages()
                .onSuccess { _toastEvents.tryEmit("Tutor chat cleared") }
                .onFailure { _toastEvents.tryEmit("Could not clear chat") }
        }
    }
}
