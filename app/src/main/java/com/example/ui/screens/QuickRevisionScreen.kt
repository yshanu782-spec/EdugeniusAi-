package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NoteLanguage
import com.example.data.StudyNote

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickRevisionScreen(
    note: StudyNote,
    onSharePdf: () -> Unit,
    onPrintPdf: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val allKeyTerms = remember(note) {
        note.sections.flatMap { it.keyTerms }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    val keyTips = remember(note) {
        note.sections.mapNotNull { sec ->
            if (sec.examTip.isBlank()) null else sec.heading to sec.examTip
        }
    }
    val formulasAndFacts = remember(note) {
        val out = mutableListOf<Pair<String, String>>()
        note.sections.forEach { sec ->
            if (sec.exampleAnswer.isNotBlank()) {
                val label = sec.exampleTitle.ifBlank { sec.heading }
                out.add(label to sec.exampleAnswer)
            }
            sec.content.split('\n', '.').map { it.trim() }.forEach { line ->
                val looksImportant = line.length in 18..180 && (
                    line.contains("=") ||
                        line.contains("%") ||
                        line.contains("Article", ignoreCase = true) ||
                        line.contains("Act", ignoreCase = true) ||
                        line.contains("Formula", ignoreCase = true) ||
                        Regex("\\b(1[5-9]\\d{2}|20\\d{2})\\b").containsMatchIn(line)
                    )
                if (looksImportant && out.size < 10) {
                    out.add(sec.heading to line)
                }
            }
        }
        out.distinctBy { it.second }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "One-Page Quick Revision",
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
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("quick_revision_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to handbook")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onPrintPdf,
                        modifier = Modifier.testTag("quick_revision_print_button")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = "Print handbook PDF")
                    }
                    IconButton(
                        onClick = onSharePdf,
                        modifier = Modifier.testTag("quick_revision_share_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Share handbook PDF")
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 740.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Sheet Banner
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "CHEAT SHEET  •  ${note.examTag.uppercase()}  •  ${if (note.language == NoteLanguage.HI.code) "HINDI" else "ENGLISH"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = note.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f)
                        )
                    }
                }

                // Definitions & Key Terms Matrix
                if (allKeyTerms.isNotEmpty()) {
                    RevisionSheetSection(
                        title = "Key Definitions & Terms",
                        icon = Icons.Rounded.Bookmark
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allKeyTerms.forEach { term ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = term,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Formulas, Dates & Key Facts
                if (formulasAndFacts.isNotEmpty()) {
                    RevisionSheetSection(
                        title = "Key Formulas, Dates & Facts",
                        icon = Icons.Rounded.AutoAwesome
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            formulasAndFacts.forEach { (sourceHeading, fact) ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = sourceHeading,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = fact,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Exam Traps & Memory Tips
                if (keyTips.isNotEmpty()) {
                    RevisionSheetSection(
                        title = "Last-Minute Exam Tips",
                        icon = Icons.Rounded.Lightbulb
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            keyTips.forEach { (heading, tip) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(6.dp)
                                            .background(MaterialTheme.colorScheme.secondary, RoundedCornerShape(3.dp))
                                    )
                                    Column {
                                        Text(
                                            text = heading,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = tip,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Rapid Recall Q&A
                if (note.flashcards.isNotEmpty()) {
                    RevisionSheetSection(
                        title = "Rapid-Fire Recall Sheet",
                        icon = Icons.Rounded.Quiz
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            note.flashcards.forEachIndexed { idx, card ->
                                Column {
                                    Text(
                                        text = "${idx + 1}. ${card.question}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "→ ${card.answer}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                    if (idx < note.flashcards.lastIndex) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                // Chapter-at-a-glance bullets
                RevisionSheetSection(
                    title = "Topics Covered (${note.sections.size})",
                    icon = Icons.Rounded.Bookmark
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        note.sections.forEachIndexed { idx, sec ->
                            val firstSentence = sec.content
                                .replace('\n', ' ')
                                .substringBefore('.')
                                .trim()
                                .take(140)
                            Text(
                                text = "${idx + 1}. ${sec.heading}: $firstSentence${if (firstSentence.isNotEmpty()) "." else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun RevisionSheetSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}
