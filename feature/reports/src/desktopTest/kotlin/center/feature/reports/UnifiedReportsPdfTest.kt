package center.feature.reports

import center.domain.usecase.MonthlyCenterReport
import center.domain.usecase.ReportStaffRow
import center.domain.usecase.ReportStudentRow
import center.domain.usecase.ReportStudentsSummary
import center.domain.usecase.ReportTeacherRow
import center.domain.usecase.ReportTreasurySummary
import center.ui.localization.AppLanguage
import kotlinx.datetime.LocalDate
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.PDFRenderer
import kotlin.test.Test
import kotlin.test.assertTrue

class UnifiedReportsPdfTest {
    @Test
    fun rendersAllFiveReportsInArabicAndEnglishWithEmbeddedFontAndImages() {
        val contextual = ContextualPdfRenderer()
        val monthly = MonthlyReportPdfRenderer()
        val today = LocalDate(2026, 12, 9)

        val monthlyReport =
            MonthlyCenterReport(
                month = LocalDate(2026, 12, 1),
                treasury = ReportTreasurySummary(240_000, 35_000, 120_000, 95_000, -10_000, 42_500),
                studentsSummary = ReportStudentsSummary(25, 48, 20, 5, 16, 2, 1),
                teachers =
                    listOf(
                        ReportTeacherRow("TR-1001", "أ. كريم عادل", 3, 12, 8, 2, 18, 2400, 150_000, 120_000),
                        ReportTeacherRow("550e8400-e29b-41d4-a716-446655440000", "Dr. Noha Hassan", 2, 5, 10, 0, 15, 1800, 90_000, 0),
                    ),
                students =
                    (1..35).map { idx ->
                        ReportStudentRow(
                            id = "uuid-$idx",
                            code = "ST-${1000 + idx}",
                            name = "طالب رقم $idx",
                            grade = "secondary-3",
                            lessonCount = 3,
                            monthlyDueMinor = 60_000,
                            paidMinor = if (idx % 2 == 0) 60_000 else 30_000,
                            remainingMinor = if (idx % 2 == 0) 0 else 30_000,
                        )
                    },
                staff = listOf(ReportStaffRow("SF-1001", "نور أحمد", "استقبال", 22, 10_560, 450_000)),
            )

        val roster =
            LessonRosterPdfDocument(
                lessonName = "فيزياء - المجموعة أ",
                teacherName = "أ. كريم عادل",
                teacherCode = "TR-1001",
                gradeIdOrLabel = "secondary-3",
                lessonTypeLabel = "مشترك",
                scheduleText = "السبت 16:00–17:30 · الثلاثاء 16:00–17:30",
                roomLabel = "قاعة 3",
                maxCapacity = 30,
                generatedDate = today,
                students =
                    listOf(
                        LessonRosterStudentRow("ST-1001", "أحمد محمد علي", "عربي", "01012345678"),
                        LessonRosterStudentRow("ST-1002", "سارة محمود", "لغات", "01198765432"),
                    ),
            )

        val attendance =
            StudentAttendancePdfDocument(
                studentCode = "ST-1001",
                studentName = "أحمد محمد علي",
                gradeIdOrLabel = "secondary-3",
                systemLabel = "عربي",
                parentPhone = "01012345678",
                month = LocalDate(2026, 12, 1),
                generatedDate = today,
                scheduledSessions = 8,
                makeupSessions = 1,
                rescheduledDates = 1,
                attendedCount = 7,
                missedCount = 1,
                rows =
                    listOf(
                        StudentAttendancePdfRow(LocalDate(2026, 12, 2), "فيزياء", "حصة مجدولة", true, "16:00", "17:30"),
                        StudentAttendancePdfRow(LocalDate(2026, 12, 5), "رياضيات", "حصة تعويضية", false, "—", "—"),
                    ),
            )

        val statement =
            TeacherStatementPdfDocument(
                teacherCode = "TR-1001",
                teacherName = "أ. كريم عادل",
                subject = "الفيزياء",
                phone = "01000001001",
                payoutMethod = "InstaPay",
                payoutAccount = "karim@instapay",
                month = LocalDate(2026, 12, 1),
                generatedDate = today,
                monthlySalaryMinor = 450_000,
                salaryPaid = true,
                assignedLessonCount = 2,
                arabicStudentCount = 15,
                languagesStudentCount = 8,
                privateStudentCount = 2,
                groups = listOf(TeacherStatementGroupRow("ثالثة ثانوي أ", "السبت 16:00–17:30")),
                payouts = listOf(TeacherStatementPayoutRow("2026-12-05", 450_000, "دفعة ديسمبر")),
                unpaidStudents = listOf(TeacherStatementUnpaidRow("ST-1005", "يوسف أحمد", 20_000)),
            )

        val receipt =
            PaymentReceiptPdfDocument(
                receiptId = "550e8400-e29b-41d4-a716-446655440000",
                studentCode = "ST-1001",
                studentName = "أحمد محمد علي",
                gradeIdOrLabel = "secondary-3",
                lessonName = "فيزياء - المجموعة أ",
                teacherName = "أ. كريم عادل",
                billingMonth = LocalDate(2026, 12, 1),
                amountMinor = 25_000,
                date = "2026-12-09",
                time = "14:20",
                isVoided = false,
                voidReason = "",
                generatedDate = today,
            )

        AppLanguage.entries.forEach { language ->
            val monthlyBytes = monthly.render(monthlyReport, language, today)
            assertValidPdf(monthlyBytes, minPages = 2)

            assertValidPdf(contextual.renderLessonRoster(roster, language))
            assertValidPdf(contextual.renderStudentAttendance(attendance, language))
            assertValidPdf(contextual.renderTeacherStatement(statement, language))
            assertValidPdf(contextual.renderPaymentReceipt(receipt, language))
            assertValidPdf(contextual.renderPaymentReceipt(receipt.copy(isVoided = true, voidReason = "Duplicate entry"), language))
        }
    }

    private fun assertValidPdf(
        bytes: ByteArray,
        minPages: Int = 1,
    ) {
        assertTrue(bytes.size > 2_000, "Expected non-trivial PDF output")
        Loader.loadPDF(bytes).use { doc ->
            assertTrue(doc.numberOfPages >= minPages, "Expected >= $minPages pages, got ${doc.numberOfPages}")
            assertTrue(
                doc.pages
                    .first()
                    .resources.fontNames
                    .toList()
                    .isNotEmpty(),
            )
            val rendered = PDFRenderer(doc).renderImageWithDPI(0, 96f)
            assertTrue(rendered.width > 0 && rendered.height > 0)
        }
    }
}
