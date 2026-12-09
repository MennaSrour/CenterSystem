package center.feature.reports

import center.domain.usecase.MonthlyCenterReport
import center.ui.localization.AppLanguage
import kotlinx.datetime.LocalDate

class DesktopMonthlyReportPlatform(
    private val renderer: MonthlyReportPdfRenderer = MonthlyReportPdfRenderer(),
    private val actions: ReportPdfActions = ReportPdfActions(),
    private val contextualRenderer: ContextualPdfRenderer = ContextualPdfRenderer(),
) : MonthlyReportPlatform,
    ContextualPdfPlatform {
    override fun createPdf(
        report: MonthlyCenterReport,
        language: AppLanguage,
        generatedAt: LocalDate,
    ): ByteArray = renderer.render(report, language, generatedAt)

    override suspend fun savePdf(
        title: String,
        fileName: String,
        overwrite: String,
        bytes: ByteArray,
    ): Boolean = actions.save(title, fileName, overwrite, bytes) != null

    override suspend fun printPdf(
        title: String,
        bytes: ByteArray,
    ): Boolean = actions.print(title, bytes)

    override fun createContextPdf(
        title: String,
        lines: List<String>,
        language: AppLanguage,
    ): ByteArray = contextualRenderer.render(title, lines, language)

    override fun createTimetablePdf(
        document: TimetablePdfDocument,
        language: AppLanguage,
    ): ByteArray = contextualRenderer.renderTimetable(document, language)

    override fun createLessonRosterPdf(
        document: LessonRosterPdfDocument,
        language: AppLanguage,
    ): ByteArray = contextualRenderer.renderLessonRoster(document, language)

    override fun createStudentAttendancePdf(
        document: StudentAttendancePdfDocument,
        language: AppLanguage,
    ): ByteArray = contextualRenderer.renderStudentAttendance(document, language)

    override fun createTeacherStatementPdf(
        document: TeacherStatementPdfDocument,
        language: AppLanguage,
    ): ByteArray = contextualRenderer.renderTeacherStatement(document, language)

    override fun createPaymentReceiptPdf(
        document: PaymentReceiptPdfDocument,
        language: AppLanguage,
    ): ByteArray = contextualRenderer.renderPaymentReceipt(document, language)

    override suspend fun saveContextPdf(
        title: String,
        fileName: String,
        overwrite: String,
        bytes: ByteArray,
    ): Boolean = actions.save(title, fileName, overwrite, bytes) != null

    override suspend fun printContextPdf(
        title: String,
        bytes: ByteArray,
    ): Boolean = actions.print(title, bytes)
}
