package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.QuizDifficulty
import com.example.data.QuizGenState
import com.example.data.QuizQuestion
import com.example.data.QuizRating
import com.example.data.StudyNote
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickQuizScreen(
    note: StudyNote,
    quizState: QuizGenState,
    onStartQuiz: (questionCount: Int, difficulty: QuizDifficulty, timedMode: Boolean, secondsPerQuestion: Int) -> Unit,
    onRetakeQuestions: (questions: List<QuizQuestion>, difficulty: QuizDifficulty, timedMode: Boolean, secondsPerQuestion: Int) -> Unit,
    onResetQuiz: () -> Unit,
    onFinishQuiz: (total: Int, correct: Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var desiredCount by remember { mutableIntStateOf(5) }
    var selectedDifficulty by remember { mutableStateOf(QuizDifficulty.MIXED) }
    var timedMode by remember { mutableStateOf(false) }
    var secondsPerQuestion by remember { mutableIntStateOf(45) }

    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedOption by remember { mutableStateOf<Int?>(null) }
    var correctScore by remember { mutableIntStateOf(0) }
    var showResult by remember { mutableStateOf(false) }
    var timedOut by remember { mutableStateOf(false) }
    var remainingSeconds by remember { mutableIntStateOf(0) }
    val userAnswers = remember { mutableStateListOf<Int?>() }

    // Reset local runner state whenever a new quiz starts
    LaunchedEffect(quizState) {
        if (quizState is QuizGenState.Active) {
            currentIndex = 0
            selectedOption = null
            correctScore = 0
            showResult = false
            timedOut = false
            userAnswers.clear()
            remainingSeconds = if (quizState.timedMode) {
                (quizState.questions.size * quizState.secondsPerQuestion).coerceAtLeast(15)
            } else 0
        }
    }

    // Live countdown timer when Timed Practice Test mode is active
    LaunchedEffect(quizState, showResult) {
        if (quizState is QuizGenState.Active && quizState.timedMode && !showResult) {
            while (remainingSeconds > 0) {
                delay(1000L)
                remainingSeconds -= 1
            }
            if (remainingSeconds <= 0 && !showResult) {
                timedOut = true
                showResult = true
                onFinishQuiz(quizState.questions.size, correctScore)
            }
        }
    }

    val activeState = quizState as? QuizGenState.Active

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (activeState?.timedMode == true) "Timed Practice Test" else "Quick Revise Quiz",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("quiz_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (activeState != null && activeState.timedMode && !showResult) {
                        val isLow = remainingSeconds <= 30
                        val mins = remainingSeconds / 60
                        val secs = remainingSeconds % 60
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = if (isLow) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .testTag("quiz_timer_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "Remaining time",
                                    tint = if (isLow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "%02d:%02d".format(mins, secs),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLow) MaterialTheme.colorScheme.onErrorContainer
                                    else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (quizState) {
                QuizGenState.Setup, is QuizGenState.Error -> {
                    QuizSetupView(
                        desiredCount = desiredCount,
                        difficulty = selectedDifficulty,
                        timedMode = timedMode,
                        secondsPerQuestion = secondsPerQuestion,
                        errorMessage = (quizState as? QuizGenState.Error)?.message,
                        onCountChange = { desiredCount = it },
                        onDifficultyChange = { selectedDifficulty = it },
                        onTimedModeChange = { timedMode = it },
                        onSecondsPerQuestionChange = { secondsPerQuestion = it },
                        onStart = {
                            onStartQuiz(desiredCount, selectedDifficulty, timedMode, secondsPerQuestion)
                        }
                    )
                }

                QuizGenState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(strokeWidth = 3.dp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Generating $desiredCount ${selectedDifficulty.label} MCQs…",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (timedMode) "Preparing your timed practice test from this handbook."
                            else "Crafting exam-level options & explanations from your handbook.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is QuizGenState.Active -> {
                    val questions = quizState.questions
                    if (showResult) {
                        val incorrectQuestions = questions.filterIndexed { idx, q ->
                            userAnswers.getOrNull(idx) != q.correctIndex
                        }
                        QuizResultView(
                            questions = questions,
                            userAnswers = userAnswers.toList(),
                            correctCount = correctScore,
                            timedOut = timedOut,
                            incorrectCount = incorrectQuestions.size,
                            onRetakeIncorrect = {
                                if (incorrectQuestions.isNotEmpty()) {
                                    onRetakeQuestions(
                                        incorrectQuestions,
                                        quizState.difficulty,
                                        quizState.timedMode,
                                        quizState.secondsPerQuestion
                                    )
                                }
                            },
                            onRetry = { onResetQuiz() },
                            onBackToNotes = onBack
                        )
                    } else if (questions.isNotEmpty()) {
                        val currentQ = questions[currentIndex.coerceIn(0, questions.lastIndex)]
                        QuizQuestionView(
                            question = currentQ,
                            index = currentIndex,
                            total = questions.size,
                            score = correctScore,
                            difficultyLabel = quizState.difficulty.label,
                            selectedOption = selectedOption,
                            onSelectOption = { idx ->
                                if (selectedOption == null) {
                                    selectedOption = idx
                                    while (userAnswers.size < currentIndex) {
                                        userAnswers.add(null)
                                    }
                                    userAnswers.add(idx)
                                    if (idx == currentQ.correctIndex) {
                                        correctScore += 1
                                    }
                                }
                            },
                            onNext = {
                                if (currentIndex + 1 < questions.size) {
                                    currentIndex += 1
                                    selectedOption = null
                                } else {
                                    showResult = true
                                    onFinishQuiz(questions.size, correctScore)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizSetupView(
    desiredCount: Int,
    difficulty: QuizDifficulty,
    timedMode: Boolean,
    secondsPerQuestion: Int,
    errorMessage: String?,
    onCountChange: (Int) -> Unit,
    onDifficultyChange: (QuizDifficulty) -> Unit,
    onTimedModeChange: (Boolean) -> Unit,
    onSecondsPerQuestionChange: (Int) -> Unit,
    onStart: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Quiz,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Configure Practice Test",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Set question count, difficulty level, and timed or untimed mode.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Question Count Config Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$desiredCount",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "QUESTIONS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Slider(
                    value = desiredCount.toFloat(),
                    onValueChange = { onCountChange(it.roundToInt()) },
                    valueRange = 3f..20f,
                    steps = 16,
                    modifier = Modifier.testTag("quiz_count_slider")
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5, 10, 15, 20).forEach { preset ->
                        val active = desiredCount == preset
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onCountChange(preset) }
                                .testTag("quiz_preset_$preset")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$preset Qs",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Difficulty Filter Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Difficulty Level",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuizDifficulty.entries.forEach { diff ->
                        FilterChip(
                            selected = difficulty == diff,
                            onClick = { onDifficultyChange(diff) },
                            label = { Text(diff.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier.testTag("quiz_diff_${diff.code.lowercase()}")
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Timed vs Untimed Mode Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Test Mode",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeSelectTile(
                        icon = Icons.Rounded.TimerOff,
                        label = "Untimed",
                        subtitle = "Learn at your pace",
                        selected = !timedMode,
                        onClick = { onTimedModeChange(false) },
                        tag = "quiz_mode_untimed",
                        modifier = Modifier.weight(1f)
                    )
                    ModeSelectTile(
                        icon = Icons.Rounded.Timer,
                        label = "Timed",
                        subtitle = "${(desiredCount * secondsPerQuestion) / 60}m ${(desiredCount * secondsPerQuestion) % 60}s total",
                        selected = timedMode,
                        onClick = { onTimedModeChange(true) },
                        tag = "quiz_mode_timed",
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(visible = timedMode) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        Text(
                            text = "Pace per question",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(30, 45, 60, 90).forEach { sec ->
                                FilterChip(
                                    selected = secondsPerQuestion == sec,
                                    onClick = { onSecondsPerQuestionChange(sec) },
                                    label = { Text("${sec}s") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = onStart,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("start_quiz_button")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (timedMode) "Start Timed Test ($desiredCount Qs)" else "Start $desiredCount-Question Quiz",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ModeSelectTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QuizQuestionView(
    question: QuizQuestion,
    index: Int,
    total: Int,
    score: Int,
    difficultyLabel: String,
    selectedOption: Int?,
    onSelectOption: (Int) -> Unit,
    onNext: () -> Unit
) {
    val progress = (index + 1f) / total.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(350),
        label = "quizProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        // Top Progress + Score Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Q ${index + 1}/$total  •  ${difficultyLabel.uppercase()}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer
            ) {
                Text(
                    text = "Score: $score",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(6.dp))
        )

        Spacer(modifier = Modifier.height(18.dp))

        AnimatedContent(
            targetState = index to question,
            transitionSpec = {
                (slideInHorizontally(tween(280)) { it / 2 } + fadeIn(tween(280))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 2 } + fadeOut(tween(220)))
            },
            label = "questionTransition",
            modifier = Modifier.weight(1f)
        ) { (_, q) ->
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = q.question,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                q.options.forEachIndexed { optIdx, optText ->
                    val isAnswered = selectedOption != null
                    val isCorrect = optIdx == q.correctIndex
                    val isChosen = optIdx == selectedOption

                    val bgColor by animateColorAsState(
                        targetValue = when {
                            !isAnswered -> MaterialTheme.colorScheme.surfaceContainerLowest
                            isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
                            isChosen -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        animationSpec = tween(250),
                        label = "optBg"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = when {
                            !isAnswered -> MaterialTheme.colorScheme.outlineVariant
                            isCorrect -> MaterialTheme.colorScheme.tertiary
                            isChosen -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        },
                        animationSpec = tween(250),
                        label = "optBorder"
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (isChosen) 0.985f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "optScale"
                    )

                    val letter = ('A' + optIdx).toString()

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = bgColor,
                        border = BorderStroke(if (isAnswered && (isCorrect || isChosen)) 2.dp else 1.dp, borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .scale(scale)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = !isAnswered) { onSelectOption(optIdx) }
                            .testTag("quiz_option_$optIdx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isAnswered && isCorrect -> MaterialTheme.colorScheme.tertiary
                                            isAnswered && isChosen -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.primaryContainer
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = letter,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAnswered && (isCorrect || isChosen)) Color.White
                                    else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }

                            Text(
                                text = optText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )

                            if (isAnswered && isCorrect) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Correct", tint = MaterialTheme.colorScheme.tertiary)
                            } else if (isAnswered && isChosen) {
                                Icon(Icons.Rounded.Cancel, contentDescription = "Incorrect", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = selectedOption != null) {
                    val gotItRight = selectedOption == q.correctIndex
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (gotItRight) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (gotItRight) "Sahi Jawab! ✓" else "Explanation",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (gotItRight) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = q.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = selectedOption != null) {
            Button(
                onClick = onNext,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .height(54.dp)
                    .testTag("quiz_next_button")
            ) {
                Text(
                    text = if (index + 1 < total) "Next Question" else "See My Score",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
            }
        }
    }
}

@Composable
private fun QuizResultView(
    questions: List<QuizQuestion>,
    userAnswers: List<Int?>,
    correctCount: Int,
    timedOut: Boolean,
    incorrectCount: Int,
    onRetakeIncorrect: () -> Unit,
    onRetry: () -> Unit,
    onBackToNotes: () -> Unit
) {
    val total = questions.size.coerceAtLeast(1)
    val percent = ((correctCount * 100f) / total).roundToInt()
    val rating = QuizRating.fromScore(correctCount, total)

    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateTrigger = true }

    val sweepAngle by animateFloatAsState(
        targetValue = if (animateTrigger) (correctCount.toFloat() / total) * 360f else 0f,
        animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
        label = "scoreSweep"
    )
    val burstProgress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
        label = "burstProgress"
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0.4f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "badgeScale"
    )

    val ringColor = when (rating) {
        QuizRating.EXCELLENT -> MaterialTheme.colorScheme.tertiary
        QuizRating.GOOD -> MaterialTheme.colorScheme.secondary
        QuizRating.NEEDS_PRACTICE -> MaterialTheme.colorScheme.error
    }
    val ratingIcon = when (rating) {
        QuizRating.EXCELLENT -> Icons.Rounded.EmojiEvents
        QuizRating.GOOD -> Icons.Rounded.ThumbUp
        QuizRating.NEEDS_PRACTICE -> Icons.Rounded.TrendingUp
    }

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val particleColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primaryContainer
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (timedOut) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(
                        text = "Time's up! Your test was submitted automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Box(
            modifier = Modifier.size(200.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (rating != QuizRating.NEEDS_PRACTICE) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxR = size.minDimension * 0.49f
                    for (i in 0 until 14) {
                        val angle = (i * (360f / 14f)) * (Math.PI / 180.0)
                        val r = 64.dp.toPx() + (maxR - 64.dp.toPx()) * burstProgress
                        val x = center.x + cos(angle).toFloat() * r
                        val y = center.y + sin(angle).toFloat() * r
                        val alpha = (1f - burstProgress * 0.55f).coerceIn(0f, 1f)
                        drawCircle(
                            color = particleColors[i % particleColors.size].copy(alpha = alpha),
                            radius = (6f - burstProgress * 2.5f).coerceAtLeast(2.5f).dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }

                val stroke = 14.dp.toPx()
                val arcSize = 144.dp.toPx()
                val topLeft = Offset((size.width - arcSize) / 2f, (size.height - arcSize) / 2f)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(arcSize, arcSize),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(arcSize, arcSize),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.displaySmall,
                    color = ringColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$correctCount / $total",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Surface(
            shape = RoundedCornerShape(100.dp),
            color = ringColor.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, ringColor),
            modifier = Modifier.scale(badgeScale)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(ratingIcon, contentDescription = null, tint = ringColor)
                Text(
                    text = rating.label,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ringColor
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = rating.hinglishSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatMiniBox("Correct", "$correctCount", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
            StatMiniBox("Wrong", "$incorrectCount", MaterialTheme.colorScheme.error, Modifier.weight(1f))
            StatMiniBox("Accuracy", "$percent%", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (incorrectCount > 0) {
            Button(
                onClick = onRetakeIncorrect,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("quiz_retake_incorrect_button")
            ) {
                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Retake $incorrectCount Incorrect Questions")
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onBackToNotes,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Text("Back to Notes")
            }
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("quiz_retry_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Quiz")
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "Answer Review",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.align(Alignment.Start)
        )
        Spacer(modifier = Modifier.height(8.dp))

        questions.forEachIndexed { idx, q ->
            val picked = userAnswers.getOrNull(idx)
            val right = picked == q.correctIndex
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(
                    1.dp,
                    if (right) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "${idx + 1}. ${q.question}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Correct: ${q.options.getOrNull(q.correctIndex).orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!right) {
                        Text(
                            text = if (picked != null) "You picked: ${q.options.getOrNull(picked).orEmpty()}"
                            else "Not answered before time ran out",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
