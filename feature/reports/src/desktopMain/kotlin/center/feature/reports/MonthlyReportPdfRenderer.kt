package center.feature.reports

import center.domain.usecase.MonthlyCenterReport
import center.ui.localization.AppLanguage
import center.ui.localization.CurrencyFormatter
import center.ui.localization.GradeLabelResolver
import center.ui.localization.PersonCodeFormatter
import kotlinx.datetime.LocalDate

/** Renders the Monthly Center Report as a formal print-ready A4 PDF using the unified 300 DPI renderer. */
class MonthlyReportPdfRenderer {
    fun render(
        report: MonthlyCenterReport,
        language: AppLanguage,
        generatedAt: LocalDate,
    ): ByteArray {
        val arabic = language == AppLanguage.Arabic
        val monthLabel = PrintReportEngine.localizedMonthYear(report.month, language)
        val writer =
            FormalPortraitReportWriter(
                title = if (arabic) "التقرير الشهري الشامل" else "Monthly Center Report",
                subtitle = if (arabic) "ملخص مالي وتشغيلي للسنتر" else "Financial and Operational Overview",
                periodOrRef = monthLabel,
                generatedDateLabel = if (arabic) "تاريخ الإنشاء: $generatedAt" else "Generated: $generatedAt",
                language = language,
            )

        // Treasury KPI Cards
        writer.drawSectionHeader(if (arabic) "ملخص الخزنة والسنتر" else "Center & Treasury Summary")
        writer.drawKpiRow(
            listOf(
                KpiCardSpec(
                    label = if (arabic) "إجمالي التحصيل" else "Collections",
                    value = CurrencyFormatter.formatMinor(report.treasury.collectionsMinor, language),
                    accent = PrintPalette.SuccessInk,
                    valueColor = PrintPalette.SuccessInk,
                ),
                KpiCardSpec(
                    label = if (arabic) "المصروفات التشغيلية" else "Operating Expenses",
                    value = CurrencyFormatter.formatMinor(report.treasury.expensesMinor, language),
                    accent = PrintPalette.GoldAccent,
                ),
                KpiCardSpec(
                    label = if (arabic) "مستحقات المدرسين" else "Teacher Payouts",
                    value = CurrencyFormatter.formatMinor(report.treasury.teacherPayoutsMinor, language),
                    accent = PrintPalette.NavyHeader,
                ),
                KpiCardSpec(
                    label = if (arabic) "صافي الربح" else "Net Profit",
                    value = CurrencyFormatter.formatMinor(report.treasury.netProfitMinor, language),
                    accent = if (report.treasury.netProfitMinor >= 0) PrintPalette.SuccessInk else PrintPalette.DangerInk,
                    valueColor = if (report.treasury.netProfitMinor >= 0) PrintPalette.SuccessInk else PrintPalette.DangerInk,
                ),
            ),
        )

        // Operational & Student Summary Box
        writer.drawMetadataBox(
            listOf(
                (if (arabic) "رواتب الموظفين الشهرية" else "Monthly Staff Salaries") to
                    CurrencyFormatter.formatMinor(report.treasury.staffSalariesMinor, language),
                (if (arabic) "المتأخرات المستحقة" else "Overdue Balance") to
                    CurrencyFormatter.formatMinor(report.treasury.overdueMinor, language),
                (if (arabic) "الطلاب النشطون" else "Active Students") to report.studentsSummary.activeCount.toString(),
                (if (arabic) "المدفوع بالكامل / متأخر" else "Paid / Outstanding") to
                    "${report.studentsSummary.paidCount} / ${report.studentsSummary.unpaidCount}",
                (if (arabic) "جلسات الدروس / التعويضية" else "Scheduled / Make-up") to
                    "${report.studentsSummary.scheduledSessionCount} / ${report.studentsSummary.makeupSessionCount}",
                (if (arabic) "سجلات الحضور" else "Attendance Records") to
                    "${report.studentsSummary.attendanceCount} (${report.studentsSummary.rescheduledDateCount})",
            ),
            columns = 3,
        )

        // Teachers Breakdown Table
        writer.drawSectionHeader(
            if (arabic) "تقرير المدرسين" else "Teachers Breakdown",
            badge = report.teachers.size.toString(),
        )
        writer.drawTable(
            columns =
                listOf(
                    TableColumnSpec(if (arabic) "الكود" else "ID", 0.95f, CellAlign.START),
                    TableColumnSpec(if (arabic) "اسم المدرس" else "Teacher Name", 1.85f, CellAlign.START),
                    TableColumnSpec(if (arabic) "الدروس" else "Lessons", 0.7f, CellAlign.CENTER),
                    TableColumnSpec(if (arabic) "عربي / لغات / برايفت" else "Ar / Lang / Pvt", 1.25f, CellAlign.CENTER),
                    TableColumnSpec(if (arabic) "الحضور / الساعات" else "Days / Hrs", 1.15f, CellAlign.CENTER),
                    TableColumnSpec(if (arabic) "المستحق" else "Expected", 1.15f, CellAlign.END),
                    TableColumnSpec(if (arabic) "المصروف" else "Paid", 1.15f, CellAlign.END),
                ),
            rows =
                report.teachers.map { teacher ->
                    listOf(
                        TableCellSpec(PersonCodeFormatter.format("TR", teacher.id), bold = true, color = PrintPalette.NavyHeader),
                        TableCellSpec(teacher.name, bold = true),
                        TableCellSpec(teacher.lessonCount.toString()),
                        TableCellSpec("${teacher.arabicStudentCount} / ${teacher.languagesStudentCount} / ${teacher.privateStudentCount}"),
                        TableCellSpec(
                            if (arabic) {
                                "${teacher.attendanceDays} يوم · ${teacher.workedMinutes.hours()} س"
                            } else {
                                "${teacher.attendanceDays}d · ${teacher.workedMinutes.hours()}h"
                            },
                        ),
                        TableCellSpec(CurrencyFormatter.formatMinor(teacher.expectedSalaryMinor, language), bold = true),
                        TableCellSpec(
                            CurrencyFormatter.formatMinor(teacher.paidMinor, language),
                            bold = true,
                            color = if (teacher.paidMinor > 0) PrintPalette.SuccessInk else PrintPalette.MutedInk,
                        ),
                    )
                },
            emptyMessage = if (arabic) "لا توجد بيانات مدرسين لهذا الشهر." else "No teacher records for this month.",
        )

        // Students Breakdown Table
        writer.drawSectionHeader(
            if (arabic) "تقرير الطلاب" else "Students Breakdown",
            badge = report.students.size.toString(),
        )
        writer.drawTable(
            columns =
                listOf(
                    TableColumnSpec(if (arabic) "الكود" else "ID", 0.95f, CellAlign.START),
                    TableColumnSpec(if (arabic) "اسم الطالب" else "Student Name", 1.85f, CellAlign.START),
                    TableColumnSpec(if (arabic) "الصف الدراسي" else "Grade", 1.35f, CellAlign.START),
                    TableColumnSpec(if (arabic) "الدروس" else "Lessons", 0.65f, CellAlign.CENTER),
                    TableColumnSpec(if (arabic) "المستحق" else "Due", 1.1f, CellAlign.END),
                    TableColumnSpec(if (arabic) "المدفوع" else "Paid", 1.1f, CellAlign.END),
                    TableColumnSpec(if (arabic) "المتبقي" else "Remaining", 1.1f, CellAlign.END),
                ),
            rows =
                report.students.map { student ->
                    listOf(
                        TableCellSpec(PersonCodeFormatter.format("ST", student.code), bold = true, color = PrintPalette.NavyHeader),
                        TableCellSpec(student.name, bold = true),
                        TableCellSpec(GradeLabelResolver.resolve(student.grade, language)),
                        TableCellSpec(student.lessonCount.toString()),
                        TableCellSpec(CurrencyFormatter.formatMinor(student.monthlyDueMinor, language)),
                        TableCellSpec(
                            CurrencyFormatter.formatMinor(student.paidMinor, language),
                            color = PrintPalette.SuccessInk,
                        ),
                        TableCellSpec(
                            CurrencyFormatter.formatMinor(student.remainingMinor, language),
                            bold = student.remainingMinor > 0,
                            color = if (student.remainingMinor > 0) PrintPalette.DangerInk else PrintPalette.MutedInk,
                        ),
                    )
                },
            emptyMessage = if (arabic) "لا توجد بيانات طلاب نشطين لهذا الشهر." else "No active student records for this month.",
        )

        // Staff Breakdown Table
        writer.drawSectionHeader(
            if (arabic) "تقرير الموظفين" else "Staff Breakdown",
            badge = report.staff.size.toString(),
        )
        writer.drawTable(
            columns =
                listOf(
                    TableColumnSpec(if (arabic) "الكود" else "ID", 1.0f, CellAlign.START),
                    TableColumnSpec(if (arabic) "اسم الموظف" else "Staff Name", 2.1f, CellAlign.START),
                    TableColumnSpec(if (arabic) "الوظيفة" else "Role", 1.5f, CellAlign.START),
                    TableColumnSpec(if (arabic) "الحضور / الساعات" else "Days / Hrs", 1.3f, CellAlign.CENTER),
                    TableColumnSpec(if (arabic) "الراتب الشهري" else "Monthly Salary", 1.4f, CellAlign.END),
                ),
            rows =
                report.staff.map { member ->
                    listOf(
                        TableCellSpec(PersonCodeFormatter.format("SF", member.id), bold = true, color = PrintPalette.NavyHeader),
                        TableCellSpec(member.name, bold = true),
                        TableCellSpec(member.role),
                        TableCellSpec(
                            if (arabic) {
                                "${member.attendanceDays} يوم · ${member.workedMinutes.hours()} س"
                            } else {
                                "${member.attendanceDays}d · ${member.workedMinutes.hours()}h"
                            },
                        ),
                        TableCellSpec(CurrencyFormatter.formatMinor(member.monthlySalaryMinor, language), bold = true),
                    )
                },
            emptyMessage = if (arabic) "لا توجد بيانات موظفين نشطين لهذا الشهر." else "No active staff records for this month.",
        )

        return writer.finish()
    }

    private fun Long.hours(): String = "${this / 60}.${(this % 60) * 10 / 60}"
}
