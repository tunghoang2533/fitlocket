package com.example.fitlocket.util

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.fitlocket.ui.viewmodel.MonthlyReportData
import java.io.File
import java.io.FileOutputStream
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Item hiển thị cho thẻ thống kê. */
private data class StatsItem(val icon: String, val label: String, val value: String, val color: Int)

object ReportExporter {

    // Màu sắc
    private val BG_COLOR = Color.parseColor("#FF0D0D0D")
    private val CARD_COLOR = Color.parseColor("#FF1A1A1A")
    private val TEXT_PRIMARY = Color.parseColor("#FFFFFFFF")
    private val TEXT_SECONDARY = Color.parseColor("#FFB0B0B0")
    private val TEXT_MUTED = Color.parseColor("#FF707070")
    private val COLOR_CYAN = Color.parseColor("#FF00BCD4")
    private val COLOR_GREEN = Color.parseColor("#FF4CAF50")
    private val COLOR_ORANGE = Color.parseColor("#FFFF9800")
    private val COLOR_BLUE = Color.parseColor("#FF2196F3")
    private val COLOR_PURPLE = Color.parseColor("#FF9C27B0")
    private val COLOR_RED = Color.parseColor("#FFF44336")

    private val FONT_BOLD = Typeface.DEFAULT_BOLD

    fun shareAsImage(context: Context, report: MonthlyReportData, userName: String?) {
        val bitmap = createReportBitmap(report, userName) ?: run { shareAsText(context, report, userName); return }
        val file = saveBitmapToCache(context, bitmap, "fitlocket_report_${report.yearMonth}.png") ?: run { bitmap.recycle(); shareAsText(context, report, userName); return }
        bitmap.recycle()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Báo cáo sức khoẻ tháng ${report.yearMonth.monthValue}/${report.yearMonth.year}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Chia sẻ báo cáo"))
    }

    fun shareAsPdf(context: Context, report: MonthlyReportData, userName: String?) {
        val bitmap = createReportBitmap(report, userName) ?: return
        val file = createPdf(context, bitmap, report.yearMonth) ?: run { bitmap.recycle(); shareAsImage(context, report, userName); return }
        bitmap.recycle()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Báo cáo sức khoẻ tháng ${report.yearMonth.monthValue}/${report.yearMonth.year}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Chia sẻ PDF"))
    }

