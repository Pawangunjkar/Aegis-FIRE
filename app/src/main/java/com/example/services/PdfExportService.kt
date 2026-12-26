package com.example.services

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintManager
import android.util.Log
import androidx.core.content.FileProvider
import com.example.models.FireParameters
import com.example.models.FireResult
import com.example.models.MonteCarloResult
import com.example.models.PortfolioSummary
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.util.Locale

object PdfExportService {

    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792
    private const val MARGIN_X = 44f
    private const val RIGHT_X = 568f
    internal const val MAX_TEXT_WIDTH = RIGHT_X - MARGIN_X
    private const val TOP_Y = 56f
    private const val BOTTOM_CONTENT_LIMIT = 736f

    internal data class RenderedPdfLine(
        val text: String,
        val pageIndex: Int,
        val y: Float,
        val widthPx: Float
    )

    internal data class PdfLayoutResult(
        val pageCount: Int,
        val lines: List<RenderedPdfLine>,
        val disclaimerLines: List<RenderedPdfLine>
    )

    internal fun measureTextWidth(paint: Paint, text: String): Float {
        if (text.isEmpty()) return 0f
        val measured = paint.measureText(text)
        return if (measured > 0f) measured else text.length * paint.textSize * 0.55f
    }

    internal fun wrapText(
        text: String,
        paint: Paint,
        maxWidth: Float = MAX_TEXT_WIDTH
    ): List<String> {
        if (text.isEmpty()) return listOf("")
        if (measureTextWidth(paint, text) <= maxWidth) return listOf(text)

        val result = mutableListOf<String>()
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        var currentLine = StringBuilder()

        for (word in words) {
            val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (measureTextWidth(paint, candidate) <= maxWidth) {
                if (currentLine.isNotEmpty()) currentLine.append(' ')
                currentLine.append(word)
            } else {
                if (currentLine.isNotEmpty()) {
                    result.add(currentLine.toString())
                    currentLine = StringBuilder()
                }
                if (measureTextWidth(paint, word) <= maxWidth) {
                    currentLine.append(word)
                } else {
                    var chunk = StringBuilder()
                    for (ch in word) {
                        val nextChunk = chunk.toString() + ch
                        if (chunk.isNotEmpty() && measureTextWidth(paint, nextChunk) > maxWidth) {
                            result.add(chunk.toString())
                            chunk = StringBuilder().append(ch)
                        } else {
                            chunk.append(ch)
                        }
                    }
                    if (chunk.isNotEmpty()) {
                        currentLine.append(chunk.toString())
                    }
                }
            }
        }
        if (currentLine.isNotEmpty()) {
            result.add(currentLine.toString())
        }
        return result
    }

    internal fun buildRoadmapPdfLayout(
        params: FireParameters,
        result: FireResult,
        mcResult: MonteCarloResult?,
        portfolioSummary: PortfolioSummary?,
        isIndianCurrency: Boolean
    ): PdfLayoutResult {
        return renderRoadmapPdf(
            document = null,
            params = params,
            result = result,
            mcResult = mcResult,
            portfolioSummary = portfolioSummary,
            isIndianCurrency = isIndianCurrency
        )
    }

    private fun renderRoadmapPdf(
        document: PdfDocument?,
        params: FireParameters,
        result: FireResult,
        mcResult: MonteCarloResult?,
        portfolioSummary: PortfolioSummary?,
        isIndianCurrency: Boolean
    ): PdfLayoutResult {
        val titlePaint = Paint().apply {
            color = Color.rgb(16, 185, 129)
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(51, 65, 85)
            textSize = 11.5f
            isAntiAlias = true
        }
        val disclaimerPaint = Paint().apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9.5f
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }

        val formatter = getCurrencyFormatter(isIndianCurrency)
        val renderedLines = mutableListOf<RenderedPdfLine>()
        val disclaimerLines = mutableListOf<RenderedPdfLine>()

        var pageNumber = 1
        var page = document?.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page?.canvas
        var y = TOP_Y

        fun startNewPage() {
            if (page != null) {
                document?.finishPage(page)
            }
            pageNumber += 1
            page = document?.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page?.canvas
            y = TOP_Y
        }

        fun ensureSpace(neededHeight: Float, limit: Float = BOTTOM_CONTENT_LIMIT) {
            if (y + neededHeight > limit) {
                startNewPage()
            }
        }

        fun drawWrappedLine(text: String, paint: Paint, lineHeight: Float = 16f) {
            wrapText(text, paint, MAX_TEXT_WIDTH).forEach { wrapped ->
                ensureSpace(lineHeight)
                canvas?.drawText(wrapped, MARGIN_X, y, paint)
                renderedLines.add(
                    RenderedPdfLine(
                        text = wrapped,
                        pageIndex = pageNumber,
                        y = y,
                        widthPx = measureTextWidth(paint, wrapped)
                    )
                )
                y += lineHeight
            }
        }

