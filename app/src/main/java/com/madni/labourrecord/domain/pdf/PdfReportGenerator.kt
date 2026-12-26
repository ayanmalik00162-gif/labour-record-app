package com.madni.labourrecord.domain.pdf

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.madni.labourrecord.R
import com.madni.labourrecord.data.local.PaymentEntity
import com.madni.labourrecord.data.local.SettingsEntity
import com.madni.labourrecord.data.local.WorkerEntity
import com.madni.labourrecord.domain.model.AppLanguage
import com.madni.labourrecord.domain.model.ReportSummary
import com.madni.labourrecord.domain.model.ReportWorkerRow
import com.madni.labourrecord.domain.model.WorkerType
import com.madni.labourrecord.util.Formatters
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595 // A4 @ 72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2)

    private val DARK_GREEN = Color.parseColor("#1B4332")
    private val MID_GREEN = Color.parseColor("#2D6A4F")
    private val SOFT_MINT = Color.parseColor("#E9F5EC")
    private val SOFT_GRAY = Color.parseColor("#F5F7F6")
    private val BORDER_GRAY = Color.parseColor("#CFD8D3")
    private val TEXT_DARK = Color.parseColor("#11221A")
    private val TEXT_MUTED = Color.parseColor("#4D6358")
    private val ACCENT_GOLD = Color.parseColor("#F4A261")
    private val RED_DUE = Color.parseColor("#B71C1C")

    private fun getTypefaces(context: Context, isUrdu: Boolean): Pair<Typeface, Typeface> {
        return if (isUrdu) {
            val reg = ResourcesCompat.getFont(context, R.font.urdu_regular) ?: Typeface.DEFAULT
            val bold = ResourcesCompat.getFont(context, R.font.urdu_bold) ?: Typeface.DEFAULT_BOLD
            reg to bold
        } else {
            Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL) to
                Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }

    private fun loadLogoBitmap(context: Context, customLogoPath: String?): Bitmap? {
        if (!customLogoPath.isNullOrBlank()) {
            val file = File(customLogoPath)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)?.let { return it }
            }
        }
        return BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)
    }

    private fun drawBiText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        paint: TextPaint,
        isRtl: Boolean,
        align: Layout.Alignment = if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
    ): Float {
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(10))
            .setAlignment(align)
            .setIncludePad(false)
            .setTextDirection(if (isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
        val layout = builder.build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun workerTypeLabel(typeCode: String, isUrdu: Boolean): String = when (WorkerType.fromCode(typeCode)) {
        WorkerType.MISTRY -> if (isUrdu) "مستری (Mistry)" else "Mistry"
        WorkerType.LABOUR -> if (isUrdu) "مزدور (Labour)" else "Labour"
        WorkerType.OTHER -> if (isUrdu) "دیگر (Other)" else "Other"
    }

    /**
     * Generates a professional multi-page A4 PDF statement for an individual worker.
     */
    fun generateWorkerStatementPdf(
        context: Context,
        settings: SettingsEntity,
        row: ReportWorkerRow,
        startDate: String,
        endDate: String,
        language: AppLanguage
    ): File {
        val isUrdu = language == AppLanguage.URDU
        val (regFace, boldFace) = getTypefaces(context, isUrdu)
        val sym = settings.currencySymbol.ifBlank { "Rs." }

        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        var y = drawHeader(canvas, context, settings, isUrdu, boldFace, regFace,
            title = if (isUrdu) "انفرادی ورکر سٹیٹمنٹ" else "Worker Wage Statement",
            subtitle = "${Formatters.formatDisplayDate(startDate)}  —  ${Formatters.formatDisplayDate(endDate)}"
        )

        // Worker Info Card
        val cardPaint = Paint().apply { color = SOFT_MINT; style = Paint.Style.FILL }
        val borderPaint = Paint().apply { color = BORDER_GRAY; style = Paint.Style.STROKE; strokeWidth = 1f }
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f, 8f, 8f, cardPaint)
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f, 8f, 8f, borderPaint)

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_MUTED; textSize = 9.5f; typeface = regFace }
        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_DARK; textSize = 11.5f; typeface = boldFace }
        val halfW = (CONTENT_WIDTH - 24f) / 2f
        val leftCol = MARGIN + 12f
        val rightCol = leftCol + halfW + 8f

        drawBiText(canvas, if (isUrdu) "ورکر کا نام" else "Worker Name", if (isUrdu) rightCol else leftCol, y + 8f, halfW, labelPaint, isUrdu)
        drawBiText(canvas, row.worker.fullName, if (isUrdu) rightCol else leftCol, y + 20f, halfW, valuePaint, isUrdu)
        drawBiText(canvas, if (isUrdu) "ورکر کی قسم" else "Worker Type", if (isUrdu) leftCol else rightCol, y + 8f, halfW, labelPaint, isUrdu)
        drawBiText(canvas, workerTypeLabel(row.worker.workerType, isUrdu), if (isUrdu) leftCol else rightCol, y + 20f, halfW, valuePaint, isUrdu)

        drawBiText(canvas, if (isUrdu) "موجودہ یومیہ مزدوری" else "Current Daily Wage", if (isUrdu) rightCol else leftCol, y + 38f, halfW, labelPaint, isUrdu)
        drawBiText(canvas, Formatters.formatCurrency(row.worker.dailyWagePaisa, sym), if (isUrdu) rightCol else leftCol, y + 50f, halfW, valuePaint, isUrdu)
        drawBiText(canvas, if (isUrdu) "تاریخِ شمولیت" else "Joining Date", if (isUrdu) leftCol else rightCol, y + 38f, halfW, labelPaint, isUrdu)
        drawBiText(canvas, Formatters.formatDisplayDate(row.worker.joiningDate), if (isUrdu) leftCol else rightCol, y + 50f, halfW, valuePaint, isUrdu)

        y += 78f

        // Summary KPI Strip (5 boxes)
        val boxes = listOf(
            (if (isUrdu) "کل دن" else "Working Days") to Formatters.formatDays(row.totalDaysScaled),
            (if (isUrdu) "اوور ٹائم" else "OT Hours") to Formatters.formatHoursLabel(row.totalOvertimeMinutes, isUrdu),
            (if (isUrdu) "کل کمائی" else "Total Earned") to Formatters.formatCurrency(row.totalEarnedPaisa, sym),
            (if (isUrdu) "کل ادائیگی" else "Total Paid") to Formatters.formatCurrency(row.totalPaidPaisa, sym),
            (if (isUrdu) "باقی بیلنس" else "Balance Due") to Formatters.formatCurrency(row.remainingBalancePaisa, sym)
        )
        val boxGap = 6f
        val boxW = (CONTENT_WIDTH - boxGap * 4) / 5f
        boxes.forEachIndexed { idx, (lbl, value) ->
            val bx = MARGIN + idx * (boxW + boxGap)
            val isBalance = idx == 4
            val bg = if (isBalance) Paint().apply { color = DARK_GREEN } else Paint().apply { color = SOFT_GRAY }
            canvas.drawRoundRect(bx, y, bx + boxW, y + 48f, 6f, 6f, bg)
            canvas.drawRoundRect(bx, y, bx + boxW, y + 48f, 6f, 6f, borderPaint)

            val lp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isBalance) Color.parseColor("#D8F3DC") else TEXT_MUTED
                textSize = 8.5f
                typeface = regFace
            }
            val vp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isBalance) Color.WHITE else TEXT_DARK
                textSize = 10f
                typeface = boldFace
            }
            drawBiText(canvas, lbl, bx + 4f, y + 9f, boxW - 8f, lp, isUrdu, Layout.Alignment.ALIGN_CENTER)
            drawBiText(canvas, value, bx + 4f, y + 25f, boxW - 8f, vp, false, Layout.Alignment.ALIGN_CENTER)
        }
        y += 62f

        // Build chronological ledger lines
        data class PdfLine(
            val date: String,
            val days: String,
            val ot: String,
            val wage: String,
            val earned: String,
            val paid: String,
            val balance: Long,
            val sortTs: Long
        )
        val raw = mutableListOf<PdfLine>()
        row.attendanceEntries.forEach { a ->
            raw.add(
                PdfLine(
                    date = a.date,
                    days = Formatters.formatDays(a.daysScaled),
                    ot = if (a.overtimeMinutes > 0L) Formatters.formatHours(a.overtimeMinutes) else "-",
                    wage = Formatters.formatCurrency(a.dailyWagePaisaSnapshot, sym),
                    earned = Formatters.formatCurrency(a.totalEarningsPaisa, sym),
                    paid = "-",
                    balance = a.totalEarningsPaisa,
                    sortTs = a.createdAt
                )
            )
        }
        row.paymentEntries.forEach { p ->
            raw.add(
                PdfLine(
                    date = p.paymentDate,
                    days = "-",
                    ot = p.paymentMethod,
                    wage = "-",
                    earned = "-",
                    paid = Formatters.formatCurrency(p.amountPaisa, sym),
                    balance = -p.amountPaisa,
                    sortTs = p.createdAt
                )
            )
        }
        val sortedLines = raw.sortedWith(compareBy<PdfLine> { it.date }.thenBy { it.sortTs })

        // Column widths summing to CONTENT_WIDTH (531f)
        val colWidths = floatArrayOf(78f, 44f, 52f, 84f, 88f, 88f, 97f)
        val headers = if (isUrdu) {
            listOf("تاریخ", "دن", "اوورٹائم", "یومیہ ریٹ", "کمائی", "ادائیگی", "بیلنس")
        } else {
            listOf("Date", "Days", "OT/Mode", "Daily Wage", "Earnings", "Payment", "Balance")
        }

        fun startNewPage() {
            drawFooter(canvas, settings, isUrdu, regFace, pageNum)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
            y = MARGIN + 8f
            y = drawTableHeader(canvas, y, colWidths, headers, boldFace, isUrdu)
        }

        // Section Heading
        val secPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_GREEN; textSize = 12f; typeface = boldFace }
        drawBiText(canvas, if (isUrdu) "تفصیلی کھاتہ (حاضری اور ادائیگیاں)" else "Detailed Ledger (Attendance & Payments)", MARGIN, y, CONTENT_WIDTH, secPaint, isUrdu)
        y += 20f
        y = drawTableHeader(canvas, y, colWidths, headers, boldFace, isUrdu)

        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_DARK; textSize = 8.5f; typeface = regFace }
        val cellBold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_DARK; textSize = 8.5f; typeface = boldFace }
        val altPaint = Paint().apply { color = SOFT_GRAY }
        var runningBalance = 0L

        if (sortedLines.isEmpty()) {
            drawBiText(
                canvas,
                if (isUrdu) "اس تاریخ کے درمیان کوئی ریکارڈ نہیں ہے۔" else "No records found in the selected date range.",
                MARGIN, y + 10f, CONTENT_WIDTH, cellPaint, isUrdu, Layout.Alignment.ALIGN_CENTER
            )
            y += 30f
        } else {
            sortedLines.forEachIndexed { idx, line ->
                if (y > PAGE_HEIGHT - 74f) startNewPage()
                runningBalance += line.balance
                val rowH = 21f
                if (idx % 2 == 1) canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH, altPaint)
                canvas.drawLine(MARGIN, y + rowH, PAGE_WIDTH - MARGIN, y + rowH, Paint().apply { color = BORDER_GRAY; strokeWidth = 0.5f })

                var cx = MARGIN
                val vals = listOf(
                    Formatters.formatDisplayDate(line.date),
                    line.days,
                    line.ot,
                    line.wage,
                    line.earned,
                    line.paid,
                    Formatters.formatCurrency(runningBalance, sym)
                )
                vals.forEachIndexed { cIdx, v ->
                    val cp = if (cIdx == 6) cellBold else cellPaint
                    drawBiText(canvas, v, cx + 3f, y + 5f, colWidths[cIdx] - 6f, cp, false,
                        if (cIdx == 0) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
                    cx += colWidths[cIdx]
                }
                y += rowH
            }
        }

        // Grand Total Row
        if (y > PAGE_HEIGHT - 86f) startNewPage()
        y += 6f
        val totBg = Paint().apply { color = SOFT_MINT }
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 26f, totBg)
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 26f, borderPaint)
        val totPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_GREEN; textSize = 9.5f; typeface = boldFace }
        drawBiText(
            canvas,
            if (isUrdu) {
                "کل: ${Formatters.formatDays(row.totalDaysScaled)} دن  |  کمائی: ${Formatters.formatCurrency(row.totalEarnedPaisa, sym)}  |  ادائیگی: ${Formatters.formatCurrency(row.totalPaidPaisa, sym)}  |  باقی: ${Formatters.formatCurrency(row.remainingBalancePaisa, sym)}"
            } else {
                "TOTAL: ${Formatters.formatDays(row.totalDaysScaled)} days  |  Earned: ${Formatters.formatCurrency(row.totalEarnedPaisa, sym)}  |  Paid: ${Formatters.formatCurrency(row.totalPaidPaisa, sym)}  |  Balance: ${Formatters.formatCurrency(row.remainingBalancePaisa, sym)}"
            },
            MARGIN + 8f, y + 7f, CONTENT_WIDTH - 16f, totPaint, isUrdu, Layout.Alignment.ALIGN_CENTER
        )

        drawFooter(canvas, settings, isUrdu, regFace, pageNum)
        pdf.finishPage(page)

        val safeName = row.worker.fullName.replace(Regex("[^a-zA-Z0-9]+"), "_").take(24)
        val fileName = "LabourRecord_${safeName}_${startDate}_to_${endDate}.pdf"
        val outFile = File(getReportsDir(context), fileName)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    /**
     * Generates a Company / Multi-worker summary report PDF for Daily/Weekly/Monthly/Yearly/Custom range.
     */
    fun generateCompanySummaryPdf(
        context: Context,
        settings: SettingsEntity,
        summary: ReportSummary,
        language: AppLanguage
    ): File {
        val isUrdu = language == AppLanguage.URDU
        val (regFace, boldFace) = getTypefaces(context, isUrdu)
        val sym = settings.currencySymbol.ifBlank { "Rs." }

        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        var y = drawHeader(
            canvas, context, settings, isUrdu, boldFace, regFace,
            title = if (isUrdu) "کمپنی مزدوری خلاصہ رپورٹ" else "Company Labour Summary Report",
            subtitle = "${Formatters.formatDisplayDate(summary.startDate)}  —  ${Formatters.formatDisplayDate(summary.endDate)}"
        )

        val borderPaint = Paint().apply { color = BORDER_GRAY; style = Paint.Style.STROKE; strokeWidth = 1f }
        val totals = listOf(
            (if (isUrdu) "کل ورکرز" else "Workers") to summary.workerRows.size.toString(),
            (if (isUrdu) "کل دن" else "Total Days") to Formatters.formatDays(summary.totalDaysScaled),
            (if (isUrdu) "کل اوور ٹائم" else "Total OT") to Formatters.formatHoursLabel(summary.totalOvertimeMinutes, isUrdu),
            (if (isUrdu) "کل کمائی" else "Total Earned") to Formatters.formatCurrency(summary.totalEarnedPaisa, sym),
            (if (isUrdu) "باقی رقم" else "Outstanding") to Formatters.formatCurrency(summary.totalRemainingBalancePaisa, sym)
        )
        val gap = 6f
        val boxW = (CONTENT_WIDTH - gap * 4) / 5f
        totals.forEachIndexed { idx, (lbl, value) ->
            val bx = MARGIN + idx * (boxW + gap)
            val dark = idx == 4
            canvas.drawRoundRect(bx, y, bx + boxW, y + 48f, 6f, 6f, Paint().apply { color = if (dark) DARK_GREEN else SOFT_MINT })
            canvas.drawRoundRect(bx, y, bx + boxW, y + 48f, 6f, 6f, borderPaint)
            val lp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = if (dark) Color.parseColor("#D8F3DC") else TEXT_MUTED; textSize = 8.5f; typeface = regFace }
            val vp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = if (dark) Color.WHITE else TEXT_DARK; textSize = 10f; typeface = boldFace }
            drawBiText(canvas, lbl, bx + 4f, y + 9f, boxW - 8f, lp, isUrdu, Layout.Alignment.ALIGN_CENTER)
            drawBiText(canvas, value, bx + 4f, y + 25f, boxW - 8f, vp, false, Layout.Alignment.ALIGN_CENTER)
        }
        y += 62f

        val colWidths = floatArrayOf(130f, 63f, 46f, 52f, 80f, 80f, 80f)
        val headers = if (isUrdu) {
            listOf("ورکر کا نام", "قسم", "دن", "اوورٹائم", "کل کمائی", "ادائیگی", "باقی")
        } else {
            listOf("Worker Name", "Type", "Days", "OT Hrs", "Earned", "Paid", "Balance")
        }

        fun startNewPage() {
            drawFooter(canvas, settings, isUrdu, regFace, pageNum)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
            y = MARGIN + 8f
            y = drawTableHeader(canvas, y, colWidths, headers, boldFace, isUrdu)
        }

        y = drawTableHeader(canvas, y, colWidths, headers, boldFace, isUrdu)
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_DARK; textSize = 8.5f; typeface = regFace }
        val cellBold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = RED_DUE; textSize = 8.5f; typeface = boldFace }
        val altPaint = Paint().apply { color = SOFT_GRAY }

        summary.workerRows.forEachIndexed { idx, r ->
            if (y > PAGE_HEIGHT - 74f) startNewPage()
            val rowH = 22f
            if (idx % 2 == 1) canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH, altPaint)
            canvas.drawLine(MARGIN, y + rowH, PAGE_WIDTH - MARGIN, y + rowH, Paint().apply { color = BORDER_GRAY; strokeWidth = 0.5f })
            var cx = MARGIN
            val vals = listOf(
                r.worker.fullName,
                r.worker.workerType,
                Formatters.formatDays(r.totalDaysScaled),
                Formatters.formatHours(r.totalOvertimeMinutes),
                Formatters.formatCurrency(r.totalEarnedPaisa, sym),
                Formatters.formatCurrency(r.totalPaidPaisa, sym),
                Formatters.formatCurrency(r.remainingBalancePaisa, sym)
            )
            vals.forEachIndexed { cIdx, v ->
                val cp = if (cIdx == 6 && r.remainingBalancePaisa > 0L) cellBold else cellPaint
                drawBiText(canvas, v, cx + 3f, y + 5f, colWidths[cIdx] - 6f, cp, false,
                    if (cIdx == 0) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
                cx += colWidths[cIdx]
            }
            y += rowH
        }

        drawFooter(canvas, settings, isUrdu, regFace, pageNum)
        pdf.finishPage(page)

        val fileName = "LabourRecord_Summary_${summary.startDate}_to_${summary.endDate}.pdf"
        val outFile = File(getReportsDir(context), fileName)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    /**
     * Generates a clean printable / shareable Payment Receipt PDF.
     */
    fun generatePaymentReceiptPdf(
        context: Context,
        settings: SettingsEntity,
        worker: WorkerEntity,
        payment: PaymentEntity,
        remainingBalancePaisa: Long,
        language: AppLanguage
    ): File {
        val isUrdu = language == AppLanguage.URDU
        val (regFace, boldFace) = getTypefaces(context, isUrdu)
        val sym = settings.currencySymbol.ifBlank { "Rs." }

        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, 460, 1).create())
        val canvas = page.canvas
        var y = drawHeader(
            canvas, context, settings, isUrdu, boldFace, regFace,
            title = if (isUrdu) "ادائیگی کی رسید" else "Payment Receipt",
            subtitle = "${if (isUrdu) "رسید نمبر:" else "Receipt #:"} ${payment.receiptNumber}"
        )

        val borderPaint = Paint().apply { color = BORDER_GRAY; style = Paint.Style.STROKE; strokeWidth = 1f }
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 220f, 10f, 10f, Paint().apply { color = SOFT_GRAY })
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 220f, 10f, 10f, borderPaint)

        val lblPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_MUTED; textSize = 10.5f; typeface = regFace }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_DARK; textSize = 11.5f; typeface = boldFace }

        val pairs = listOf(
            (if (isUrdu) "ورکر کا نام" else "Worker Name") to worker.fullName,
            (if (isUrdu) "ورکر کی قسم" else "Worker Type") to workerTypeLabel(worker.workerType, isUrdu),
            (if (isUrdu) "تاریخِ ادائیگی" else "Payment Date") to Formatters.formatDisplayDate(payment.paymentDate),
            (if (isUrdu) "ادا کردہ رقم" else "Amount Paid") to Formatters.formatCurrency(payment.amountPaisa, sym),
            (if (isUrdu) "ادائیگی کا طریقہ" else "Payment Method") to "${payment.paymentMethod} (${payment.paymentType})",
            (if (isUrdu) "ریفرنس نمبر" else "Reference No.") to (payment.referenceNumber ?: "-"),
            (if (isUrdu) "باقی بیلنس" else "Remaining Balance") to Formatters.formatCurrency(remainingBalancePaisa, sym)
        )

        var ry = y + 14f
        pairs.forEach { (k, v) ->
            drawBiText(canvas, k, MARGIN + 16f, ry, 200f, lblPaint, isUrdu,
                if (isUrdu) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
            drawBiText(canvas, v, MARGIN + 220f, ry, CONTENT_WIDTH - 236f, valPaint, false,
                if (isUrdu) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_OPPOSITE)
            ry += 28f
        }

        val footPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_MUTED; textSize = 8.5f; typeface = regFace }
        drawBiText(
            canvas,
            "${if (isUrdu) "لیبر ریکارڈ" else "Labour Record"} • Developed by Madni • 03465440313",
            MARGIN, 430f, CONTENT_WIDTH, footPaint, false, Layout.Alignment.ALIGN_CENTER
        )
        pdf.finishPage(page)

        val outFile = File(getReportsDir(context), "Receipt_${payment.receiptNumber}.pdf")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    private fun drawHeader(
        canvas: Canvas,
        context: Context,
        settings: SettingsEntity,
        isUrdu: Boolean,
        boldFace: Typeface,
        regFace: Typeface,
        title: String,
        subtitle: String
    ): Float {
        val headerBottom = MARGIN + 78f
        canvas.drawRoundRect(MARGIN, MARGIN, PAGE_WIDTH - MARGIN, headerBottom, 10f, 10f, Paint().apply { color = DARK_GREEN })
        canvas.drawRect(MARGIN, headerBottom - 5f, PAGE_WIDTH - MARGIN, headerBottom, Paint().apply { color = ACCENT_GOLD })

        val logo = loadLogoBitmap(context, settings.companyLogoPath)
        if (logo != null) {
            val dest = RectF(MARGIN + 14f, MARGIN + 12f, MARGIN + 64f, MARGIN + 62f)
            canvas.drawBitmap(logo, null, dest, null)
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 16f; typeface = boldFace }
        val compPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D8F3DC"); textSize = 10.5f; typeface = regFace }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 10f; typeface = regFace }

        val textX = MARGIN + 78f
        val textW = CONTENT_WIDTH - 92f
        val compLine = buildString {
            append(settings.companyName.ifBlank { if (isUrdu) "لیبر ریکارڈ" else "Labour Record" })
            if (settings.contractorName.isNotBlank()) append("  •  ${settings.contractorName}")
            if (settings.companyPhone.isNotBlank()) append("  •  ${settings.companyPhone}")
        }
        drawBiText(canvas, compLine, textX, MARGIN + 12f, textW, compPaint, isUrdu)
        drawBiText(canvas, title, textX, MARGIN + 28f, textW, titlePaint, isUrdu)
        drawBiText(canvas, subtitle, textX, MARGIN + 52f, textW, subPaint, isUrdu)
        return headerBottom + 14f
    }

    private fun drawTableHeader(
        canvas: Canvas,
        y: Float,
        colWidths: FloatArray,
        headers: List<String>,
        boldFace: Typeface,
        isUrdu: Boolean
    ): Float {
        val h = 24f
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + h, Paint().apply { color = MID_GREEN })
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 8.8f; typeface = boldFace }
        var cx = MARGIN
        headers.forEachIndexed { idx, txt ->
            drawBiText(canvas, txt, cx + 3f, y + 6f, colWidths[idx] - 6f, p, isUrdu,
                if (idx == 0) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
            cx += colWidths[idx]
        }
        return y + h
    }

    private fun drawFooter(
        canvas: Canvas,
        settings: SettingsEntity,
        isUrdu: Boolean,
        regFace: Typeface,
        pageNum: Int
    ) {
        val y = PAGE_HEIGHT - 28f
        canvas.drawLine(MARGIN, y - 6f, PAGE_WIDTH - MARGIN, y - 6f, Paint().apply { color = BORDER_GRAY; strokeWidth = 0.7f })
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_MUTED; textSize = 8f; typeface = regFace }
        val genDate = Formatters.formatDisplayDate(Formatters.todayIso())
        val leftTxt = if (isUrdu) "تاریخِ اجراء: $genDate  |  لیبر ریکارڈ" else "Generated: $genDate  |  Labour Record"
        val rightTxt = "Developed by Madni • 03465440313  |  Page $pageNum"
        drawBiText(canvas, leftTxt, MARGIN, y, CONTENT_WIDTH / 2f, p, isUrdu, Layout.Alignment.ALIGN_NORMAL)
        drawBiText(canvas, rightTxt, MARGIN + CONTENT_WIDTH / 2f, y, CONTENT_WIDTH / 2f, p, false, Layout.Alignment.ALIGN_OPPOSITE)
    }

    private fun getReportsDir(context: Context): File {
        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun getFileUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    /**
     * Copies generated PDF into the device's public Downloads/LabourRecord folder.
     * Uses MediaStore on Android 10+ (zero permissions required!).
     */
    fun savePdfToDownloads(context: Context, pdfFile: File): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, pdfFile.name)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/LabourRecord")
            }
            val uri = context.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create Downloads file")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                FileInputStream(pdfFile).use { input -> input.copyTo(out) }
            }
            return "Downloads/LabourRecord/${pdfFile.name}"
        } else {
            val savedDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "LabourRecord")
            if (!savedDir.exists()) savedDir.mkdirs()
            val target = File(savedDir, pdfFile.name)
            pdfFile.copyTo(target, overwrite = true)
            return target.absolutePath
        }
    }

    fun sharePdf(context: Context, pdfFile: File, title: String) {
        val uri = getFileUri(context, pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * Opens WhatsApp (or WhatsApp Business) directly with the PDF attached so the user
     * can review and manually confirm sending. Falls back to the system share sheet if absent.
     */
    fun sharePdfViaWhatsApp(context: Context, pdfFile: File, caption: String): Boolean {
        val uri = getFileUri(context, pdfFile)
        val pm = context.packageManager
        val waPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
        return if (waPackage != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                setPackage(waPackage)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } else {
            sharePdf(context, pdfFile, caption)
            false
        }
    }

    fun printPdf(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Destination unavailable")
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }
}
