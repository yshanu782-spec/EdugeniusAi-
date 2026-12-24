package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudyNoteRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    fun observeNotes(): Flow<List<StudyNote>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notes"
        emitAll(
            db.collection("users").document(uid).collection("notes")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> parseStudyNote(doc) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(noteId: String): Flow<List<DoubtMessage>> = flow {
        val uid = requireUserId()
        require(noteId.isNotBlank()) { "Note ID must not be blank." }
        val path = "users/$uid/notes/$noteId/messages"
        emitAll(
            db.collection("users").document(uid).collection("notes")
                .document(noteId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DoubtMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createNote(note: StudyNote): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notes").document()
            docPath = docRef.path

            val safeSections = note.sections
                .take(20)
                .map { it.toFirestoreMap() }
                .ifEmpty {
                    listOf(
                        StudySection(
                            heading = "Overview",
                            content = note.summary.ifBlank { "Core concepts covered in this lecture." }
                        ).toFirestoreMap()
                    )
                }

            val safeFlashcards = note.flashcards
                .take(20)
                .filter { it.question.isNotBlank() && it.answer.isNotBlank() }
                .map { it.toFirestoreMap() }

            val payload = mapOf(
                "userId" to uid,
                "title" to note.title.trim().ifBlank { "Untitled Study Handbook" }.take(180),
                "subject" to note.subject.trim().ifBlank { "General" }.take(80),
                "examTag" to note.examTag.trim().ifBlank { "General" }.take(40),
                "language" to NoteLanguage.fromCode(note.language).code,
                "style" to NoteStyle.fromCode(note.style).code,
                "sourceUrl" to note.sourceUrl.trim().take(500),
                "sourceChannel" to note.sourceChannel.trim().take(120),
                "thumbnailUrl" to note.thumbnailUrl.trim().take(500),
                "summary" to note.summary.trim().ifBlank { "Structured study notes generated for revision." }.take(3000),
                "sections" to safeSections,
                "flashcards" to safeFlashcards,
                "readMinutes" to note.readMinutes.coerceIn(1, 180),
                "bookmarked" to note.bookmarked,
                "revised" to note.revised,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(noteId: String, bookmarked: Boolean): Result<Unit> =
        updateFields(noteId, mapOf("bookmarked" to bookmarked))

    suspend fun toggleRevised(noteId: String, revised: Boolean): Result<Unit> =
        updateFields(noteId, mapOf("revised" to revised))

    suspend fun updateTitleAndExam(noteId: String, title: String, examTag: String): Result<Unit> {
        val cleanTitle = title.trim().take(180)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Title cannot be empty."))
        return updateFields(
            noteId,
            mapOf(
                "title" to cleanTitle,
                "examTag" to examTag.trim().ifBlank { "General" }.take(40)
            )
        )
    }

    private suspend fun updateFields(noteId: String, fields: Map<String, Any>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = docRef.path
            val payload = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank." }
            val noteRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = noteRef.path
            // Clean up child messages and flashcardStates first so no orphan subcollection documents remain
            val msgSnapshot = noteRef.collection("messages").get().await()
            val fcSnapshot = noteRef.collection("flashcardStates").get().await()
            if (!msgSnapshot.isEmpty || !fcSnapshot.isEmpty) {
                val batch = db.batch()
                msgSnapshot.documents.forEach { batch.delete(it.reference) }
                fcSnapshot.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            noteRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMessage(noteId: String, role: String, text: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId/messages"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank." }
            val cleanRole = if (role == "model") "model" else "user"
            val cleanText = text.trim().take(8000)
            if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message text cannot be empty."))

            val docRef = db.collection("users").document(uid).collection("notes")
                .document(noteId).collection("messages").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "role" to cleanRole,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearMessages(noteId: String): Result<Unit> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId/messages"
        return try {
            val uid = requireUserId()
            val msgs = db.collection("users").document(uid).collection("notes")
                .document(noteId).collection("messages").get().await()
            if (!msgs.isEmpty) {
                val batch = db.batch()
                msgs.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profile/details"
        emitAll(
            db.collection("users").document(uid).collection("profile").document("details")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProfile(
        fullName: String,
        email: String,
        phoneNumber: String,
        targetExam: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profile/details"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(100)
            if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Name is required."))
            val docRef = db.collection("users").document(uid).collection("profile").document("details")
            docPath = docRef.path
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "email" to email.trim().take(160),
                        "phoneNumber" to phoneNumber.trim().take(20),
                        "targetExam" to targetExam.trim().ifBlank { "UPSC" }.take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to cleanName,
                        "email" to email.trim().take(160),
                        "phoneNumber" to phoneNumber.trim().take(20),
                        "targetExam" to targetExam.trim().ifBlank { "UPSC" }.take(40),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeQuizAttempts(): Flow<List<QuizAttempt>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/quizAttempts"
        emitAll(
            db.collection("users").document(uid).collection("quizAttempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            QuizAttempt(
                                id = doc.id,
                                userId = doc.getString("userId") ?: "",
                                noteId = doc.getString("noteId") ?: "",
                                noteTitle = doc.getString("noteTitle") ?: "",
                                totalQuestions = (doc.get("totalQuestions") as? Number)?.toInt() ?: 0,
                                correctCount = (doc.get("correctCount") as? Number)?.toInt() ?: 0,
                                rating = QuizRating.fromCode(doc.getString("rating")).code,
                                createdAt = doc.getTimestamp(
                                    "createdAt",
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                )
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordQuizAttempt(
        noteId: String,
        noteTitle: String,
        totalQuestions: Int,
        correctCount: Int,
        rating: QuizRating
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quizAttempts"
        return try {
            val uid = requireUserId()
            val safeTotal = totalQuestions.coerceIn(1, 50)
            val safeCorrect = correctCount.coerceIn(0, safeTotal)
            val docRef = db.collection("users").document(uid).collection("quizAttempts").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "noteId" to noteId.take(128).ifBlank { "general" },
                    "noteTitle" to noteTitle.trim().ifBlank { "Study Quiz" }.take(180),
                    "totalQuestions" to safeTotal,
                    "correctCount" to safeCorrect,
                    "rating" to rating.code,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- EduGenius AI: Study Planner Tasks ---

    fun observeStudyTasks(): Flow<List<StudyTask>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/studyTasks"
        emitAll(
            db.collection("users").document(uid).collection("studyTasks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            StudyTask(
                                id = doc.id,
                                userId = doc.getString("userId") ?: "",
                                title = doc.getString("title") ?: "",
                                subject = doc.getString("subject") ?: "General",
                                dueLabel = doc.getString("dueLabel") ?: "Today",
                                priority = TaskPriority.fromCode(doc.getString("priority")).code,
                                done = doc.getBoolean("done") ?: false,
                                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addStudyTask(
        title: String,
        subject: String,
        dueLabel: String,
        priority: TaskPriority
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyTasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Task title cannot be empty."))
            val docRef = db.collection("users").document(uid).collection("studyTasks").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "subject" to subject.trim().ifBlank { "General" }.take(60),
                    "dueLabel" to dueLabel.trim().ifBlank { "Today" }.take(40),
                    "priority" to priority.code,
                    "done" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleStudyTask(taskId: String, done: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyTasks/$taskId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("studyTasks").document(taskId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "done" to done,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudyTask(taskId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyTasks/$taskId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("studyTasks").document(taskId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- EduGenius AI: Exam Preparation Goals ---

    fun observeExamGoals(): Flow<List<ExamGoal>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/examGoals"
        emitAll(
            db.collection("users").document(uid).collection("examGoals")
                .orderBy("examDateMillis", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            ExamGoal(
                                id = doc.id,
                                userId = doc.getString("userId") ?: "",
                                examName = doc.getString("examName") ?: "",
                                examDateMillis = (doc.get("examDateMillis") as? Number)?.toLong() ?: 0L,
                                targetScore = doc.getString("targetScore") ?: "",
                                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addExamGoal(
        examName: String,
        examDateMillis: Long,
        targetScore: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examGoals"
        return try {
            val uid = requireUserId()
            val cleanName = examName.trim().take(60)
            if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Exam name is required."))
            val docRef = db.collection("users").document(uid).collection("examGoals").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "examName" to cleanName,
                    "examDateMillis" to examDateMillis.coerceAtLeast(0L),
                    "targetScore" to targetScore.trim().take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExamGoal(goalId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examGoals/$goalId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("examGoals").document(goalId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- EduGenius AI: Standalone AI Tutor Messages ---

    fun observeTutorMessages(): Flow<List<TutorMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/tutorMessages"
        emitAll(
            db.collection("users").document(uid).collection("tutorMessages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            TutorMessage(
                                id = doc.id,
                                role = doc.getString("role") ?: "user",
                                mode = TutorMode.fromCode(doc.getString("mode")).code,
                                text = doc.getString("text") ?: "",
                                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTutorMessage(role: String, mode: TutorMode, text: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tutorMessages"
        return try {
            val uid = requireUserId()
            val cleanRole = if (role == "model") "model" else "user"
            val cleanText = text.trim().take(8000)
            if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
            val docRef = db.collection("users").document(uid).collection("tutorMessages").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "role" to cleanRole,
                    "mode" to mode.code,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearTutorMessages(): Result<Unit> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tutorMessages"
        return try {
            val uid = requireUserId()
            val snap = db.collection("users").document(uid).collection("tutorMessages").get().await()
            if (!snap.isEmpty) {
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- EduGenius AI: Monthly Usage Quota ---

    private fun currentPeriodId(): String {
        val cal = java.util.Calendar.getInstance()
        val year = cal.get(java.util.Calendar.YEAR)
        val month = cal.get(java.util.Calendar.MONTH) + 1
        return "${year}_${month.toString().padStart(2, '0')}"
    }

    fun observeUsageQuota(): Flow<UsageQuota> = flow {
        val uid = requireUserId()
        val periodId = currentPeriodId()
        val path = "users/$uid/usage/$periodId"
        emitAll(
            db.collection("users").document(uid).collection("usage").document(periodId)
                .snapshots()
                .map { doc ->
                    if (!doc.exists()) {
                        UsageQuota(id = periodId, userId = uid, periodMonth = periodId)
                    } else {
                        UsageQuota(
                            id = doc.id,
                            userId = doc.getString("userId") ?: uid,
                            periodMonth = doc.getString("periodMonth") ?: periodId,
                            aiRequestsCount = (doc.get("aiRequestsCount") as? Number)?.toInt() ?: 0,
                            notesGenerated = (doc.get("notesGenerated") as? Number)?.toInt() ?: 0,
                            quizzesGenerated = (doc.get("quizzesGenerated") as? Number)?.toInt() ?: 0,
                            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun incrementUsage(kind: UsageKind): Result<Unit> {
        val periodId = currentPeriodId()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/usage/$periodId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("usage").document(periodId)
            docPath = docRef.path
            db.runTransaction { tx ->
                val snapshot = tx.get(docRef)
                if (!snapshot.exists()) {
                    tx.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "periodMonth" to periodId,
                            "aiRequestsCount" to 1L,
                            "notesGenerated" to if (kind == UsageKind.NOTE) 1L else 0L,
                            "quizzesGenerated" to if (kind == UsageKind.QUIZ) 1L else 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "aiRequestsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (kind == UsageKind.NOTE) {
                        updates["notesGenerated"] = FieldValue.increment(1L)
                    } else if (kind == UsageKind.QUIZ) {
                        updates["quizzesGenerated"] = FieldValue.increment(1L)
                    }
                    tx.update(docRef, updates)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- EduGenius AI: Flashcard Progress States ---

    fun observeFlashcardStates(noteId: String): Flow<Map<Int, FlashcardProgress>> = flow {
        val uid = requireUserId()
        require(noteId.isNotBlank()) { "Note ID must not be blank." }
        val path = "users/$uid/notes/$noteId/flashcardStates"
        emitAll(
            db.collection("users").document(uid).collection("notes")
                .document(noteId).collection("flashcardStates")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            val idx = (doc.get("cardIndex") as? Number)?.toInt() ?: return@mapNotNull null
                            idx to FlashcardProgress(
                                id = doc.id,
                                userId = doc.getString("userId") ?: uid,
                                cardIndex = idx,
                                favorite = doc.getBoolean("favorite") ?: false,
                                mastered = doc.getBoolean("mastered") ?: false,
                                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }.toMap()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertFlashcardState(
        noteId: String,
        cardIndex: Int,
        favorite: Boolean,
        mastered: Boolean
    ): Result<Unit> {
        val safeIdx = cardIndex.coerceIn(0, 50)
        val docId = "card_$safeIdx"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId/flashcardStates/$docId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("notes")
                .document(noteId).collection("flashcardStates").document(docId)
            docPath = docRef.path
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "favorite" to favorite,
                        "mastered" to mastered,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "cardIndex" to safeIdx,
                        "favorite" to favorite,
                        "mastered" to mastered,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetFlashcardStates(noteId: String): Result<Unit> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId/flashcardStates"
        return try {
            val uid = requireUserId()
            val snap = db.collection("users").document(uid).collection("notes")
                .document(noteId).collection("flashcardStates").get().await()
            if (!snap.isEmpty) {
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun parseStudyNote(doc: DocumentSnapshot): StudyNote? {
        return try {
            val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
            val rawSections = (data["sections"] as? List<*>) ?: emptyList<Any>()
            val sections = rawSections.mapNotNull { item ->
                val map = item as? Map<*, *> ?: return@mapNotNull null
                StudySection(
                    heading = map["heading"] as? String ?: "",
                    content = map["content"] as? String ?: "",
                    keyTerms = (map["keyTerms"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                    examTip = map["examTip"] as? String ?: "",
                    exampleTitle = map["exampleTitle"] as? String ?: "",
                    exampleSteps = (map["exampleSteps"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                    exampleAnswer = map["exampleAnswer"] as? String ?: ""
                )
            }
            val rawCards = (data["flashcards"] as? List<*>) ?: emptyList<Any>()
            val flashcards = rawCards.mapNotNull { item ->
                val map = item as? Map<*, *> ?: return@mapNotNull null
                Flashcard(
                    question = map["question"] as? String ?: "",
                    answer = map["answer"] as? String ?: ""
                )
            }
            StudyNote(
                id = doc.id,
                userId = data["userId"] as? String ?: "",
                title = data["title"] as? String ?: "",
                subject = data["subject"] as? String ?: "General",
                examTag = data["examTag"] as? String ?: "General",
                language = NoteLanguage.fromCode(data["language"] as? String).code,
                style = NoteStyle.fromCode(data["style"] as? String).code,
                sourceUrl = data["sourceUrl"] as? String ?: "",
                sourceChannel = data["sourceChannel"] as? String ?: "",
                thumbnailUrl = data["thumbnailUrl"] as? String ?: "",
                summary = data["summary"] as? String ?: "",
                sections = sections,
                flashcards = flashcards,
                readMinutes = (data["readMinutes"] as? Number)?.toInt() ?: 5,
                bookmarked = data["bookmarked"] as? Boolean ?: false,
                revised = data["revised"] as? Boolean ?: false,
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, doc.reference.path)
            null
        }
    }
}