        fun drawMilestoneHeader() {
            ensureSpace(34f)
            canvas?.drawText("Age", MARGIN_X, y, headingPaint)
            canvas?.drawText("Gross Balance", 120f, y, headingPaint)
            canvas?.drawText("Net After-Tax", 290f, y, headingPaint)
            canvas?.drawText("Target FIRE", 450f, y, headingPaint)
            renderedLines.add(RenderedPdfLine("Age Gross Balance Net After-Tax Target FIRE", pageNumber, y, MAX_TEXT_WIDTH))
            y += 16f
        }

        drawWrappedLine("Aegis FIRE — Financial Independence Roadmap", titlePaint, lineHeight = 20f)
        canvas?.drawLine(MARGIN_X, y - 2f, RIGHT_X, y - 2f, dividerPaint)
        y += 20f

        drawWrappedLine("Executive Summary", headingPaint, lineHeight = 18f)
        val summaryLines = listOf(
            "Target FIRE Corpus: ${formatter.format(result.targetFireNumber)}",
            "Coast FIRE Threshold: ${formatter.format(result.coastFireNumber)}",
            "Gross Accumulated (Age ${params.targetAge}): ${formatter.format(result.grossAccumulated)}",
            "Estimated Tax Drag: ${formatter.format(result.taxDrag)}",
            "Net Post-Tax Corpus: ${formatter.format(result.netAccumulated)}",
            "FIRE Crossover Age: ${result.fireCrossoverAge?.toString() ?: "Not reached by ${params.targetAge}"}",
            "Depletion Projection: ${result.depletionYear?.let { "Age $it" } ?: "Sustainable (>50 yrs)"}"
        )
        summaryLines.forEach { drawWrappedLine(it, bodyPaint, lineHeight = 16f) }

        y += 10f
        drawWrappedLine("Model Assumptions", headingPaint, lineHeight = 18f)
        val assumptions = listOf(
            "Age Horizon: ${params.currentAge} -> ${params.targetAge} | Current Savings: ${formatter.format(params.currentSavings)}",
            "Monthly SIP: ${formatter.format(params.monthlySip)} (${Formatters.formatRatePercent(params.stepUpRate)}/yr step-up) | Monthly Expense: ${formatter.format(params.monthlyExpense)}",
            "Expected Return: ${Formatters.formatRatePercent(params.expectedReturn)} | Inflation: ${Formatters.formatRatePercent(params.inflationRate)} | Tax: ${Formatters.formatRatePercent(params.taxRate)} | SWR: ${Formatters.formatRatePercent(params.safeWithdrawalRate)}"
        )
        assumptions.forEach { drawWrappedLine(it, bodyPaint, lineHeight = 16f) }

        if (mcResult != null) {
            y += 10f
            val formattedPaths = NumberFormat.getIntegerInstance(Locale.US).format(mcResult.simulationCount)
            drawWrappedLine("Monte Carlo Stress Test ($formattedPaths Paths)", headingPaint, lineHeight = 18f)
            drawWrappedLine(
                "30-Year Survival: ${String.format(Locale.US, "%.1f", mcResult.longevityProbability)}% | 40-Year Survival: ${String.format(Locale.US, "%.1f", mcResult.longevity40Probability)}%",
                bodyPaint,
                lineHeight = 16f
            )
            val yr30Idx = 30.coerceAtMost(mcResult.percentile50.lastIndex)
            drawWrappedLine(
                "Year 30 Percentiles -> P10: ${formatter.format(mcResult.percentile10[yr30Idx])} | P50: ${formatter.format(mcResult.percentile50[yr30Idx])} | P90: ${formatter.format(mcResult.percentile90[yr30Idx])}",
                bodyPaint,
                lineHeight = 16f
            )
        }

        if (portfolioSummary != null && portfolioSummary.allocationSlices.isNotEmpty()) {
            y += 10f
            drawWrappedLine("Blended Portfolio Snapshot", headingPaint, lineHeight = 18f)
            val mix = portfolioSummary.allocationSlices.joinToString(" | ") {
                "${it.assetType.label}: ${String.format(Locale.US, "%.0f", it.percentage)}%"
            }
            drawWrappedLine(mix, bodyPaint, lineHeight = 16f)
        }

        y += 12f
        drawWrappedLine("Milestone Schedule (5-Year Checkpoints)", headingPaint, lineHeight = 18f)
        drawMilestoneHeader()

        val milestones = result.trajectory.filterIndexed { index, pt ->
            index == 0 || pt.age % 5 == 0 || index == result.trajectory.lastIndex
        }

