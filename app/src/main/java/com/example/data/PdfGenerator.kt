package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Generates an authentic print-ready A4 (595 x 842 pt) two-column textbook-style PDF
 * using Android's native PdfDocument API (supports Devanagari/Hindi via system fallback).
 */
object PdfGenerator {

    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842
    private const val MARGIN_H = 34f
    private const val MARGIN_TOP = 36f
    private const val MARGIN_BOTTOM = 40f
    private const val COLUMN_GAP = 20f

    private val COL_INK = Color.parseColor("#172136")
    private val COL_BLUE = Color.parseColor("#1E4E79")
    private val COL_AMBER = Color.parseColor("#D9822B")
    private val COL_AMBER_BG = Color.parseColor("#FBF1E3")
    private val COL_MUTED = Color.parseColor("#566074")
    private val COL_PAPER_TINT = Color.parseColor("#F4EFE6")
    private val COL_LINE = Color.parseColor("#DDD3C2")

    suspend fun generateA4Pdf(context: Context, note: StudyNote): Result<File> =
        withContext(Dispatchers.IO) {
            try {
                val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
                val safeSlug = note.title
                    .lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .take(40)
                    .ifEmpty { "study_handbook" }
                val outputFile = File(pdfDir, "EduGeniusAI_${safeSlug}.pdf")

                val doc = PdfDocument()
                val colWidth = ((A4_WIDTH - (MARGIN_H * 2) - COLUMN_GAP) / 2f).toInt()
                val leftColX = MARGIN_H
                val rightColX = MARGIN_H + colWidth + COLUMN_GAP

                val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COL_INK
                    textSize = 9.0f
                    typeface = Typeface.SANS_SERIF
                }
                val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COL_INK
                    textSize = 9.0f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COL_BLUE
                    textSize = 11.2f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 17.5f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                }
                val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#DDEAF6")
                    textSize = 8.4f
                    typeface = Typeface.SANS_SERIF
                }
                val chipPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COL_BLUE
                    textSize = 7.8f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val tipPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#593106")
                    textSize = 8.3f
                    typeface = Typeface.SANS_SERIF
                }
                val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COL_MUTED
                    textSize = 7.8f
                    typeface = Typeface.SANS_SERIF
                }
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COL_LINE
                    strokeWidth = 0.8f
                }

                var pageNumber = 1
                var page = doc.startPage(
                    PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNumber).create()
                )
                var canvas: Canvas = page.canvas

                fun drawFooter(c: Canvas, pNum: Int) {
                    val footY = A4_HEIGHT - 22f
                    c.drawLine(MARGIN_H, footY - 12f, A4_WIDTH - MARGIN_H, footY - 12f, linePaint)
                    c.drawText("EduGenius AI  •  ${note.subject} (${note.examTag})", MARGIN_H, footY, mutedPaint)
                    val pageLabel = "Page $pNum"
                    val labelW = mutedPaint.measureText(pageLabel)
                    c.drawText(pageLabel, A4_WIDTH - MARGIN_H - labelW, footY, mutedPaint)
                }

                fun drawColumnDivider(c: Canvas, startY: Float) {
                    val midX = MARGIN_H + colWidth + (COLUMN_GAP / 2f)
                    c.drawLine(midX, startY, midX, A4_HEIGHT - MARGIN_BOTTOM, linePaint)
                }

                // Draw Header Band on Page 1
                val headerWidth = (A4_WIDTH - MARGIN_H * 2).toInt()
                val titleLayout = StaticLayout.Builder
                    .obtain(note.title, 0, note.title.length, titlePaint, headerWidth - 28)
                    .setLineSpacing(2f, 1.08f)
                    .build()
                val headerHeight = 46f + titleLayout.height
                fillPaint.color = COL_BLUE
                canvas.drawRoundRect(
                    RectF(MARGIN_H, MARGIN_TOP, A4_WIDTH - MARGIN_H, MARGIN_TOP + headerHeight),
                    8f,
                    8f,
                    fillPaint
                )
                val langLabel = if (note.language == NoteLanguage.HI.code) "HINDI" else "ENGLISH"
                canvas.drawText(
                    "${note.examTag.uppercase()}  •  ${note.subject.uppercase()}  •  $langLabel  •  ${note.readMinutes} MIN READ",
                    MARGIN_H + 14f,
                    MARGIN_TOP + 20f,
                    metaPaint
                )
                canvas.save()
                canvas.translate(MARGIN_H + 14f, MARGIN_TOP + 30f)
                titleLayout.draw(canvas)
                canvas.restore()

                var cursorTopAfterHeader = MARGIN_TOP + headerHeight + 12f

                // Executive Summary Banner
                val summaryText = "OVERVIEW: ${note.summary}"
                val summaryLayout = StaticLayout.Builder
                    .obtain(summaryText, 0, summaryText.length, bodyPaint, headerWidth - 26)
                    .setLineSpacing(1.5f, 1.15f)
                    .build()
                val sumBoxHeight = summaryLayout.height + 16f
                fillPaint.color = COL_AMBER_BG
                canvas.drawRoundRect(
                    RectF(MARGIN_H, cursorTopAfterHeader, A4_WIDTH - MARGIN_H, cursorTopAfterHeader + sumBoxHeight),
                    6f,
                    6f,
                    fillPaint
                )
                fillPaint.color = COL_AMBER
                canvas.drawRect(
                    MARGIN_H,
                    cursorTopAfterHeader,
                    MARGIN_H + 4f,
                    cursorTopAfterHeader + sumBoxHeight,
                    fillPaint
                )
                canvas.save()
                canvas.translate(MARGIN_H + 14f, cursorTopAfterHeader + 8f)
                summaryLayout.draw(canvas)
                canvas.restore()

                cursorTopAfterHeader += sumBoxHeight + 14f
                drawColumnDivider(canvas, cursorTopAfterHeader)

                var activeCol = 0 // 0 = left, 1 = right
                var colStartY = cursorTopAfterHeader
                var curY = colStartY
                val maxY = A4_HEIGHT - MARGIN_BOTTOM

                fun nextColumnOrPage() {
                    if (activeCol == 0) {
                        activeCol = 1
                        curY = colStartY
                    } else {
                        drawFooter(canvas, pageNumber)
                        doc.finishPage(page)
                        pageNumber += 1
                        page = doc.startPage(
                            PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNumber).create()
                        )
                        canvas = page.canvas
                        activeCol = 0
                        colStartY = MARGIN_TOP + 10f
                        curY = colStartY
                        // Compact running header
                        canvas.drawText(note.title.take(65), MARGIN_H, MARGIN_TOP - 6f, mutedPaint)
                        drawColumnDivider(canvas, colStartY)
                    }
                }

                fun ensureSpace(neededHeight: Float) {
                    if (curY + neededHeight > maxY) {
                        nextColumnOrPage()
                    }
                }

                fun currentColX(): Float = if (activeCol == 0) leftColX else rightColX

                fun drawLayoutBlock(text: String, paint: TextPaint, width: Int, extraBottom: Float = 5f) {
                    if (text.isBlank()) return
                    val layout = StaticLayout.Builder
                        .obtain(text, 0, text.length, paint, width)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(1.3f, 1.15f)
                        .build()
                    ensureSpace(layout.height.toFloat() + extraBottom)
                    canvas.save()
                    canvas.translate(currentColX(), curY)
                    layout.draw(canvas)
                    canvas.restore()
                    curY += layout.height + extraBottom
                }

                // Render Sections
                note.sections.forEachIndexed { idx, section ->
                    val numberPrefix = "${(idx + 1).toString().padStart(2, '0')}  ${section.heading}"
                    val headLayout = StaticLayout.Builder
                        .obtain(numberPrefix, 0, numberPrefix.length, headingPaint, colWidth)
                        .setLineSpacing(1.2f, 1.08f)
                        .build()
                    ensureSpace(headLayout.height + 42f)
                    canvas.save()
                    canvas.translate(currentColX(), curY)
                    headLayout.draw(canvas)
                    canvas.restore()
                    curY += headLayout.height + 2f
                    canvas.drawLine(currentColX(), curY, currentColX() + colWidth, curY, linePaint)
                    curY += 6f

                    drawLayoutBlock(section.content, bodyPaint, colWidth, 6f)

                    if (section.keyTerms.isNotEmpty()) {
                        val termsText = "KEY TERMS: " + section.keyTerms.joinToString("  •  ")
                        val termsLayout = StaticLayout.Builder
                            .obtain(termsText, 0, termsText.length, chipPaint, colWidth - 12)
                            .setLineSpacing(1f, 1.18f)
                            .build()
                        val boxH = termsLayout.height + 10f
                        ensureSpace(boxH + 6f)
                        fillPaint.color = COL_PAPER_TINT
                        canvas.drawRoundRect(
                            RectF(currentColX(), curY, currentColX() + colWidth, curY + boxH),
                            4f,
                            4f,
                            fillPaint
                        )
                        canvas.save()
                        canvas.translate(currentColX() + 6f, curY + 5f)
                        termsLayout.draw(canvas)
                        canvas.restore()
                        curY += boxH + 6f
                    }

                    if (section.exampleTitle.isNotBlank() && section.exampleSteps.isNotEmpty()) {
                        val exText = buildString {
                            appendLine("EXAMPLE: ${section.exampleTitle}")
                            section.exampleSteps.forEachIndexed { sIdx, step ->
                                appendLine("${sIdx + 1}. $step")
                            }
                            if (section.exampleAnswer.isNotBlank()) {
                                append("Ans: ${section.exampleAnswer}")
                            }
                        }
                        val exLayout = StaticLayout.Builder
                            .obtain(exText, 0, exText.length, bodyPaint, colWidth - 16)
                            .setLineSpacing(1.2f, 1.14f)
                            .build()
                        val boxH = exLayout.height + 12f
                        ensureSpace(boxH + 6f)
                        fillPaint.color = Color.parseColor("#EEF4FA")
                        canvas.drawRoundRect(
                            RectF(currentColX(), curY, currentColX() + colWidth, curY + boxH),
                            4f,
                            4f,
                            fillPaint
                        )
                        fillPaint.color = COL_BLUE
                        canvas.drawRect(currentColX(), curY, currentColX() + 3f, curY + boxH, fillPaint)
                        canvas.save()
                        canvas.translate(currentColX() + 9f, curY + 6f)
                        exLayout.draw(canvas)
                        canvas.restore()
                        curY += boxH + 6f
                    }

                    if (section.examTip.isNotBlank()) {
                        val tipText = "EXAM TIP: ${section.examTip}"
                        val tipLayout = StaticLayout.Builder
                            .obtain(tipText, 0, tipText.length, tipPaint, colWidth - 14)
                            .setLineSpacing(1.1f, 1.14f)
                            .build()
                        val boxH = tipLayout.height + 10f
                        ensureSpace(boxH + 10f)
                        fillPaint.color = COL_AMBER_BG
                        canvas.drawRoundRect(
                            RectF(currentColX(), curY, currentColX() + colWidth, curY + boxH),
                            4f,
                            4f,
                            fillPaint
                        )
                        fillPaint.color = COL_AMBER
                        canvas.drawRect(currentColX(), curY, currentColX() + 3f, curY + boxH, fillPaint)
                        canvas.save()
                        canvas.translate(currentColX() + 8f, curY + 5f)
                        tipLayout.draw(canvas)
                        canvas.restore()
                        curY += boxH + 10f
                    } else {
                        curY += 6f
                    }
                }

                // Render Flashcards
                if (note.flashcards.isNotEmpty()) {
                    ensureSpace(36f)
                    drawLayoutBlock("QUICK RECALL QUESTIONS", headingPaint, colWidth, 4f)
                    note.flashcards.forEachIndexed { idx, card ->
                        val qText = "Q${idx + 1}. ${card.question}"
                        val aText = "Ans: ${card.answer}"
                        val qLayout = StaticLayout.Builder
                            .obtain(qText, 0, qText.length, boldBodyPaint, colWidth)
                            .build()
                        val aLayout = StaticLayout.Builder
                            .obtain(aText, 0, aText.length, bodyPaint, colWidth)
                            .build()
                        ensureSpace(qLayout.height + aLayout.height + 12f)
                        canvas.save()
                        canvas.translate(currentColX(), curY)
                        qLayout.draw(canvas)
                        canvas.restore()
                        curY += qLayout.height + 2f
                        canvas.save()
                        canvas.translate(currentColX(), curY)
                        aLayout.draw(canvas)
                        canvas.restore()
                        curY += aLayout.height + 8f
                    }
                }

                drawFooter(canvas, pageNumber)
                doc.finishPage(page)

                FileOutputStream(outputFile).use { fos ->
                    doc.writeTo(fos)
                }
                doc.close()

                Result.success(outputFile)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun sharePdf(context: Context, pdfFile: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share A4 Study PDF"))
    }

    fun printPdf(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(
            jobName.take(40).ifBlank { "EduGenius AI Handbook" },
            adapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build()
        )
    }
}
