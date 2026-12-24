package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class NoteLanguage(val code: String, val label: String, val nativeLabel: String) {
    EN("EN", "English", "English"),
    HI("HI", "Hindi", "हिंदी");

    companion object {
        fun fromCode(raw: String?): NoteLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: EN
    }
}

enum class NoteStyle(val code: String, val label: String, val subtitle: String) {
    HANDBOOK("HANDBOOK", "Exam Handbook", "Topic-wise + worked examples"),
    QUICK("QUICK", "Quick Revision", "High-yield bullets & key dates"),
    DEEP("DEEP", "Deep Concept", "Theory, analogies & traps");

    companion object {
        fun fromCode(raw: String?): NoteStyle =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: HANDBOOK
    }
}

val EXAM_TAGS = listOf("UPSC", "SSC", "JEE / NEET", "Boards", "Banking", "General")

@Keep
@IgnoreExtraProperties
data class StudySection(
    val heading: String = "",
    val content: String = "",
    val keyTerms: List<String> = emptyList(),
    val examTip: String = "",
    val exampleTitle: String = "",
    val exampleSteps: List<String> = emptyList(),
    val exampleAnswer: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "heading" to heading.trim().take(200),
        "content" to content.trim().take(4000),
        "keyTerms" to keyTerms.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(10),
        "examTip" to examTip.trim().take(600),
        "exampleTitle" to exampleTitle.trim().take(160),
        "exampleSteps" to exampleSteps.map { it.trim().take(400) }.filter { it.isNotEmpty() }.take(8),
        "exampleAnswer" to exampleAnswer.trim().take(600)
    )
}

@Keep
@IgnoreExtraProperties
data class Flashcard(
    val question: String = "",
    val answer: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "question" to question.trim().take(500),
        "answer" to answer.trim().take(1000)
    )
}

@Keep
@IgnoreExtraProperties
data class FlashcardProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cardIndex: Int = 0,
    val favorite: Boolean = false,
    val mastered: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "General",
    val examTag: String = "General",
    val language: String = NoteLanguage.EN.code,
    val style: String = NoteStyle.HANDBOOK.code,
    val sourceUrl: String = "",
    val sourceChannel: String = "",
    val thumbnailUrl: String = "",
    val summary: String = "",
    val sections: List<StudySection> = emptyList(),
    val flashcards: List<Flashcard> = emptyList(),
    val readMinutes: Int = 5,
    val bookmarked: Boolean = false,
    val revised: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DoubtMessage(
    @DocumentId val id: String = "",
    val role: String = "user",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class YouTubeMeta(
    val videoUrl: String,
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface GenerationState {
    data object Idle : GenerationState
    data class Generating(val stageLabel: String, val progressChars: Int = 0) : GenerationState
    data class Success(val noteId: String) : GenerationState
    data class Error(val message: String) : GenerationState
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val targetExam: String = "UPSC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class QuizRating(val code: String, val label: String, val hinglishSubtitle: String) {
    EXCELLENT("EXCELLENT", "Excellent!", "Shandar! Aapki preparation top-notch hai."),
    GOOD("GOOD", "Good Job!", "Accha kiya! Thoda aur revise karein to perfect hoga."),
    NEEDS_PRACTICE("NEEDS_PRACTICE", "Keep Practicing", "Koi baat nahi! Notes ek baar phir revise karke try karein.");

    companion object {
        fun fromScore(correct: Int, total: Int): QuizRating {
            val pct = if (total <= 0) 0 else (correct * 100) / total
            return when {
                pct >= 80 -> EXCELLENT
                pct >= 50 -> GOOD
                else -> NEEDS_PRACTICE
            }
        }

        fun fromCode(raw: String?): QuizRating =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: GOOD
    }
}

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val noteId: String = "",
    val noteTitle: String = "",
    val totalQuestions: Int = 0,
    val correctCount: Int = 0,
    val rating: String = QuizRating.GOOD.code,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class QuizDifficulty(val code: String, val label: String, val promptHint: String) {
    MIXED("MIXED", "Mixed", "Mix easy, medium, and hard exam-style questions."),
    EASY("EASY", "Easy", "Focus on foundational definitions, facts, and direct recall."),
    MEDIUM("MEDIUM", "Medium", "Focus on conceptual understanding and standard exam applications."),
    HARD("HARD", "Hard", "Focus on tricky exam traps, multi-step reasoning, and subtle distinctions.");
}

sealed interface QuizGenState {
    data object Setup : QuizGenState
    data object Loading : QuizGenState
    data class Active(
        val questions: List<QuizQuestion>,
        val difficulty: QuizDifficulty = QuizDifficulty.MIXED,
        val timedMode: Boolean = false,
        val secondsPerQuestion: Int = 45
    ) : QuizGenState
    data class Error(val message: String) : QuizGenState
}

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data object Loading : ImageGenUiState
    data class Success(val bitmap: android.graphics.Bitmap) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

// --- EduGenius AI Extensions ---

enum class TaskPriority(val code: String, val label: String) {
    HIGH("HIGH", "High"),
    MEDIUM("MEDIUM", "Medium"),
    LOW("LOW", "Low");

    companion object {
        fun fromCode(raw: String?): TaskPriority =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

@Keep
@IgnoreExtraProperties
data class StudyTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "General",
    val dueLabel: String = "Today",
    val priority: String = TaskPriority.MEDIUM.code,
    val done: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExamGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examName: String = "",
    val examDateMillis: Long = 0L,
    val targetScore: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class TutorMode(val code: String, val label: String, val subtitle: String) {
    TUTOR("TUTOR", "AI Tutor", "Step-by-step concept lessons with examples"),
    DOUBT("DOUBT", "Doubt Solver", "Snap or type a question for guided solving"),
    HOMEWORK("HOMEWORK", "Homework", "Guided reasoning without just giving answers");

    companion object {
        fun fromCode(raw: String?): TutorMode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: TUTOR
    }
}

enum class TutorLanguage(val code: String, val label: String) {
    EN("EN", "English"),
    HI("HI", "हिंदी"),
    HINGLISH("HINGLISH", "Hinglish")
}

enum class ClassLevel(val code: String, val label: String) {
    CLASS_6_10("CLASS_6_10", "Class 6–10"),
    CLASS_11_12("CLASS_11_12", "Class 11–12"),
    COLLEGE("COLLEGE", "College"),
    COMPETITIVE("COMPETITIVE", "Competitive")
}

@Keep
@IgnoreExtraProperties
data class TutorMessage(
    @DocumentId val id: String = "",
    val role: String = "user",
    val mode: String = TutorMode.TUTOR.code,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsageQuota(
    @DocumentId val id: String = "",
    val userId: String = "",
    val periodMonth: String = "",
    val aiRequestsCount: Int = 0,
    val notesGenerated: Int = 0,
    val quizzesGenerated: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val FREE_MONTHLY_AI_LIMIT = 50
    }
}

enum class UsageKind {
    AI_REQUEST,
    NOTE,
    QUIZ
}

val EXAM_CENTER_PRESETS = listOf(
    "UPSC CSE",
    "SSC CGL",
    "Banking (IBPS/SBI)",
    "Railway (RRB)",
    "NEET UG",
    "JEE Main / Adv",
    "CUET",
    "State PCS",
    "Defence (NDA/CDS)",
    "Class 10 Boards",
    "Class 12 Boards"
)