    private fun shareAsText(context: Context, report: MonthlyReportData, userName: String?) {
        val text = buildReportText(report, userName)
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, "Báo cáo sức khoẻ tháng ${report.yearMonth.monthValue}/${report.yearMonth.year}")
        }, "Chia sẻ báo cáo"))
    }

    // ====================================================================
    //  BITMAP
    // ====================================================================

    private fun createReportBitmap(report: MonthlyReportData, userName: String?): Bitmap? {
        val width = 720 // px - smaller to avoid OOM
        val titleH = 180; val rowH = 200; val chartH = if (report.weightMetrics.size >= 2) 350 else 0
        val detailCardH = if (report.weightMetrics.isNotEmpty()) 180 else 0
        val workoutH = if (report.totalWorkouts > 0) 280 else 0; val waterStepsH = 260
        val stepsChartH = if (report.dailySteps.isNotEmpty()) minOf(report.dailySteps.size * 40 + 100, 1400) else 0
        val summaryH = 500
        val height = titleH + rowH + chartH + detailCardH + workoutH + waterStepsH + stepsChartH + summaryH + 120
        if (height <= 0 || height > 8000) return null

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BG_COLOR)
        var y = 50f

        y = drawHeader(canvas, width, y, report.yearMonth, userName)
        y += 20f; y = drawSummaryStats(canvas, width, y, report)
        if (report.weightMetrics.size >= 2) { y += 20f; y = drawWeightChart(canvas, width, y, report) }
        if (report.weightMetrics.isNotEmpty()) { y += 10f; y = drawWeightDetails(canvas, width, y, report) }
        if (report.totalWorkouts > 0) { y += 20f; y = drawWorkoutSection(canvas, width, y, report) }
        y += 20f; y = drawWaterStepsSection(canvas, width, y, report)
        if (report.dailySteps.isNotEmpty()) { y += 10f; y = drawStepsChart(canvas, width, y, report) }
        y += 20f; y = drawOverallSummary(canvas, width, y, report)
        return bitmap
    }

    private fun drawHeader(canvas: Canvas, w: Int, y: Float, ym: YearMonth, userName: String?): Float {
        val cardPaint = Paint().apply { color = CARD_COLOR }
        canvas.drawRoundRect(30f, y, (w - 30).toFloat(), y + 140f, 20f, 20f, cardPaint)
        var cy = y + 25f
        val titlePaint = Paint().apply { color = COLOR_CYAN; textSize = 28f; typeface = FONT_BOLD; isAntiAlias = true }
        canvas.drawText("FitLocket", 55f, cy, titlePaint)
        val monthPaint = Paint().apply { color = TEXT_PRIMARY; textSize = 24f; typeface = FONT_BOLD; isAntiAlias = true }
        canvas.drawText("BÁO CÁO THÁNG ${ym.monthValue}/${ym.year}", 55f, cy + 40f, monthPaint)
        if (userName != null) {
            val userPaint = Paint().apply { color = TEXT_SECONDARY; textSize = 18f; isAntiAlias = true }
            canvas.drawText("Người dùng: $userName", 55f, cy + 75f, userPaint)
        }
        canvas.drawText("💪", (w - 80).toFloat(), cy + 5f, Paint().apply { textSize = 40f; isAntiAlias = true })
        return y + 150f
    }

    private fun drawSummaryStats(canvas: Canvas, w: Int, y: Float, report: MonthlyReportData): Float {
        val cardW = ((w - 100) / 2).toFloat(); val cardH = 70f
        val items = listOf(
            StatsItem("⚖️", "Cân nặng TB", report.weightAvg?.let { "${it} kg" } ?: "---", COLOR_CYAN),
            StatsItem("🏋️", "Tổng buổi tập", "${report.totalWorkouts}", COLOR_ORANGE),
            StatsItem("💧", "Nước TB/ngày", "${report.avgDailyWaterMl} ml", COLOR_BLUE),
            StatsItem("🚶", "Bước TB/ngày", if (report.avgDailySteps > 0) "${report.avgDailySteps}" else "---", COLOR_GREEN)
        )
        val paint = Paint().apply { color = CARD_COLOR }
        items.forEachIndexed { i, it ->
            val cx = 35f + (i % 2) * (cardW + 15f); val cardY = y + (i / 2) * (cardH + 12f)
            canvas.drawRoundRect(cx, cardY, cx + cardW, cardY + cardH, 14f, 14f, paint)
            canvas.drawText(it.icon, cx + 10f, cardY + 45f, Paint().apply { textSize = 24f; isAntiAlias = true })
            canvas.drawText(it.label, cx + 50f, cardY + 28f, Paint().apply { color = TEXT_MUTED; textSize = 14f; isAntiAlias = true })
            canvas.drawText(it.value, cx + 50f, cardY + 55f, Paint().apply { color = it.color; textSize = 22f; typeface = FONT_BOLD; isAntiAlias = true })
        }
        return y + 2 * (cardH + 12f)
    }

    private fun drawWeightChart(canvas: Canvas, w: Int, y: Float, report: MonthlyReportData): Float {
        val cardPaint = Paint().apply { color = CARD_COLOR }; val chartH = 260f; val left = 30f; val chartW = (w - 60).toFloat()
        canvas.drawRoundRect(left, y, left + chartW, y + chartH + 50f, 20f, 20f, cardPaint)
        canvas.drawText("📈 Biểu đồ cân nặng", 55f, y + 35f, Paint().apply { color = TEXT_PRIMARY; textSize = 20f; typeface = FONT_BOLD; isAntiAlias = true })

        val metrics = report.weightMetrics
        if (metrics.size >= 2) {
            val wMin = metrics.minOf { it.weight } - 1.5; val wMax = metrics.maxOf { it.weight } + 1.5
            val cTop = y + 60f; val cBot = y + chartH; val cLeft = left + 70f; val cRight = left + chartW - 20f
            val cW = cRight - cLeft; val cH = cBot - cTop
            val gridPaint = Paint().apply { color = Color.parseColor("#FF333333"); strokeWidth = 1f }
            for (i in 0..4) { val gy = cTop + cH * i / 4; canvas.drawLine(cLeft, gy, cRight, gy, gridPaint) }

            val path = Path()
            metrics.forEachIndexed { idx, m ->
                val x = cLeft + cW * idx / (metrics.size - 1).coerceAtLeast(1)
                val yp = cTop + cH * ((wMax - m.weight) / (wMax - wMin)).toFloat()
                if (idx == 0) path.moveTo(x, yp) else path.lineTo(x, yp)
            }
            canvas.drawPath(path, Paint().apply { color = COLOR_CYAN; strokeWidth = 3f; style = Paint.Style.STROKE; isAntiAlias = true; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND })
            metrics.forEachIndexed { idx, m ->
                val x = cLeft + cW * idx / (metrics.size - 1).coerceAtLeast(1)
                val yp = cTop + cH * ((wMax - m.weight) / (wMax - wMin)).toFloat()
                canvas.drawCircle(x, yp, 6f, Paint().apply { color = COLOR_CYAN; isAntiAlias = true })
                canvas.drawCircle(x, yp, 3f, Paint().apply { color = Color.WHITE; isAntiAlias = true })
            }
            val sdf = DateTimeFormatter.ofPattern("dd/MM")
            val first = sdf.format(metrics.first().let { java.time.Instant.ofEpochMilli(it.timestamp).atZone(java.time.ZoneId.systemDefault()) })
            val last = sdf.format(metrics.last().let { java.time.Instant.ofEpochMilli(it.timestamp).atZone(java.time.ZoneId.systemDefault()) })
            canvas.drawText(first, cLeft, cBot + 28f, Paint().apply { color = TEXT_MUTED; textSize = 12f; isAntiAlias = true })
            canvas.drawText(last, cRight - 40f, cBot + 28f, Paint().apply { color = TEXT_MUTED; textSize = 12f; isAntiAlias = true })
        }
        return y + chartH + 60f
    }

    private fun drawWeightDetails(canvas: Canvas, w: Int, y: Float, report: MonthlyReportData): Float {
        val cardW = ((w - 110) / 4).toFloat(); val paint = Paint().apply { color = CARD_COLOR }
        listOf(
            StatsItem("▶️", "Đầu", report.weightStart?.let { "${it} kg" } ?: "---", COLOR_CYAN),
            StatsItem("◀️", "Cuối", report.weightCurrent?.let { "${it} kg" } ?: "---", COLOR_CYAN),
            StatsItem("📉", "Thấp", report.weightMin?.let { "${it} kg" } ?: "---", COLOR_GREEN),
            StatsItem("📈", "Cao", report.weightMax?.let { "${it} kg" } ?: "---", COLOR_RED)
        ).forEachIndexed { i, it ->
            val cx = 30f + i * (cardW + 10f); canvas.drawRoundRect(cx, y, cx + cardW, y + 90f, 10f, 10f, paint)
            canvas.drawText(it.icon, cx + cardW / 2f - 10f, y + 28f, Paint().apply { textSize = 20f; isAntiAlias = true })
            canvas.drawText(it.value, cx + cardW / 2f - 25f, y + 58f, Paint().apply { color = it.color; textSize = 16f; typeface = FONT_BOLD; isAntiAlias = true })
        }
        return y + 100f
    }

    private fun drawWorkoutSection(canvas: Canvas, w: Int, y: Float, report: MonthlyReportData): Float {
        val paint = Paint().apply { color = CARD_COLOR }
        canvas.drawRoundRect(30f, y, (w - 30).toFloat(), y + 220f, 20f, 20f, paint)
        canvas.drawText("🏋️ Hoạt động tập luyện", 55f, y + 35f, Paint().apply { color = TEXT_PRIMARY; textSize = 20f; typeface = FONT_BOLD; isAntiAlias = true })
        canvas.drawText("${report.totalWorkouts} buổi", (w - 80).toFloat(), y + 35f, Paint().apply { color = COLOR_ORANGE; textSize = 28f; typeface = FONT_BOLD; isAntiAlias = true })

        val avgM = if (report.totalWorkouts > 0) report.totalWorkoutMinutes / report.totalWorkouts else 0
        val stats = listOf(
            StatsItem("⭐", "XP", "${report.totalXp}", COLOR_GREEN),
            StatsItem("⏱️", "Phút", "${report.totalWorkoutMinutes}", COLOR_PURPLE),
            StatsItem("📊", "TB", "$avgM", COLOR_ORANGE)
        )
        val sw = ((w - 130) / 3).toFloat()
        stats.forEachIndexed { i, it ->
            val sx = 45f + i * (sw + 15f)
            canvas.drawText(it.icon, sx + sw / 2f - 16f, y + 100f, Paint().apply { textSize = 32f; isAntiAlias = true })
            canvas.drawText(it.value, sx + sw / 2f - 20f, y + 145f, Paint().apply { color = it.color; textSize = 26f; typeface = FONT_BOLD; isAntiAlias = true })
            canvas.drawText(it.label, sx + sw / 2f - 12f, y + 175f, Paint().apply { color = TEXT_MUTED; textSize = 14f; isAntiAlias = true })
        }
        return y + 230f
    }

    private fun drawWaterStepsSection(canvas: Canvas, w: Int, y: Float, report: MonthlyReportData): Float {
        val cardW = ((w - 90) / 2).toFloat(); val cardH = 190f; val paint = Paint().apply { color = CARD_COLOR }
        // Water
        canvas.drawRoundRect(30f, y, 30f + cardW, y + cardH, 20f, 20f, paint)
        canvas.drawText("💧", 30f + cardW / 2f - 16f, y + 45f, Paint().apply { textSize = 32f; isAntiAlias = true })
        val wt = if (report.totalWaterMl > 1000) "${report.totalWaterMl / 1000}L" else "${report.totalWaterMl}ml"
        canvas.drawText(wt, 30f + cardW / 2f - 30f, y + 100f, Paint().apply { color = COLOR_BLUE; textSize = 34f; typeface = FONT_BOLD; isAntiAlias = true })
        canvas.drawText("TB ${report.avgDailyWaterMl}ml/ngày", 30f + 15f, y + 160f, Paint().apply { color = TEXT_SECONDARY; textSize = 14f; isAntiAlias = true })
        // Steps
        canvas.drawRoundRect(30f + cardW + 30f, y, 30f + cardW + 30f + cardW, y + cardH, 20f, 20f, paint)
        canvas.drawText("🚶", 30f + cardW + 30f + cardW / 2f - 16f, y + 45f, Paint().apply { textSize = 32f; isAntiAlias = true })
        val st = if (report.totalSteps > 1000) "${report.totalSteps / 1000}K" else "${report.totalSteps}"
        canvas.drawText(st, 30f + cardW + 30f + cardW / 2f - 30f, y + 100f, Paint().apply { color = COLOR_GREEN; textSize = 34f; typeface = FONT_BOLD; isAntiAlias = true })
        canvas.drawText("TB ${report.avgDailySteps}/ngày", 30f + cardW + 30f + 15f, y + 160f, Paint().apply { color = TEXT_SECONDARY; textSize = 14f; isAntiAlias = true })
        return y + cardH + 10f
    }

    private fun drawStepsChart(canvas: Canvas, w: Int, y: Float, report: MonthlyReportData): Float {
        val sortedDays = report.dailySteps.keys.sorted()
        val maxS = sortedDays.maxOfOrNull { report.dailySteps[it] ?: 0L }?.toFloat()?.coerceAtLeast(1f) ?: 1f
        val n = minOf(sortedDays.size, 31); val bH = 24f; val gap = 5f; val cH = n * (bH + gap) + 80f
        val paint = Paint().apply { color = CARD_COLOR }
        canvas.drawRoundRect(30f, y, (w - 30).toFloat(), y + cH, 20f, 20f, paint)
        canvas.drawText("🚶 Bước chân theo ngày", 55f, y + 32f, Paint().apply { color = TEXT_PRIMARY; textSize = 20f; typeface = FONT_BOLD; isAntiAlias = true })
        var by = y + 55f; val bl = 60f; val bmw = (w - 160).toFloat()
        sortedDays.take(31).forEach { date ->
            val st = report.dailySteps[date] ?: 0L
            val frac = (st.toFloat() / maxS).coerceIn(0.05f, 1f)
            canvas.drawText(date.format(DateTimeFormatter.ofPattern("dd")), bl - 25f, by + 17f, Paint().apply { color = TEXT_SECONDARY; textSize = 14f; isAntiAlias = true })
            canvas.drawRoundRect(bl, by, bl + bmw, by + bH, 4f, 4f, Paint().apply { color = Color.parseColor("#FF2A2A2A") })
            canvas.drawRoundRect(bl, by, bl + bmw * frac, by + bH, 4f, 4f, Paint().apply { color = COLOR_GREEN })
            canvas.drawText("${st / 1000}K", bl + bmw + 8f, by + 17f, Paint().apply { color = TEXT_MUTED; textSize = 12f; isAntiAlias = true })
            by += bH + gap
        }
        return y + cH + 15f
    }

    private fun drawOverallSummary(canvas: Canvas, w: Int, y: Float, report: MonthlyReportData): Float {
        val text = buildReportText(report, null)
        val lines = text.count { it == '\n' } + 1; val tH = lines * 26f + 100f
        val paint = Paint().apply { color = CARD_COLOR }
        canvas.drawRoundRect(30f, y, (w - 30).toFloat(), y + tH, 20f, 20f, paint)
        canvas.drawText("📋 Tổng kết tháng", 55f, y + 35f, Paint().apply { color = TEXT_PRIMARY; textSize = 20f; typeface = FONT_BOLD; isAntiAlias = true })
        var ly = y + 65f
        text.split("\n").forEach { line ->
            canvas.drawText(line, 55f, ly, Paint().apply { color = TEXT_SECONDARY; textSize = 15f; isAntiAlias = true })
            ly += 26f
        }
        return y + tH + 15f
    }

    // ====================================================================
    //  HELPERS
    // ====================================================================

    private fun saveBitmapToCache(context: Context, bitmap: Bitmap, fileName: String): File? = try {
        val dir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
        File(dir, fileName).also { f -> FileOutputStream(f).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    } catch (_: Exception) { null }

    private fun createPdf(context: Context, bitmap: Bitmap, ym: YearMonth): File? = try {
        val dir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
        val file = File(dir, "fitlocket_report_${ym}.pdf")
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
        val page = document.startPage(pageInfo)
        page.canvas.drawBitmap(bitmap, 0f, 0f, null)
        document.finishPage(page)
        document.writeTo(FileOutputStream(file))
        document.close()
        file
    } catch (_: Exception) { null }

    private fun buildReportText(report: MonthlyReportData, userName: String?): String = buildString {
        appendLine("📊 FITLOCKET - BÁO CÁO THÁNG ${report.yearMonth.monthValue}/${report.yearMonth.year}")
        if (userName != null) appendLine("Người dùng: $userName")
        appendLine()
        if (report.weightStart != null && report.weightCurrent != null) {
            val diff = report.weightCurrent - report.weightStart
            val dir = if (diff < 0) "giảm" else if (diff > 0) "tăng" else "giữ nguyên"
            appendLine("⚖️ Cân nặng: $dir ${String.format(Locale.US, "%.1f", kotlin.math.abs(diff))} kg")
            appendLine("   Đầu: ${report.weightStart} kg → Cuối: ${report.weightCurrent} kg")
        }
        if (report.bmiAvg != null) {
            val cat = when { report.bmiAvg < 18.5 -> "Thiếu cân"; report.bmiAvg < 25.0 -> "Bình thường"; report.bmiAvg < 30.0 -> "Thừa cân"; else -> "Béo phì" }
            appendLine("📊 BMI: ${report.bmiAvg} ($cat)")
        }
        appendLine()
        appendLine("🏋️ Tập luyện: ${report.totalWorkouts} buổi, ${report.totalWorkoutMinutes} phút")
        appendLine("⭐ XP: ${report.totalXp}")
        appendLine()
        appendLine("💧 Nước uống: ${report.totalWaterMl / 1000}L (TB ${report.avgDailyWaterMl}ml/ngày)")
        if (report.totalSteps > 0) appendLine("🚶 Bước chân: ${report.totalSteps} bước (TB ${report.avgDailySteps}/ngày)")
        appendLine()
        appendLine("📱 Được tạo bởi FitLocket")
    }
}
