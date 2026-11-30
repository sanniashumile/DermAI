package com.skinai.app.util

import com.skinai.app.ml.RiskRule
import com.skinai.app.R
import com.skinai.app.data.offline.OfflineContentRepository
import com.skinai.app.data.recommendation.RecommendationRules
import com.skinai.app.data.repository.SettingsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

import android.content.Context
import com.skinai.app.data.offline.displayInfo
import com.skinai.app.data.offline.englishContext
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.skinai.app.data.model.AnalysisSource
import com.skinai.app.data.model.ScanResult
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val PAGE_WIDTH = 595   // A4 at 72 dpi
private const val PAGE_HEIGHT = 842
private const val MARGIN = 40f
private const val FOOTER_SPACE = 36f
private const val PHOTO_MAX = 220f   // photo box size in PDF points

private fun textPaint(size: Float, bold: Boolean = false, color: Int = 0xFF12282D.toInt()) =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

private fun layout(text: String, paint: TextPaint, width: Int): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL) // follows the text's own direction (Urdu = right-to-left)
        .setLineSpacing(3f, 1f)
        .setIncludePad(false)
        .build()

/**
 * Builds a multi-page A4 PDF of a scan result, including the scanned photo, for sharing
 * with a doctor or saving to the phone.
 *
 * Text is laid out with StaticLayout, so long sections wrap and continue on the next page,
 * and Urdu (right-to-left) text from the online analysis renders correctly.
 */
object PdfReportGenerator {