        milestones.forEach { pt ->
            if (y + 15f > BOTTOM_CONTENT_LIMIT) {
                startNewPage()
                drawMilestoneHeader()
            }
            val grossStr = formatter.format(pt.grossBalance)
            val netStr = formatter.format(pt.netBalance)
            val targetStr = formatter.format(pt.targetBalance ?: result.targetFireNumber)
            canvas?.drawText("${pt.age}", MARGIN_X, y, bodyPaint)
            canvas?.drawText(grossStr, 120f, y, bodyPaint)
            canvas?.drawText(netStr, 290f, y, bodyPaint)
            canvas?.drawText(targetStr, 450f, y, bodyPaint)
            renderedLines.add(
                RenderedPdfLine(
                    text = "${pt.age} | $grossStr | $netStr | $targetStr",
                    pageIndex = pageNumber,
                    y = y,
                    widthPx = minOf(450f + measureTextWidth(bodyPaint, targetStr) - MARGIN_X, MAX_TEXT_WIDTH)
                )
            )
            y += 15f
        }

        val wrappedDisclaimer = wrapText(Formatters.FINANCIAL_DISCLAIMER, disclaimerPaint, MAX_TEXT_WIDTH)
        val disclaimerBlockHeight = wrappedDisclaimer.size * 13f
        val bottomDisclaimerTop = PAGE_HEIGHT - 24f - disclaimerBlockHeight
        if (y + 18f > bottomDisclaimerTop) {
            startNewPage()
        }
        var disclaimerY = maxOf(y + 16f, bottomDisclaimerTop)
        canvas?.drawLine(MARGIN_X, disclaimerY - 12f, RIGHT_X, disclaimerY - 12f, dividerPaint)
        wrappedDisclaimer.forEach { line ->
            canvas?.drawText(line, MARGIN_X, disclaimerY, disclaimerPaint)
            val entry = RenderedPdfLine(
                text = line,
                pageIndex = pageNumber,
                y = disclaimerY,
                widthPx = measureTextWidth(disclaimerPaint, line)
            )
            disclaimerLines.add(entry)
            renderedLines.add(entry)
            disclaimerY += 13f
        }

        if (page != null) {
            document?.finishPage(page)
        }

        return PdfLayoutResult(
            pageCount = pageNumber,
            lines = renderedLines,
            disclaimerLines = disclaimerLines
        )
    }

    fun generateRoadmapPdfFile(
        context: Context,
        params: FireParameters,
        result: FireResult,
        mcResult: MonteCarloResult?,
        portfolioSummary: PortfolioSummary?,
        isIndianCurrency: Boolean
    ): File? {
        var document: PdfDocument? = null
        return try {
            val doc = PdfDocument()
            document = doc
            renderRoadmapPdf(
                document = doc,
                params = params,
                result = result,
                mcResult = mcResult,
                portfolioSummary = portfolioSummary,
                isIndianCurrency = isIndianCurrency
            )
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.cacheDir
            val file = File(dir, "Aegis_FIRE_Roadmap.pdf")
            FileOutputStream(file).use { out ->
                doc.writeTo(out)
            }
            file
        } catch (e: Exception) {
            Log.e("PdfExportService", "Error writing PDF", e)
            null
        } finally {
            try {
                document?.close()
            } catch (_: Exception) {
            }
        }
    }

    fun generateAndPrintPdf(
        context: Context,
        params: FireParameters,
        result: FireResult,
        mcResult: MonteCarloResult?,
        portfolioSummary: PortfolioSummary?,
        isIndianCurrency: Boolean
    ): Boolean {
        val file = generateRoadmapPdfFile(context, params, result, mcResult, portfolioSummary, isIndianCurrency)
            ?: return false
        printPdf(context, file)
        return true
    }

    fun generateAndSharePdf(
        context: Context,
        params: FireParameters,
        result: FireResult,
        mcResult: MonteCarloResult?,
        portfolioSummary: PortfolioSummary?,
        isIndianCurrency: Boolean
    ): Boolean {
        val file = generateRoadmapPdfFile(context, params, result, mcResult, portfolioSummary, isIndianCurrency)
            ?: return false
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Aegis FIRE Financial Roadmap")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Aegis FIRE Roadmap"))
            true
        } catch (e: Exception) {
            Log.e("PdfExportService", "Error sharing PDF", e)
            false
        }
    }

    private fun printPdf(context: Context, file: File) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val printAdapter = object : PrintDocumentAdapter() {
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
                val info = android.print.PrintDocumentInfo.Builder(file.name)
                    .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out android.print.PageRange>?,
                destination: android.os.ParcelFileDescriptor?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onWriteCancelled()
                    return
                }
                try {
                    java.io.FileInputStream(file).use { input ->
                        java.io.FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print("Aegis FIRE Roadmap", printAdapter, null)
    }

    private fun getCurrencyFormatter(isIndian: Boolean): NumberFormat {
        return if (isIndian) {
            NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
                maximumFractionDigits = 0
            }
        } else {
            NumberFormat.getCurrencyInstance(Locale.US).apply {
                maximumFractionDigits = 0
            }
        }
    }
}
