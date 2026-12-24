package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "StudyAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class StudyAiService {

    private val sectionSchema = Schema.obj(
        properties = mapOf(
            "heading" to Schema.string(description = "Clear chronological topic heading"),
            "content" to Schema.string(description = "Comprehensive yet concise textbook-style explanation in clean paragraphs or numbered points"),
            "keyTerms" to Schema.array(
                items = Schema.string(),
                description = "3 to 6 high-yield key terms, articles, formulas, dates, or names"
            ),
            "examTip" to Schema.string(description = "High-yield exam trap or memory trick for this topic"),
            "exampleTitle" to Schema.string(description = "Optional worked example title, empty string if not applicable"),
            "exampleSteps" to Schema.array(
                items = Schema.string(),
                description = "Step-by-step worked solution or case analysis steps (0 to 5 items)"
            ),
            "exampleAnswer" to Schema.string(description = "Final concise answer or takeaway from the worked example")
        )
    )

    private val flashcardSchema = Schema.obj(
        properties = mapOf(
            "question" to Schema.string(description = "Active recall exam question"),
            "answer" to Schema.string(description = "Crisp accurate answer")
        )
    )

    private val handbookSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise handbook title"),
            "subject" to Schema.string(description = "Subject name such as Polity, Physics, History, Economy, Biology, Maths"),
            "summary" to Schema.string(description = "Executive overview in 2 to 4 crisp sentences"),
            "readMinutes" to Schema.integer(description = "Estimated revision reading time in minutes between 2 and 20"),
            "sections" to Schema.array(
                items = sectionSchema,
                description = "4 to 6 structured chronological topic sections"
            ),
            "flashcards" to Schema.array(
                items = flashcardSchema,
                description = "4 to 6 high-yield recall flashcards"
            )
        )
    )

    private val handbookSystemInstruction = content {
        text(
            "You are an expert academic handbook author for Indian and global competitive exams (UPSC, State PCS, SSC, Banking, Railways, JEE, NEET, Board exams). " +
                "Convert the provided lecture details, transcript, topic, or whiteboard/page image into clean, print-ready, textbook-grade structured class notes. " +
                "Keep worked examples step-by-step instead of jumping straight to the answer. Highlight exact names, articles, formulas, dates, and definitions in keyTerms. " +
                "Strictly follow the requested output language: if Hindi (HI) is requested, write ALL headings, explanations, keyTerms, tips, worked examples, and flashcards in natural, clear Devanagari Hindi (technical terms/formulas may keep standard English symbols in brackets when helpful for exam clarity). " +
                "If English (EN) is requested, write everything in crisp academic English. Never include markdown asterisks like ** inside JSON strings."
        )
    }

    private fun handbookConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = handbookSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryHandbookModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = handbookConfig(ThinkingLevel.LOW),
            systemInstruction = handbookSystemInstruction
        )
    }

    private val fallbackHandbookModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = handbookConfig(ThinkingLevel.MINIMAL),
            systemInstruction = handbookSystemInstruction
        )
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = chatConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = chatConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateHandbook(
        topicOrNotes: String,
        language: NoteLanguage,
        style: NoteStyle,
        examTag: String,
        youtubeMeta: YouTubeMeta?,
        attachedImage: Bitmap?,
        onProgressChars: (Int) -> Unit
    ): StudyNote {
        val styleGuidance = when (style) {
            NoteStyle.HANDBOOK ->
                "Create a complete Exam Handbook with 5-6 detailed chronological sections, worked step-by-step examples wherever applicable, exam traps, and 5 recall flashcards."
            NoteStyle.QUICK ->
                "Create a crisp Quick Revision Sheet with 4-5 ultra-scannable high-yield sections focused on dates, formulas, key facts, and 5 rapid-fire recall flashcards."
            NoteStyle.DEEP ->
                "Create a Deep Concept Guide with 5-6 thorough sections using clear analogies, step-by-step derivations/case examples, common misconceptions, and 6 concept-check flashcards."
        }

        val languageInstruction = when (language) {
            NoteLanguage.EN -> "OUTPUT LANGUAGE: English (clear, structured academic English)."
            NoteLanguage.HI -> "OUTPUT LANGUAGE: Hindi (Devanagari लिपि में सरल और सटीक हिंदी नोट्स). Keep standard numbers/symbols/acronyms accurate."
        }

        val promptBuilder = StringBuilder()
        promptBuilder.appendLine(languageInstruction)
        promptBuilder.appendLine("TARGET EXAM: $examTag")
        promptBuilder.appendLine("FORMAT STYLE: $styleGuidance")
        if (youtubeMeta != null) {
            promptBuilder.appendLine("YOUTUBE LECTURE TITLE: ${youtubeMeta.title}")
            if (youtubeMeta.channelName.isNotBlank()) {
                promptBuilder.appendLine("CHANNEL / TEACHER: ${youtubeMeta.channelName}")
            }
            promptBuilder.appendLine("VIDEO URL: ${youtubeMeta.videoUrl}")
        }
        if (topicOrNotes.isNotBlank()) {
            promptBuilder.appendLine()
            promptBuilder.appendLine("SOURCE LECTURE TRANSCRIPT / NOTES / TOPIC:")
            promptBuilder.appendLine(topicOrNotes.trim().take(18000))
        } else if (attachedImage != null) {
            promptBuilder.appendLine()
            promptBuilder.appendLine("Read and extract all study content, diagrams, equations, or notes visible in the attached image and organize them into a clean handbook.")
        } else if (youtubeMeta != null) {
            promptBuilder.appendLine()
            promptBuilder.appendLine("No transcript was pasted. Based on the lecture title, channel expertise, and exam focus above, create a comprehensive exam-oriented study handbook covering every standard syllabus concept taught under this lecture title.")
        }

        val promptContent = content {
            text(promptBuilder.toString())
            if (attachedImage != null) {
                image(attachedImage)
            }
        }

        val jsonString = runWithFallback(
            primary = primaryHandbookModel,
            fallback = fallbackHandbookModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressChars(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }

        return parseHandbookJson(
            rawJson = jsonString,
            language = language,
            style = style,
            examTag = examTag,
            youtubeMeta = youtubeMeta
        )
    }

    private fun parseHandbookJson(
        rawJson: String,
        language: NoteLanguage,
        style: NoteStyle,
        examTag: String,
        youtubeMeta: YouTubeMeta?
    ): StudyNote {
        val root = JSONObject(rawJson)
        val title = root.optString("title", youtubeMeta?.title ?: "Study Handbook").trim()
        val subject = root.optString("subject", "General").trim()
        val summary = root.optString("summary", "").trim()
        val readMinutes = root.optInt("readMinutes", 6).coerceIn(1, 180)

        val sectionsJson = root.optJSONArray("sections")
        val sections = mutableListOf<StudySection>()
        if (sectionsJson != null) {
            for (i in 0 until sectionsJson.length()) {
                val obj = sectionsJson.optJSONObject(i) ?: continue
                val keyTermsArr = obj.optJSONArray("keyTerms")
                val keyTerms = mutableListOf<String>()
                if (keyTermsArr != null) {
                    for (k in 0 until keyTermsArr.length()) {
                        val term = keyTermsArr.optString(k, "").trim()
                        if (term.isNotEmpty()) keyTerms.add(term)
                    }
                }
                val stepsArr = obj.optJSONArray("exampleSteps")
                val steps = mutableListOf<String>()
                if (stepsArr != null) {
                    for (s in 0 until stepsArr.length()) {
                        val step = stepsArr.optString(s, "").trim()
                        if (step.isNotEmpty()) steps.add(step)
                    }
                }
                sections.add(
                    StudySection(
                        heading = obj.optString("heading", "Section ${i + 1}").trim(),
                        content = obj.optString("content", "").trim(),
                        keyTerms = keyTerms,
                        examTip = obj.optString("examTip", "").trim(),
                        exampleTitle = obj.optString("exampleTitle", "").trim(),
                        exampleSteps = steps,
                        exampleAnswer = obj.optString("exampleAnswer", "").trim()
                    )
                )
            }
        }

        val flashcardsJson = root.optJSONArray("flashcards")
        val flashcards = mutableListOf<Flashcard>()
        if (flashcardsJson != null) {
            for (i in 0 until flashcardsJson.length()) {
                val obj = flashcardsJson.optJSONObject(i) ?: continue
                val q = obj.optString("question", "").trim()
                val a = obj.optString("answer", "").trim()
                if (q.isNotEmpty() && a.isNotEmpty()) {
                    flashcards.add(Flashcard(question = q, answer = a))
                }
            }
        }

        return StudyNote(
            title = title.ifBlank { youtubeMeta?.title ?: "Study Handbook" },
            subject = subject.ifBlank { "General" },
            examTag = examTag.ifBlank { "General" },
            language = language.code,
            style = style.code,
            sourceUrl = youtubeMeta?.videoUrl.orEmpty(),
            sourceChannel = youtubeMeta?.channelName.orEmpty(),
            thumbnailUrl = youtubeMeta?.thumbnailUrl.orEmpty(),
            summary = summary.ifBlank { "Structured revision notes ready for exam preparation." },
            sections = sections,
            flashcards = flashcards,
            readMinutes = readMinutes
        )
    }

    suspend fun askDoubtStream(
        note: StudyNote,
        previousMessages: List<DoubtMessage>,
        userQuestion: String,
        onChunk: (String) -> Unit
    ): String {
        val contextSummary = buildString {
            appendLine("You are the EduGenius AI interactive study assistant.")
            appendLine("Answer the student's doubt clearly, concisely, and accurately based on this handbook.")
            appendLine("Match the language the student writes in (English, Hindi, or Hinglish); otherwise default to ${NoteLanguage.fromCode(note.language).label}.")
            appendLine("Use simple bullet points or numbered steps when helpful. Avoid raw markdown noise like ###.")
            appendLine()
            appendLine("=== HANDBOOK CONTEXT ===")
            appendLine("Title: ${note.title}")
            appendLine("Subject: ${note.subject} | Exam: ${note.examTag}")
            appendLine("Summary: ${note.summary}")
            note.sections.forEachIndexed { idx, s ->
                appendLine("Section ${idx + 1}: ${s.heading}")
                appendLine(s.content.take(900))
                if (s.keyTerms.isNotEmpty()) appendLine("Key Terms: ${s.keyTerms.joinToString(", ")}")
                if (s.examTip.isNotBlank()) appendLine("Exam Tip: ${s.examTip}")
                if (s.exampleTitle.isNotBlank()) {
                    appendLine("Worked Example (${s.exampleTitle}): ${s.exampleSteps.joinToString(" -> ")} | Answer: ${s.exampleAnswer}")
                }
            }
        }

        val chatHistory = mutableListOf<Content>(
            content("user") { text(contextSummary) },
            content("model") { text("Understood! I have this handbook ready. Ask me any doubt, request examples, Hindi/English explanations, or quick MCQs.") }
        )
        previousMessages.takeLast(12).forEach { msg ->
            chatHistory.add(
                content(if (msg.role == "model") "model" else "user") {
                    text(msg.text)
                }
            )
        }

        return runWithFallback(
            primary = primaryChatModel,
            fallback = fallbackChatModel
        ) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userQuestion).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    // --- QUICK QUIZ MCQ GENERATION (Structured JSON) ---

    private val quizQuestionSchema = Schema.obj(
        properties = mapOf(
            "question" to Schema.string(description = "Clear exam-style MCQ question"),
            "options" to Schema.array(
                items = Schema.string(),
                description = "Exactly 4 distinct plausible answer choices"
            ),
            "correctIndex" to Schema.integer(description = "Zero-based index of the correct option (0, 1, 2, or 3)"),
            "explanation" to Schema.string(description = "Crisp 1-2 sentence explanation of why the answer is right")
        )
    )

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = quizQuestionSchema,
                description = "Requested number of unique MCQs strictly based on the handbook"
            )
        )
    )

    private fun quizConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = quizSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = quizConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = quizConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun generateQuizQuestions(
        note: StudyNote,
        count: Int,
        difficulty: QuizDifficulty = QuizDifficulty.MIXED
    ): List<QuizQuestion> {
        val safeCount = count.coerceIn(3, 20)
        val langLabel = if (note.language == NoteLanguage.HI.code) "Hindi (Devanagari)" else "English"
        val prompt = buildString {
            appendLine("Create EXACTLY $safeCount high-yield exam-style multiple-choice questions (MCQs) in $langLabel strictly based on the study handbook below.")
            appendLine("Every question must have EXACTLY 4 distinct options and a valid correctIndex between 0 and 3.")
            appendLine("DIFFICULTY (${difficulty.label}): ${difficulty.promptHint} Avoid duplicate questions.")
            appendLine()
            appendLine("TITLE: ${note.title} | EXAM: ${note.examTag} | SUBJECT: ${note.subject}")
            appendLine("SUMMARY: ${note.summary}")
            note.sections.forEachIndexed { idx, s ->
                appendLine("Section ${idx + 1}: ${s.heading}")
                appendLine(s.content.take(900))
                if (s.keyTerms.isNotEmpty()) appendLine("Key terms: ${s.keyTerms.joinToString(", ")}")
                if (s.examTip.isNotBlank()) appendLine("Exam tip: ${s.examTip}")
            }
            if (note.flashcards.isNotEmpty()) {
                appendLine("Recall points: " + note.flashcards.joinToString(" | ") { "${it.question} -> ${it.answer}" })
            }
        }

        val rawJson = runWithFallback(
            primary = primaryQuizModel,
            fallback = fallbackQuizModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) throw IllegalStateException("AI returned empty quiz data.")
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("questions") ?: return emptyList()
        val parsed = mutableListOf<QuizQuestion>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val qText = obj.optString("question", "").trim()
            val optArr = obj.optJSONArray("options") ?: continue
            val options = mutableListOf<String>()
            for (o in 0 until optArr.length()) {
                val opt = optArr.optString(o, "").trim()
                if (opt.isNotEmpty()) options.add(opt)
            }
            if (qText.isEmpty() || options.size < 2) continue
            val finalOptions = options.take(4)
            val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, finalOptions.lastIndex)
            val explanation = obj.optString("explanation", "Review this topic in the handbook above.").trim()
            parsed.add(
                QuizQuestion(
                    question = qText,
                    options = finalOptions,
                    correctIndex = correctIdx,
                    explanation = explanation
                )
            )
        }
        return parsed
    }

    // --- AI PROFESSIONAL MIND MAP IMAGE (Gemini Nano Banana 2.1) ---

    private val mindMapImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    suspend fun generateMindMapImage(note: StudyNote): Bitmap? {
        val branchSummary = note.sections.take(6).joinToString("; ") { sec ->
            val terms = sec.keyTerms.take(3).joinToString(", ")
            if (terms.isNotBlank()) "${sec.heading} ($terms)" else sec.heading
        }
        val prompt = buildString {
            append("Design a clean, ultra-professional educational mind map infographic diagram on a warm cream ivory (#FBF8F3) background. ")
            append("Central hub node labeled '${note.title.take(48)}' in deep academic indigo-blue (#1E4E79). ")
            append("Radiating curved color-coded branches using indigo-blue (#1E4E79), warm amber (#D9822B), and sage emerald (#2A7F62) for these exact topics: $branchSummary. ")
            append("Add crisp small minimalist flat icons beside each main branch. Sharp modern editorial textbook infographic style, balanced symmetrical layout, super legible clean typography, generous padding, zero watermarks, high contrast.")
        }

        // Realistic 60-second timeout for image synthesis
        return withTimeout(60_000L) {
            val response = mindMapImageModel.generateContent(prompt)
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        }
    }

    // --- STANDALONE AI TUTOR / DOUBT SOLVER / HOMEWORK HELPER (Multimodal Streaming) ---

    suspend fun askTutorStream(
        mode: TutorMode,
        classLevel: ClassLevel,
        language: TutorLanguage,
        history: List<TutorMessage>,
        userQuestion: String,
        attachedImage: Bitmap?,
        onChunk: (String) -> Unit
    ): String {
        val modeInstructions = when (mode) {
            TutorMode.TUTOR ->
                "Act as a patient, encouraging EduGenius AI Tutor. Explain concepts step by step with simple analogies, a clear worked example, and one quick check-for-understanding question at the end."
            TutorMode.DOUBT ->
                "Act as the EduGenius AI Doubt Solver. Read the question (and attached image if present), identify the underlying concept/formula, solve it step by step clearly, and finish with one similar practice question for the student. Never invent facts if something is unreadable or uncertain—say so clearly."
            TutorMode.HOMEWORK ->
                "Act as the EduGenius AI Homework Helper. Guide the student's reasoning step by step so they truly understand the method rather than just copying the final answer. Break exercises into clear numbered hints and reasoning steps."
        }

        val langInstruction = when (language) {
            TutorLanguage.EN -> "Respond in clear, simple English."
            TutorLanguage.HI -> "Respond in natural, simple Devanagari Hindi (keep formulas/symbols standard)."
            TutorLanguage.HINGLISH -> "Respond in natural, friendly Hinglish (Hindi written in Roman script mixed with clear English academic terms)."
        }

        val systemPrimer = buildString {
            appendLine(modeInstructions)
            appendLine("Student Level: ${classLevel.label}.")
            appendLine(langInstruction)
            appendLine("Keep answers structured with clean bullet points or numbered steps. Avoid raw markdown headers like ###.")
        }

        val chatHistory = mutableListOf<Content>(
            content("user") { text(systemPrimer) },
            content("model") { text("Ready! Share your question, topic, or photo and I will guide you step by step.") }
        )

        history.takeLast(12).forEach { msg ->
            chatHistory.add(
                content(if (msg.role == "model") "model" else "user") {
                    text(msg.text)
                }
            )
        }

        val userTurn = content("user") {
            text(
                userQuestion.ifBlank {
                    "Please read the question or problem in this image and explain the solution step by step."
                }
            )
            if (attachedImage != null) {
                image(attachedImage)
            }
        }

        return runWithFallback(
            primary = primaryChatModel,
            fallback = fallbackChatModel
        ) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userTurn).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }
}