    /** Suggested file name, e.g. DermAI_Report_2026-10-22.pdf */
    fun fileName(result: ScanResult): String {
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(result.timestamp))
        return "DermAI_Report_$day.pdf"
    }

    /**
     * Writes the report to a temporary file for sharing. [timeline] is every check of the same
     * tracked spot (any order); earlier photos appear in the report. Call this off the main thread.
     */
    fun writeTemp(context: Context, result: ScanResult, timeline: List<ScanResult> = emptyList()): File {
        val outputDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(outputDir, fileName(result))
        FileOutputStream(outFile).use { writeReport(context, result, timeline, it) }
        return outFile
    }

    /** Opens the Android share sheet (WhatsApp, email, Drive...) for a report file. */
    fun share(context: Context, file: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
    }

    /**
     * Writes the report into a location the user picked with the system "Save" dialog
     * (ActivityResultContracts.CreateDocument). Needs no storage permission.
     * Returns true on success. Call this off the main thread.
     */
    fun saveTo(context: Context, result: ScanResult, target: Uri, timeline: List<ScanResult> = emptyList()): Boolean = try {
        context.contentResolver.openOutputStream(target)?.use { writeReport(context, result, timeline, it) } != null
    } catch (e: Exception) {
        false
    }

    // Colours (ARGB)
    private val TEAL = 0xFF0F766E.toInt()
    private val TEAL_LIGHT = 0xFFE7F3F1.toInt()
    private val MUTED = 0xFF5B6B70.toInt()
    private val BOX = 0xFFF3F6F7.toInt()
    private val LINE = 0xFFD5DEE1.toInt()
    private val NOTE_BG = 0xFFFFF6E0.toInt()

    /** Name, age and CNIC from Me, read once when the report is written (off the main thread). */
    private data class Patient(val name: String?, val age: Int?, val gender: String?, val cnic: String?)

    private fun readPatient(context: Context): Patient = runBlocking {
        val s = SettingsStore(context)
        Patient(
            runCatching { s.userName.first() }.getOrNull(),
            runCatching { s.userAge.first() }.getOrNull(),
            runCatching { s.userGender.first() }.getOrNull(),
            runCatching { s.userCnic.first() }.getOrNull()
        )
    }

    private fun writeReport(context: Context, result: ScanResult, timeline: List<ScanResult>, out: OutputStream) {
        val doc = PdfDocument()
        val writer = PageWriter(doc)
        val contentWidth = PAGE_WIDTH - 2 * MARGIN
        val en = englishContext(context)
        // The report is always in English (it is for a doctor), whatever language the app is in
        val info = result.displayInfo(en, AppLanguage.ENGLISH)
        val patient = readPatient(context)

        val body = textPaint(11f)
        val muted = textPaint(10f, color = MUTED)

        // ---- Header band -------------------------------------------------------------------
        val c = writer.canvas
        c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 82f, fill(TEAL))
        c.drawText("DermAI", MARGIN, 40f, textPaint(24f, bold = true, color = Color.WHITE))
        c.drawText("Skin scan report", MARGIN, 62f, textPaint(12f, color = 0xFFD9F0EC.toInt()))
        val dateFormat = SimpleDateFormat("d MMMM yyyy, h:mm a", Locale.ENGLISH)
        val source = "On-device analysis"
        val right = textPaint(10f, color = Color.WHITE).apply { textAlign = Paint.Align.RIGHT }
        c.drawText(dateFormat.format(Date(result.timestamp)), PAGE_WIDTH - MARGIN, 40f, right)
        c.drawText(source, PAGE_WIDTH - MARGIN, 58f, right)
        writer.y = 102f

        // ---- Patient details ---------------------------------------------------------------
        val notGiven = "Not given"
        val rows = listOf(
            "Name" to (patient.name ?: notGiven),
            "Age" to (patient.age?.toString() ?: notGiven),
            "Gender" to (when (patient.gender) { "female" -> "Female"; "male" -> "Male"; "other" -> "Other"; else -> notGiven }),
            "CNIC" to (patient.cnic?.let { Cnic.format(it) } ?: notGiven),
            "Scan type" to result.category.displayName
        )
        writer.box(title = "PATIENT", height = 18f + ((rows.size + 1) / 2) * 20f + 10f, color = BOX) { x, y, w ->
            val label = textPaint(9f, color = MUTED)
            val value = textPaint(11f, bold = true)
            val colW = w / 2
            rows.forEachIndexed { i, (k, v) ->
                val cx = x + (i % 2) * colW
                val cy = y + 18f + (i / 2) * 20f + 12f
                writer.canvas.drawText(k, cx, cy, label)
                val paint = if (v == notGiven) textPaint(11f, color = MUTED) else value
                writer.canvas.drawText(fit(v, paint, colW - 70f), cx + 62f, cy, paint)
            }
        }

        // ---- Result: photo + key facts -----------------------------------------------------
        val photo = loadPhoto(context, result.imagePath)
        val textX = if (photo != null) MARGIN + PHOTO_MAX + 18f else MARGIN
        val textW = (PAGE_WIDTH - MARGIN - textX).toInt()

        val name = if (result.isInconclusive) "No clear answer" else info.displayName
        val nameLayout = layout(name, textPaint(17f, bold = true), textW)
        val details = buildString {
            if (result.isInconclusive) {
                append("The model was not sure enough to name a condition.\n")
            } else {
                append("Model confidence: ").append((result.confidence * 100).roundToInt()).append("%\n")
            }
            val rule = RiskRule.forCategory(context, result.category)
            if (rule != null && (result.isInconclusive || result.predictedLabel !in rule.labels) && rule.isRaised(result.allScores)) {
                append("Cancer and pre-cancer types together: ")
                    .append((rule.score(result.allScores) * 100).roundToInt()).append("% (doctor advised from ")
                    .append((rule.threshold * 100).roundToInt()).append("%)\n")
            }
            append("Skin tone (estimate from photo): Type ")
                .append(result.skinTone.romanNumeral).append(", ").append(result.skinTone.label)
            if (result.isInconclusive) append("\n\nPlease retake the photo in good daylight. If this spot worries you, see a doctor.")
        }
        val detailsLayout = layout(details, body, textW)
        val pillH = 22f
        val textBlock = 14f + nameLayout.height + 8f + pillH + 10f + detailsLayout.height
        val photoH = photo?.let { photoSize(it).second } ?: 0f
        val blockH = max(textBlock, photoH)
        writer.ensureSpace(blockH)
        val top = writer.y
        if (photo != null) {
            val (w, h) = photoSize(photo)
            val rect = RectF(MARGIN, top, MARGIN + w, top + h)
            writer.canvas.drawBitmap(photo, null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
            writer.canvas.drawRect(rect, stroke(LINE))
            photo.recycle()
        }
        var ty = top
        writer.canvas.drawText("RESULT", textX, ty + 10f, textPaint(9f, bold = true, color = MUTED))
        ty += 14f
        writer.drawLayout(nameLayout, textX, ty); ty += nameLayout.height + 8f
        // Urgency pill in the urgency's colour
        val pillText = textPaint(10f, bold = true, color = Color.WHITE)
        val pillW = pillText.measureText(info.urgency.label) + 24f
        writer.canvas.drawRoundRect(RectF(textX, ty, textX + pillW, ty + pillH), 11f, 11f, fill(info.urgency.colorHex.toInt()))
        writer.canvas.drawText(info.urgency.label, textX + 12f, ty + 15f, pillText)
        ty += pillH + 10f
        writer.drawLayout(detailsLayout, textX, ty)
        writer.y = top + blockH + 20f

        // ---- Why the advice was raised, and the answers given --------------------------------
        val reasons = RecommendationRules.reasons(result.category, info.answers, patient.age)
        writer.section("Why this advice", reasons.map { en.getString(it.textRes) })

        if (info.answers.isNotEmpty()) {
            val questionText = mapOf(
                RecommendationRules.Question.BLEEDS.name to R.string.reco_q_bleeds,
                RecommendationRules.Question.CHANGED.name to R.string.reco_q_changed,
                RecommendationRules.Question.HAND_FOOT_NAIL.name to R.string.reco_q_hand_foot_nail,
                RecommendationRules.Question.ITCH_PAIN.name to R.string.reco_q_itch_pain,
                RecommendationRules.Question.DURATION.name to R.string.reco_q_duration
            )
            val answerText = mapOf(
                RecommendationRules.YES to R.string.reco_a_yes,
                RecommendationRules.NO to R.string.reco_a_no,
                RecommendationRules.DURATION_WEEKS to R.string.reco_a_weeks,
                RecommendationRules.DURATION_MONTHS to R.string.reco_a_months,
                RecommendationRules.DURATION_YEARS to R.string.reco_a_years
            )
            // Keep the questions in the order they are asked in the app
            val ordered = RecommendationRules.Question.entries.mapNotNull { q ->
                info.answers[q.name]?.let { a ->
                    en.getString(questionText.getValue(q.name)) to (answerText[a]?.let { en.getString(it) } ?: a)
                }
            }
            writer.table("Patient's answers", ordered)
        }

        // ---- Other likely matches, as bars (not shown for unclear results) ------------------
        if (result.allScores.size > 1 && !result.isInconclusive) {
            val topScores = result.allScores.entries.sortedByDescending { it.value }.take(3)
            writer.heading("Top matches")
            val labelW = 200f
            val barW = contentWidth - labelW - 50f
            topScores.forEachIndexed { i, (label, score) ->
                writer.ensureSpace(20f)
                val y = writer.y
                val nameText = OfflineContentRepository.english(result.category, label)?.displayName ?: label
                writer.canvas.drawText(nameText, MARGIN, y + 11f, textPaint(10.5f, bold = i == 0))
                val bx = MARGIN + labelW
                writer.canvas.drawRoundRect(RectF(bx, y + 3f, bx + barW, y + 13f), 5f, 5f, fill(TEAL_LIGHT))
                writer.canvas.drawRoundRect(RectF(bx, y + 3f, bx + max(6f, barW * score), y + 13f), 5f, 5f, fill(TEAL))
                writer.canvas.drawText("${(score * 100).roundToInt()}%", bx + barW + 8f, y + 12f, textPaint(10f, bold = true))
                writer.y += 20f
            }
            writer.y += 10f
        }

        // ---- Earlier photos of the same tracked spot, oldest first (up to 4) ----------------
        val earlier = timeline.filter { it.id != result.id && it.timestamp < result.timestamp }
            .sortedBy { it.timestamp }.takeLast(4)
        if (earlier.isNotEmpty()) {
            val thumb = 110f
            val gap = 12f
            writer.heading("Earlier photos of this spot", keepWith = thumb + 16f)
            val labelPaint = textPaint(9f, color = MUTED)
            val day = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)
            earlier.forEachIndexed { i, scan ->
                val x = MARGIN + i * (thumb + gap)
                loadPhoto(context, scan.imagePath)?.let { bmp ->
                    val side = minOf(bmp.width, bmp.height)
                    val src = android.graphics.Rect((bmp.width - side) / 2, (bmp.height - side) / 2, (bmp.width + side) / 2, (bmp.height + side) / 2)
                    val rect = RectF(x, writer.y, x + thumb, writer.y + thumb)
                    writer.canvas.drawBitmap(bmp, src, rect, Paint(Paint.FILTER_BITMAP_FLAG))
                    writer.canvas.drawRect(rect, stroke(LINE))
                    bmp.recycle()
                }
                writer.canvas.drawText(day.format(Date(scan.timestamp)), x, writer.y + thumb + 12f, labelPaint)
            }
            writer.y += thumb + 30f
        }

        // ---- Advice sections ----------------------------------------------------------------
        writer.section("Overview", listOf(info.overview), bullets = false)
        writer.section("Warning signs", info.warningSigns)
        writer.section("Common symptoms", info.symptoms)
        writer.section("Precautions", info.precautions)
        writer.section("Care tips", info.careTips)
        writer.section("When to see a doctor", listOf(info.whenToSeeDoctor), bullets = false)

        // ---- Note ---------------------------------------------------------------------------
        val note = layout(
            "This report comes from DermAI, an AI app for education and early screening. It does not replace a medical diagnosis by a doctor. " +
                "Please have a qualified dermatologist examine any spot that worries you.",
            muted, (contentWidth - 24f).toInt()
        )
        writer.box(title = null, height = note.height + 20f, color = NOTE_BG) { x, y, _ -> writer.drawLayout(note, x, y + 10f) }

        writer.finish()
        doc.writeTo(out)
        doc.close()
    }

    /** Shortens [text] with "..." so it fits in [maxWidth] (a long name must not run into the next column). */
    private fun fit(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var t = text
        while (t.isNotEmpty() && paint.measureText("$t...") > maxWidth) t = t.dropLast(1)
        return "$t..."
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    private fun stroke(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = 0.8f }

    // ---- Page handling -------------------------------------------------------------------

    /** Keeps track of the current page and starts a new one whenever content would overflow. */
    private class PageWriter(private val doc: PdfDocument) {
        private var pageNumber = 0
        private var page: PdfDocument.Page? = null
        lateinit var canvas: Canvas
        var y = 0f
        private val footerLeft = textPaint(8.5f, color = MUTED)
        private val footerRight = textPaint(8.5f, color = MUTED).apply { textAlign = Paint.Align.RIGHT }
        private val headingPaint = textPaint(13f, bold = true, color = TEAL)
        private val body = textPaint(11f)
        private val width = PAGE_WIDTH - 2 * MARGIN

        init { newPage() }

        private fun newPage() {
            page?.let { finishPage(it) }
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val p = doc.startPage(info)
            page = p
            canvas = p.canvas
            y = MARGIN
            if (pageNumber > 1) {   // a thin teal strip on follow-on pages
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 6f, fill(TEAL))
            }
        }

        private fun finishPage(p: PdfDocument.Page) {
            val fy = PAGE_HEIGHT - 24f
            p.canvas.drawLine(MARGIN, fy - 12f, PAGE_WIDTH - MARGIN, fy - 12f, stroke(LINE))
            p.canvas.drawText("DermAI  |  For education and early screening", MARGIN, fy, footerLeft)
            p.canvas.drawText("Page $pageNumber", PAGE_WIDTH - MARGIN, fy, footerRight)
            doc.finishPage(p)
        }

        private val bottom get() = PAGE_HEIGHT - MARGIN - FOOTER_SPACE

        /** Starts a new page unless [height] still fits on this one. */
        fun ensureSpace(height: Float) {
            if (y + height > bottom && y > MARGIN) newPage()
        }

        fun drawLayout(l: StaticLayout, x: Float, top: Float) {
            canvas.save()
            canvas.translate(x, top)
            l.draw(canvas)
            canvas.restore()
        }

        /** A filled, rounded box across the page; [draw] gets the inner x, top y and inner width. */
        fun box(title: String?, height: Float, color: Int, draw: (Float, Float, Float) -> Unit) {
            ensureSpace(height)
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + height), 8f, 8f, fill(color))
            if (title != null) canvas.drawText(title, MARGIN + 12f, y + 14f, textPaint(9f, bold = true, color = MUTED))
            draw(MARGIN + 12f, y, width - 24f)
            y += height + 18f
        }

        /** Teal heading with a thin line under it; kept on the same page as [keepWith] points of content. */
        fun heading(title: String, keepWith: Float = 30f) {
            ensureSpace(24f + keepWith)
            canvas.drawText(title, MARGIN, y + 13f, headingPaint)
            canvas.drawLine(MARGIN, y + 19f, PAGE_WIDTH - MARGIN, y + 19f, stroke(LINE))
            y += 27f
        }

        /** Draws wrapped text; a paragraph that doesn't fit continues line by line on the next page. */
        fun text(s: String, paint: TextPaint, x: Float = MARGIN, w: Float = width, gapAfter: Float = 0f) {
            if (s.isBlank()) return
            val l = layout(s, paint, w.toInt())
            if (y + l.height <= bottom) {
                drawRange(l, x, w, 0, l.lineCount)
            } else {
                for (i in 0 until l.lineCount) {
                    val lineHeight = (l.getLineBottom(i) - l.getLineTop(i)).toFloat()
                    ensureSpace(lineHeight)
                    drawRange(l, x, w, i, i + 1)
                }
            }
            y += gapAfter
        }

        private fun drawRange(l: StaticLayout, x: Float, w: Float, first: Int, endExclusive: Int) {
            val top = l.getLineTop(first).toFloat()
            val bottomPx = l.getLineTop(endExclusive).toFloat()
            canvas.save()
            canvas.clipRect(x, y, x + w, y + (bottomPx - top))
            canvas.translate(x, y - top)
            l.draw(canvas)
            canvas.restore()
            y += bottomPx - top
        }

        /** A heading followed by its items; the heading never sits alone at the foot of a page. */
        fun section(title: String, items: List<String>, bullets: Boolean = true) {
            val clean = items.filter { it.isNotBlank() }
            if (clean.isEmpty()) return
            val first = layout(clean.first(), body, (width - 14f).toInt())
            heading(title, keepWith = min(first.height.toFloat(), 40f))
            clean.forEach { item ->
                if (bullets) {
                    ensureSpace(14f)
                    canvas.drawCircle(MARGIN + 4f, y + 7.5f, 2.2f, fill(TEAL))
                    text(item, body, x = MARGIN + 14f, w = width - 14f, gapAfter = 4f)
                } else {
                    text(item, body, gapAfter = 4f)
                }
            }
            y += 12f
        }

        /** Two-column table (question, answer) with shaded alternate rows. */
        fun table(title: String, rows: List<Pair<String, String>>) {
            if (rows.isEmpty()) return
            val qW = width * 0.68f
            val aW = width - qW
            val pad = 7f
            heading(title, keepWith = 28f)
            val answerPaint = textPaint(11f, bold = true)
            rows.forEachIndexed { i, (q, a) ->
                val ql = layout(q, body, (qW - 2 * pad).toInt())
                val al = layout(a, answerPaint, (aW - 2 * pad).toInt())
                val h = max(ql.height, al.height) + 2 * pad
                ensureSpace(h)
                if (i % 2 == 0) canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + h, fill(BOX))
                drawLayout(ql, MARGIN + pad, y + pad)
                drawLayout(al, MARGIN + qW + pad, y + pad)
                y += h
            }
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, stroke(LINE))
            y += 18f
        }

        fun finish() {
            page?.let { finishPage(it) }
            page = null
        }
    }

    // ---- Helpers -------------------------------------------------------------------------

    /** Size of the photo inside the PHOTO_MAX square, keeping its proportions. */
    private fun photoSize(bitmap: Bitmap): Pair<Float, Float> {
        val scale = PHOTO_MAX / max(bitmap.width, bitmap.height)
        return bitmap.width * scale to bitmap.height * scale
    }

    /**
     * Loads the scanned photo upright and small enough for a PDF (about 2x the printed size),
     * so the file stays a few hundred KB. Returns null if the photo is no longer available.
     */
    private fun loadPhoto(context: Context, imagePath: String): Bitmap? {
        if (imagePath.isBlank()) return null
        return try {
            val uri = Uri.parse(imagePath)
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0) return null

            var sample = 1
            val target = (PHOTO_MAX * 2).toInt()
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return null

            val degrees = resolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
            if (degrees == 0f) bitmap
            else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
                .also { if (it !== bitmap) bitmap.recycle() }
        } catch (e: Exception) {
            null // a missing photo shouldn't stop the report
        }
    }
}
