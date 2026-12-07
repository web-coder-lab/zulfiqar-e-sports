package com.zulfiqaresports.app.results.export

import android.content.Context
import android.net.Uri
import com.zulfiqaresports.app.results.domain.ReportFormatters
import com.zulfiqaresports.app.results.domain.ResultReportValidator
import com.zulfiqaresports.app.results.model.ReportAudience
import com.zulfiqaresports.app.results.model.ResultReport
import com.zulfiqaresports.app.results.render.ResultPdfRenderer
import com.zulfiqaresports.app.results.render.ResultPngRenderer
import java.io.IOException

/**
 * Exports through Android's Storage Access Framework destination URI.
 * The user chooses the save location; no broad storage permission is needed.
 * Call these methods from Dispatchers.IO, not the main/UI thread.
 */
object ResultExportService {
    @Throws(IOException::class, IllegalArgumentException::class)
    fun exportPng(
        context: Context,
        destination: Uri,
        report: ResultReport,
        audience: ReportAudience = ReportAudience.PUBLIC
    ) {
        ResultReportValidator.validateFinalReport(report)
        val bitmap = ResultPngRenderer.render(report, audience)
        try {
            val output = context.contentResolver.openOutputStream(destination)
                ?: throw IOException("Could not open the selected PNG destination.")
            output.use { stream ->
                if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw IOException("PNG encoding failed.")
                }
                stream.flush()
            }
        } finally {
            bitmap.recycle()
        }
    }

    @Throws(IOException::class, IllegalArgumentException::class)
    fun exportPdf(
        context: Context,
        destination: Uri,
        report: ResultReport,
        audience: ReportAudience = ReportAudience.PUBLIC
    ) {
        ResultReportValidator.validateFinalReport(report)
        val output = context.contentResolver.openOutputStream(destination)
            ?: throw IOException("Could not open the selected PDF destination.")
        output.use { stream -> ResultPdfRenderer.write(report, audience, stream) }
    }

    fun suggestedPngName(report: ResultReport): String =
        "${ReportFormatters.safeFileName(report.recordName)}-results.png"

    fun suggestedPdfName(report: ResultReport): String =
        "${ReportFormatters.safeFileName(report.recordName)}-results.pdf"
}
