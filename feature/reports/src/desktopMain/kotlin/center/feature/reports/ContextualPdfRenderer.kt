package center.feature.reports

import center.ui.localization.AppLanguage
import center.ui.localization.CurrencyFormatter
import center.ui.localization.GradeLabelResolver
import center.ui.localization.PersonCodeFormatter
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import java.awt.Color
import java.io.ByteArrayOutputStream

internal data class TimetablePdfLayout(
    val scale: Float,
    val rowHeights: List<Float>,
    val availableHeight: Float,
)

/** Unified 300 DPI print-ready PDF renderer for Weekly Timetable and all contextual reports. */
class ContextualPdfRenderer {
    fun renderTimetable(
        documentData: TimetablePdfDocument,
        language: AppLanguage,
    ): ByteArray {
        require(documentData.dayHeaders.size == 7)
        require(documentData.periods.all { it.dayLessons.size == 7 })
        val layout = calculateTimetableLayout(documentData, language)
        val scale = layout.scale
        val heights = layout.rowHeights
        val rtl = language == AppLanguage.Arabic

        PDDocument().use { document ->
            val embeddedFont = PrintReportEngine.loadEmbeddedFont(document)
            val logoXObject = PrintReportEngine.createLogoXObject(document)
            val page = PDPage(PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width))
            document.addPage(page)
            PDPageContentStream(document, page).use { stream ->
                PrintReportEngine.embedSearchableMarker(stream, embeddedFont)
                val pageWidth = page.mediaBox.width
                val pageHeight = page.mediaBox.height
                val margin = TIMETABLE_MARGIN
                val tableWidth = pageWidth - margin * 2
                val periodWidth = TIMETABLE_PERIOD_WIDTH
                val dayWidth = (tableWidth - periodWidth) / 7f
                val tableHeaderHeight = TIMETABLE_HEADER_HEIGHT
                val bannerHeight = 52f
                val bannerBottom = pageHeight - 16f - bannerHeight

                // Formal Navy Banner + Gold Accent Rule + Real Center One Logo
                PrintReportEngine.fillRoundedRect(stream, margin, bannerBottom, tableWidth, bannerHeight, 6f, PrintPalette.NavyHeader)
                stream.setNonStrokingColor(PrintPalette.GoldAccent)
                stream.addRect(margin, bannerBottom - 3f, tableWidth, 3f)
                stream.fill()

                val logoSize = 38f
                val logoX = if (rtl) pageWidth - margin - 12f - logoSize else margin + 12f
                val logoY = bannerBottom + (bannerHeight - logoSize) / 2f
                logoXObject?.let { stream.drawImage(it, logoX, logoY, logoSize, logoSize) }

                val titleW = tableWidth - 260f
                val titleX = if (rtl) pageWidth - margin - 12f - logoSize - 12f - titleW else margin + 12f + logoSize + 12f
                val orgName = if (rtl) "سنتر ون التعليمي" else "Center One Educational Center"
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    orgName,
                    titleX,
                    bannerBottom + bannerHeight - 9f,
                    titleW,
                    9f,
                    PrintPalette.GoldAccent,
                    true,
                    language,
                    CellAlign.START,
                )
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    documentData.title,
                    titleX,
                    bannerBottom + bannerHeight - 23f,
                    titleW,
                    14.5f,
                    Color.WHITE,
                    true,
                    language,
                    CellAlign.START,
                )

                val metaW = 195f
                val metaX = if (rtl) margin + 12f else pageWidth - margin - 12f - metaW
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    documentData.subtitle,
                    metaX,
                    bannerBottom + bannerHeight - 13f,
                    metaW,
                    10.5f,
                    Color.WHITE,
                    true,
                    language,
                    CellAlign.END,
                )
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    documentData.generatedDate,
                    metaX,
                    bannerBottom + bannerHeight - 31f,
                    metaW,
                    8.5f,
                    PrintPalette.BannerSubInk,
                    false,
                    language,
                    CellAlign.END,
                )

                // Table Header Row (#1B365D Navy, Bold White 11.5pt)
                val tableTop = bannerBottom - 9f
                val periodX = if (rtl) margin + dayWidth * 7f else margin
                val daysStartX = if (rtl) margin else margin + periodWidth
                var y = tableTop

                PrintReportEngine.drawBox(
                    stream,
                    periodX,
                    y - tableHeaderHeight,
                    periodWidth,
                    tableHeaderHeight,
                    PrintPalette.NavyHeader,
                    PrintPalette.NavyHeaderBorder,
                    0.6f,
                )
                PrintReportEngine.drawWrappedText(
                    document,
                    stream,
                    documentData.timeHeader,
                    periodX + 6f,
                    y - 7f,
                    periodWidth - 12f,
                    11.5f,
                    Color.WHITE,
                    true,
                    language,
                    CellAlign.CENTER,
                )
                documentData.dayHeaders.forEachIndexed { dayIndex, day ->
                    val x = daysStartX + dayWidth * dayIndex
                    PrintReportEngine.drawBox(
                        stream,
                        x,
                        y - tableHeaderHeight,
                        dayWidth,
                        tableHeaderHeight,
                        PrintPalette.NavyHeader,
                        PrintPalette.NavyHeaderBorder,
                        0.6f,
                    )
                    PrintReportEngine.drawWrappedText(
                        document,
                        stream,
                        day,
                        x + 6f,
                        y - 7f,
                        dayWidth - 12f,
                        11.5f,
                        Color.WHITE,
                        true,
                        language,
                        CellAlign.CENTER,
                    )
                }
                y -= tableHeaderHeight

                val subjectSize = 11f * scale
                val teacherSize = 10f * scale
                val badgeSize = 8.5f * scale
                val periodTitleSize = 11f * scale
                val periodTimeSize = 10f * scale
                val cellPadX = 6.5f * scale
                val cellPadY = 6f * scale

                documentData.periods.forEachIndexed { index, period ->
                    val rowHeight = heights[index]
                    val rowBottom = y - rowHeight
                    val rowColor = if (index % 2 == 0) Color.WHITE else PrintPalette.AltRowBg

                    // Period / Time column
                    PrintReportEngine.drawBox(
                        stream,
                        periodX,
                        rowBottom,
                        periodWidth,
                        rowHeight,
                        PrintPalette.PeriodBg,
                        PrintPalette.Border,
                        0.55f,
                    )
                    val periodCursor =
                        PrintReportEngine.drawWrappedText(
                            document,
                            stream,
                            period.periodLabel,
                            periodX + 5f * scale,
                            y - cellPadY,
                            periodWidth - 10f * scale,
                            periodTitleSize,
                            PrintPalette.NavyHeader,
                            true,
                            language,
                            CellAlign.CENTER,
                        )
                    PrintReportEngine.drawWrappedText(
                        document,
                        stream,
                        period.timeRange,
                        periodX + 5f * scale,
                        periodCursor - 2f * scale,
                        periodWidth - 10f * scale,
                        periodTimeSize,
                        PrintPalette.NavyInk,
                        false,
                        language,
                        CellAlign.CENTER,
                    )

                    // 7 Weekday columns
                    period.dayLessons.forEachIndexed { dayIndex, lessons ->
                        val x = daysStartX + dayWidth * dayIndex
                        PrintReportEngine.drawBox(stream, x, rowBottom, dayWidth, rowHeight, rowColor, PrintPalette.Border, 0.55f)
                        var textTop = y - cellPadY
                        lessons.forEachIndexed { lessonIndex, lesson ->
                            if (lessonIndex > 0) {
                                val dividerY = textTop - 1.5f * scale
                                stream.setStrokingColor(PrintPalette.Border)
                                stream.setLineWidth(0.4f)
                                stream.moveTo(x + cellPadX, dividerY)
                                stream.lineTo(x + dayWidth - cellPadX, dividerY)
                                stream.stroke()
                                textTop -= 5f * scale
                            }
                            textTop =
                                PrintReportEngine.drawWrappedText(
                                    document,
                                    stream,
                                    lesson.subject,
                                    x + cellPadX,
                                    textTop,
                                    dayWidth - cellPadX * 2,
                                    subjectSize,
                                    PrintPalette.NavyInk,
                                    true,
                                    language,
                                    CellAlign.START,
                                    lineHeightFactor = 1.24f,
                                )
                            textTop =
                                PrintReportEngine.drawWrappedText(
                                    document,
                                    stream,
                                    lesson.teacher,
                                    x + cellPadX,
                                    textTop - 1f * scale,
                                    dayWidth - cellPadX * 2,
                                    teacherSize,
                                    PrintPalette.MutedInk,
                                    false,
                                    language,
                                    CellAlign.START,
                                    lineHeightFactor = 1.24f,
                                )
                            lesson.trackLabel?.let { track ->
                                val (bg, ink, border) = trackBadgeColors(track)
                                textTop =
                                    PrintReportEngine.drawPillBadge(
                                        document,
                                        stream,
                                        track,
                                        x + cellPadX,
                                        textTop - 2f * scale,
                                        dayWidth - cellPadX * 2,
                                        badgeSize,
                                        bg,
                                        ink,
                                        border,
                                        language,
                                        CellAlign.START,
                                    ) - 2f * scale
                            }
                        }
                    }
                    y = rowBottom
                }

                // Formal Footer
                val footerY = 22f
                stream.setStrokingColor(PrintPalette.Border)
                stream.setLineWidth(0.55f)
                stream.moveTo(margin, footerY + 4f)
                stream.lineTo(pageWidth - margin, footerY + 4f)
                stream.stroke()
                val footerTitle =
                    if (rtl) "سنتر ون التعليمي · جدول الحصص الأسبوعي" else "Center One Educational Center · Weekly Timetable"
                val pageNum = if (rtl) "صفحة 1 من 1" else "Page 1 of 1"
                val startX = if (rtl) pageWidth - margin - 400f else margin
                val endX = if (rtl) margin else pageWidth - margin - 140f
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    footerTitle,
                    startX,
                    footerY - 2f,
                    400f,
                    8.5f,
                    PrintPalette.LightInk,
                    false,
                    language,
                    CellAlign.START,
                )
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    pageNum,
                    endX,
                    footerY - 2f,
                    140f,
                    8.5f,
                    PrintPalette.MutedInk,
                    true,
                    language,
                    CellAlign.END,
                )
            }
            return ByteArrayOutputStream().use { output ->
                document.save(output)
                output.toByteArray()
            }
        }
    }

    internal fun calculateTimetableLayout(
        documentData: TimetablePdfDocument,
        language: AppLanguage =
            if (documentData.title.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.ARABIC }) {
                AppLanguage.Arabic
            } else {
                AppLanguage.English
            },
    ): TimetablePdfLayout {
        val pageWidth = PDRectangle.A4.height
        val pageHeight = PDRectangle.A4.width
        val margin = TIMETABLE_MARGIN
        val tableWidth = pageWidth - margin * 2
        val periodWidth = TIMETABLE_PERIOD_WIDTH
        val dayWidth = (tableWidth - periodWidth) / 7f
        val tableTop = pageHeight - 16f - 52f - 9f
        val tableBottom = 30f
        val availableHeight = tableTop - tableBottom

        fun rowHeights(scale: Float): List<Float> {
            val subjectSize = 11f * scale
            val teacherSize = 10f * scale
            val badgeSize = 8.5f * scale
            val periodTitleSize = 11f * scale
            val periodTimeSize = 10f * scale
            val cellPadX = 6.5f * scale
            val cellPadY = 6f * scale

            return documentData.periods.map { period ->
                val maxCellHeight =
                    period.dayLessons.maxOfOrNull { lessons ->
                        if (lessons.isEmpty()) {
                            28f * scale
                        } else {
                            var height = cellPadY * 2
                            lessons.forEachIndexed { index, lesson ->
                                if (index > 0) height += 6.5f * scale
                                val subjectLines =
                                    PrintReportEngine
                                        .wrappedLines(
                                            lesson.subject,
                                            subjectSize,
                                            dayWidth - cellPadX * 2,
                                            language,
                                            bold = true,
                                        ).size
                                val teacherLines =
                                    PrintReportEngine
                                        .wrappedLines(
                                            lesson.teacher,
                                            teacherSize,
                                            dayWidth - cellPadX * 2,
                                            language,
                                            bold = false,
                                        ).size
                                height += subjectLines * (subjectSize * 1.24f)
                                height += 1f * scale + teacherLines * (teacherSize * 1.24f)
                                lesson.trackLabel?.let {
                                    height += 2f * scale + (badgeSize + 7f * scale)
                                }
                            }
                            height
                        }
                    } ?: (28f * scale)
                val pLines =
                    PrintReportEngine.wrappedLines(period.periodLabel, periodTitleSize, periodWidth - 10f * scale, language, true).size
                val tLines =
                    PrintReportEngine.wrappedLines(period.timeRange, periodTimeSize, periodWidth - 10f * scale, language, false).size
                val periodHeight = pLines * (periodTitleSize * 1.3f) + tLines * (periodTimeSize * 1.3f) + cellPadY * 2 + 4f * scale
                maxOf(32f * scale, maxCellHeight, periodHeight)
            }
        }

        var scale = 1f
        var heights = rowHeights(scale)
        while (TIMETABLE_HEADER_HEIGHT + heights.sum() > availableHeight && scale > 0.2f) {
            scale -= 0.02f
            heights = rowHeights(scale)
        }
        return TimetablePdfLayout(scale, heights, availableHeight)
    }

    fun renderLessonRoster(
        data: LessonRosterPdfDocument,
        language: AppLanguage,
    ): ByteArray {
        val arabic = language == AppLanguage.Arabic
        val title = if (arabic) "كشف طلاب الدرس" else "Lesson Roster"
        val grade = GradeLabelResolver.resolve(data.gradeIdOrLabel, language)
        val writer =
            FormalPortraitReportWriter(
                title = title,
                subtitle = "${data.lessonName} · $grade",
                periodOrRef = "${data.students.size} / ${data.maxCapacity}",
                generatedDateLabel =
                    if (arabic) "تاريخ الإنشاء: ${data.generatedDate}" else "Generated: ${data.generatedDate}",
                language = language,
            )

        writer.drawMetadataBox(
            listOf(
                (if (arabic) "المادة / الدرس" else "Lesson / Subject") to data.lessonName,
                (if (arabic) "المدرس" else "Teacher") to
                    "${data.teacherName} (${PersonCodeFormatter.format("TR", data.teacherCode)})",
                (if (arabic) "الصف الدراسي" else "Grade") to grade,
                (if (arabic) "النظام / المسار" else "Track / Type") to data.lessonTypeLabel,
                (if (arabic) "المواعيد" else "Schedule") to data.scheduleText.ifBlank { "—" },
                (if (arabic) "القاعة" else "Room") to data.roomLabel.ifBlank { "—" },
            ),
            columns = 2,
        )

        writer.drawKpiRow(
            listOf(
                KpiCardSpec(
                    label = if (arabic) "الطلاب المسجلون" else "Enrolled Students",
                    value = data.students.size.toString(),
                    accent = PrintPalette.NavyHeader,
                ),
                KpiCardSpec(
                    label = if (arabic) "السعة القصوى" else "Max Capacity",
                    value = data.maxCapacity.toString(),
                    accent = PrintPalette.GoldAccent,
                ),
                KpiCardSpec(
                    label = if (arabic) "المقاعد المتاحة" else "Available Seats",
                    value = (data.maxCapacity - data.students.size).coerceAtLeast(0).toString(),
                    accent = PrintPalette.SuccessInk,
                    valueColor = PrintPalette.SuccessInk,
                ),
            ),
        )

        writer.drawSectionHeader(
            if (arabic) "قائمة الطلاب المسجلين" else "Enrolled Students Roster",
            badge = data.students.size.toString(),
        )

        val columns =
            listOf(
                TableColumnSpec("#", 0.45f, CellAlign.CENTER),
                TableColumnSpec(if (arabic) "الكود" else "ID", 1.15f, CellAlign.START),
                TableColumnSpec(if (arabic) "اسم الطالب" else "Student Name", 2.3f, CellAlign.START),
                TableColumnSpec(if (arabic) "المسار" else "Track", 1.0f, CellAlign.CENTER),
                TableColumnSpec(if (arabic) "هاتف ولي الأمر" else "Parent Phone", 1.45f, CellAlign.START),
                TableColumnSpec(if (arabic) "الحضور" else "Attendance", 0.9f, CellAlign.CENTER),
                TableColumnSpec(if (arabic) "ملاحظات" else "Notes", 1.15f, CellAlign.START),
            )
        val rows =
            data.students.mapIndexed { index, student ->
                listOf(
                    TableCellSpec((index + 1).toString(), bold = true, color = PrintPalette.MutedInk),
                    TableCellSpec(PersonCodeFormatter.format("ST", student.code), bold = true, color = PrintPalette.NavyHeader),
                    TableCellSpec(student.name, bold = true),
                    TableCellSpec(student.trackLabel, color = PrintPalette.MutedInk),
                    TableCellSpec(student.parentPhone.ifBlank { "—" }),
                    TableCellSpec("☐"),
                    TableCellSpec(""),
                )
            }
        writer.drawTable(
            columns,
            rows,
            emptyMessage = if (arabic) "لا يوجد طلاب مسجلون في هذا الدرس حالياً." else "No students are currently enrolled in this lesson.",
        )
        return writer.finish()
    }

    fun renderStudentAttendance(
        data: StudentAttendancePdfDocument,
        language: AppLanguage,
    ): ByteArray {
        val arabic = language == AppLanguage.Arabic
        val title = if (arabic) "تقرير حضور الطالب الشهري" else "Student Monthly Attendance Report"
        val grade = GradeLabelResolver.resolve(data.gradeIdOrLabel, language)
        val monthLabel = PrintReportEngine.localizedMonthYear(data.month, language)
        val studentCode = PersonCodeFormatter.format("ST", data.studentCode)

        val writer =
            FormalPortraitReportWriter(
                title = title,
                subtitle = "${data.studentName} · $studentCode",
                periodOrRef = monthLabel,
                generatedDateLabel =
                    if (arabic) "تاريخ الإنشاء: ${data.generatedDate}" else "Generated: ${data.generatedDate}",
                language = language,
            )

        writer.drawMetadataBox(
            listOf(
                (if (arabic) "اسم الطالب" else "Student Name") to data.studentName,
                (if (arabic) "كود الطالب" else "Student ID") to studentCode,
                (if (arabic) "الصف الدراسي" else "Grade") to grade,
                (if (arabic) "النظام الدراسي" else "System") to data.systemLabel.ifBlank { "—" },
                (if (arabic) "هاتف ولي الأمر" else "Parent Phone") to data.parentPhone.ifBlank { "—" },
                (if (arabic) "شهر التقرير" else "Report Month") to monthLabel,
            ),
            columns = 3,
        )

        writer.drawKpiRow(
            listOf(
                KpiCardSpec(
                    label = if (arabic) "الجلسات المجدولة" else "Scheduled Sessions",
                    value = data.scheduledSessions.toString(),
                    accent = PrintPalette.NavyHeader,
                ),
                KpiCardSpec(
                    label = if (arabic) "مرات الحضور" else "Attended",
                    value = data.attendedCount.toString(),
                    accent = PrintPalette.SuccessInk,
                    valueColor = PrintPalette.SuccessInk,
                ),
                KpiCardSpec(
                    label = if (arabic) "مرات الغياب" else "Missed",
                    value = data.missedCount.toString(),
                    accent = PrintPalette.DangerInk,
                    valueColor = PrintPalette.DangerInk,
                ),
                KpiCardSpec(
                    label = if (arabic) "حصص تعويضية" else "Make-up Sessions",
                    value = data.makeupSessions.toString(),
                    accent = PrintPalette.GoldAccent,
                    sublabel =
                        if (arabic) "تواريخ معوضة: ${data.rescheduledDates}" else "Rescheduled: ${data.rescheduledDates}",
                ),
            ),
        )

        writer.drawSectionHeader(
            if (arabic) "سجل حضور الحصص التفصيلي" else "Detailed Lesson Attendance Log",
            badge = data.rows.size.toString(),
        )

        val columns =
            listOf(
                TableColumnSpec("#", 0.45f, CellAlign.CENTER),
                TableColumnSpec(if (arabic) "التاريخ" else "Date", 1.25f, CellAlign.START),
                TableColumnSpec(if (arabic) "الدرس" else "Lesson", 2.2f, CellAlign.START),
                TableColumnSpec(if (arabic) "النوع" else "Session Type", 1.25f, CellAlign.CENTER),
                TableColumnSpec(if (arabic) "الحالة" else "Status", 1.15f, CellAlign.CENTER),
                TableColumnSpec(if (arabic) "الحضور" else "Check-in", 0.9f, CellAlign.CENTER),
                TableColumnSpec(if (arabic) "الانصراف" else "Check-out", 0.9f, CellAlign.CENTER),
            )
        val rows =
            data.rows.mapIndexed { index, row ->
                val statusLabel =
                    if (row.attended) {
                        if (arabic) "حضر" else "Attended"
                    } else {
                        if (arabic) "غاب" else "Missed"
                    }
                listOf(
                    TableCellSpec((index + 1).toString(), bold = true, color = PrintPalette.MutedInk),
                    TableCellSpec(row.date.toString(), bold = true),
                    TableCellSpec(row.lessonName, bold = true),
                    TableCellSpec(row.sessionTypeLabel, color = PrintPalette.MutedInk),
                    TableCellSpec(
                        text = statusLabel,
                        bold = true,
                        color = if (row.attended) PrintPalette.SuccessInk else PrintPalette.DangerInk,
                        badgeBg = if (row.attended) PrintPalette.SuccessTint else PrintPalette.DangerTint,
                        badgeBorder = if (row.attended) PrintPalette.SuccessInk else PrintPalette.DangerInk,
                    ),
                    TableCellSpec(row.checkIn),
                    TableCellSpec(row.checkOut),
                )
            }
        writer.drawTable(
            columns,
            rows,
            emptyMessage = if (arabic) "لا توجد سجلات حضور مسجلة لهذا الشهر." else "No attendance records found for this month.",
        )
        return writer.finish()
    }

    fun renderTeacherStatement(
        data: TeacherStatementPdfDocument,
        language: AppLanguage,
    ): ByteArray {
        val arabic = language == AppLanguage.Arabic
        val title = if (arabic) "كشف حساب المدرس" else "Teacher Payout Statement"
        val teacherCode = PersonCodeFormatter.format("TR", data.teacherCode)
        val monthLabel = PrintReportEngine.localizedMonthYear(data.month, language)
        val salaryFormatted =
            data.monthlySalaryMinor?.let { CurrencyFormatter.formatMinor(it, language) }
                ?: if (arabic) "غير محدد" else "Pending"

        val writer =
            FormalPortraitReportWriter(
                title = title,
                subtitle = "${data.teacherName} · $teacherCode",
                periodOrRef = monthLabel,
                generatedDateLabel =
                    if (arabic) "تاريخ الإنشاء: ${data.generatedDate}" else "Generated: ${data.generatedDate}",
                language = language,
            )

        val metaItems =
            buildList {
                add((if (arabic) "اسم المدرس" else "Teacher Name") to data.teacherName)
                add((if (arabic) "كود المدرس" else "Teacher ID") to teacherCode)
                add((if (arabic) "المادة" else "Subject") to data.subject)
                add((if (arabic) "رقم الهاتف" else "Phone") to data.phone.ifBlank { "—" })
                data.payoutMethod?.takeIf { it.isNotBlank() }?.let {
                    add((if (arabic) "طريقة الصرف" else "Payout Method") to it)
                }
                data.payoutAccount?.takeIf { it.isNotBlank() }?.let {
                    add((if (arabic) "حساب الصرف" else "Payout Account") to it)
                }
            }
        writer.drawMetadataBox(metaItems, columns = 2)

        writer.drawKpiRow(
            listOf(
                KpiCardSpec(
                    label = if (arabic) "المرتب الشهري المستحق" else "Monthly Salary Due",
                    value = salaryFormatted,
                    accent = PrintPalette.NavyHeader,
                    sublabel =
                        if (data.salaryPaid) {
                            if (arabic) "الحالة: تم الصرف" else "Status: Paid"
                        } else {
                            if (arabic) "الحالة: مستحق الصرف" else "Status: Pending Payout"
                        },
                ),
                KpiCardSpec(
                    label = if (arabic) "الدروس المسندة" else "Assigned Lessons",
                    value = data.assignedLessonCount.toString(),
                    accent = PrintPalette.GoldAccent,
                ),
                KpiCardSpec(
                    label = if (arabic) "توزيع الطلاب" else "Students by Track",
                    value = (data.arabicStudentCount + data.languagesStudentCount + data.privateStudentCount).toString(),
                    accent = PrintPalette.SuccessInk,
                    sublabel =
                        if (arabic) {
                            "عربي ${data.arabicStudentCount} · لغات ${data.languagesStudentCount} · برايفت ${data.privateStudentCount}"
                        } else {
                            "Ar ${data.arabicStudentCount} · Lang ${data.languagesStudentCount} · Pvt ${data.privateStudentCount}"
                        },
                ),
            ),
        )

        writer.drawSectionHeader(
            if (arabic) "جدول الدروس المسندة" else "Assigned Lessons & Schedule",
            badge = data.groups.size.toString(),
        )
        writer.drawTable(
            columns =
                listOf(
                    TableColumnSpec("#", 0.5f, CellAlign.CENTER),
                    TableColumnSpec(if (arabic) "المجموعة / الدرس" else "Lesson / Group", 2.4f, CellAlign.START),
                    TableColumnSpec(if (arabic) "المواعيد" else "Schedule", 3.1f, CellAlign.START),
                ),
            rows =
                data.groups.mapIndexed { idx, group ->
                    listOf(
                        TableCellSpec((idx + 1).toString(), bold = true, color = PrintPalette.MutedInk),
                        TableCellSpec(group.groupName, bold = true),
                        TableCellSpec(group.schedule.ifBlank { "—" }),
                    )
                },
            emptyMessage = if (arabic) "لا توجد دروس مسندة حالياً." else "No assigned lessons.",
        )

        writer.drawSectionHeader(
            if (arabic) "سجل صرف المرتبات" else "Salary Payout History",
            badge = data.payouts.size.toString(),
        )
        writer.drawTable(
            columns =
                listOf(
                    TableColumnSpec("#", 0.5f, CellAlign.CENTER),
                    TableColumnSpec(if (arabic) "تاريخ الصرف" else "Payout Date", 1.5f, CellAlign.START),
                    TableColumnSpec(if (arabic) "المبلغ المصروف" else "Amount Paid", 1.8f, CellAlign.END),
                    TableColumnSpec(if (arabic) "ملاحظات" else "Notes", 2.2f, CellAlign.START),
                ),
            rows =
                data.payouts.mapIndexed { idx, payout ->
                    listOf(
                        TableCellSpec((idx + 1).toString(), bold = true, color = PrintPalette.MutedInk),
                        TableCellSpec(payout.date, bold = true),
                        TableCellSpec(
                            CurrencyFormatter.formatMinor(payout.amountMinor, language),
                            bold = true,
                            color = PrintPalette.SuccessInk,
                        ),
                        TableCellSpec(payout.notes.ifBlank { "—" }),
                    )
                },
            emptyMessage = if (arabic) "لا توجد عمليات صرف مسجلة." else "No salary payouts recorded yet.",
        )

        if (data.unpaidStudents.isNotEmpty()) {
            writer.drawSectionHeader(
                if (arabic) "عجز التحصيل (للمتابعة فقط)" else "Collection Deficit (Staff Follow-up Only)",
                badge = data.unpaidStudents.size.toString(),
            )
            writer.drawTable(
                columns =
                    listOf(
                        TableColumnSpec("#", 0.5f, CellAlign.CENTER),
                        TableColumnSpec(if (arabic) "كود الطالب" else "Student ID", 1.3f, CellAlign.START),
                        TableColumnSpec(if (arabic) "اسم الطالب" else "Student Name", 2.7f, CellAlign.START),
                        TableColumnSpec(if (arabic) "المبلغ المتأخر" else "Unpaid Amount", 1.5f, CellAlign.END),
                    ),
                rows =
                    data.unpaidStudents.mapIndexed { idx, unpaid ->
                        listOf(
                            TableCellSpec((idx + 1).toString(), bold = true, color = PrintPalette.MutedInk),
                            TableCellSpec(
                                PersonCodeFormatter.format("ST", unpaid.studentCode),
                                bold = true,
                                color = PrintPalette.NavyHeader,
                            ),
                            TableCellSpec(unpaid.studentName),
                            TableCellSpec(
                                CurrencyFormatter.formatMinor(unpaid.amountMinor, language),
                                bold = true,
                                color = PrintPalette.DangerInk,
                            ),
                        )
                    },
                emptyMessage = "",
            )
            writer.drawNoteBox(
                if (arabic) "سياسة صرف المرتب" else "Salary Policy",
                if (arabic) {
                    "يُصرف المرتب الشهري للمدرس كاملاً وفق الاشتراكات المسجلة ولا يُخصم منه تأخر سداد الطلاب."
                } else {
                    "The teacher's full monthly salary is paid regardless of student payment delays."
                },
            )
        }
        return writer.finish()
    }

    fun renderPaymentReceipt(
        data: PaymentReceiptPdfDocument,
        language: AppLanguage,
    ): ByteArray {
        val arabic = language == AppLanguage.Arabic
        val title = if (arabic) "إيصال سداد طالب" else "Student Payment Receipt"
        val receiptCode = PersonCodeFormatter.format("RCP", data.receiptId)
        val studentCode = PersonCodeFormatter.format("ST", data.studentCode)
        val grade = GradeLabelResolver.resolve(data.gradeIdOrLabel, language)
        val billingMonthLabel =
            data.billingMonth?.let { PrintReportEngine.localizedMonthYear(it, language) }
                ?: if (arabic) "دفعة عامة" else "General"
        val amountText = CurrencyFormatter.formatMinor(data.amountMinor, language)

        val writer =
            FormalPortraitReportWriter(
                title = title,
                subtitle = "$receiptCode · ${data.date} ${data.time}",
                periodOrRef = receiptCode,
                generatedDateLabel =
                    if (arabic) "تاريخ الإصدار: ${data.generatedDate}" else "Issued: ${data.generatedDate}",
                language = language,
            )

        writer.drawMetadataBox(
            listOf(
                (if (arabic) "رقم الإيصال" else "Receipt No.") to receiptCode,
                (if (arabic) "حالة الإيصال" else "Status") to
                    if (data.isVoided) {
                        if (arabic) "ملغاة" else "Voided"
                    } else {
                        if (arabic) "مؤكد / مدفوع" else "Confirmed / Paid"
                    },
                (if (arabic) "اسم الطالب" else "Student Name") to data.studentName,
                (if (arabic) "كود الطالب" else "Student ID") to studentCode,
                (if (arabic) "الصف الدراسي" else "Grade") to grade,
                (if (arabic) "التاريخ والوقت" else "Date & Time") to "${data.date} · ${data.time}",
            ),
            columns = 2,
        )

        writer.drawSectionHeader(if (arabic) "تفاصيل الدفعة" else "Payment Details")
        writer.drawTable(
            columns =
                listOf(
                    TableColumnSpec(if (arabic) "البيان / الدرس" else "Lesson / Description", 2.5f, CellAlign.START),
                    TableColumnSpec(if (arabic) "المدرس" else "Teacher", 1.5f, CellAlign.START),
                    TableColumnSpec(if (arabic) "شهر الاشتراك" else "Billing Month", 1.25f, CellAlign.CENTER),
                    TableColumnSpec(if (arabic) "الحالة" else "Status", 1.0f, CellAlign.CENTER),
                    TableColumnSpec(if (arabic) "المبلغ" else "Amount", 1.35f, CellAlign.END),
                ),
            rows =
                listOf(
                    listOf(
                        TableCellSpec(data.lessonName, bold = true),
                        TableCellSpec(data.teacherName.ifBlank { "—" }),
                        TableCellSpec(billingMonthLabel),
                        TableCellSpec(
                            text =
                                if (data.isVoided) {
                                    if (arabic) "ملغاة" else "Voided"
                                } else {
                                    if (arabic) "مدفوع" else "Paid"
                                },
                            bold = true,
                            color = if (data.isVoided) PrintPalette.DangerInk else PrintPalette.SuccessInk,
                            badgeBg = if (data.isVoided) PrintPalette.DangerTint else PrintPalette.SuccessTint,
                            badgeBorder = if (data.isVoided) PrintPalette.DangerInk else PrintPalette.SuccessInk,
                        ),
                        TableCellSpec(amountText, bold = true, color = PrintPalette.NavyInk),
                    ),
                ),
            emptyMessage = "",
        )

        writer.drawHighlightBanner(
            label =
                if (data.isVoided) {
                    if (arabic) "إجمالي المبلغ (إيصال ملغى)" else "Total Amount (Voided Receipt)"
                } else {
                    if (arabic) "إجمالي المبلغ المستلم" else "Total Amount Received"
                },
            value = amountText,
            bgColor = if (data.isVoided) PrintPalette.DangerTint else PrintPalette.SuccessTint,
            borderColor = if (data.isVoided) PrintPalette.DangerInk else PrintPalette.SuccessInk,
            inkColor = if (data.isVoided) PrintPalette.DangerInk else PrintPalette.SuccessInk,
        )

        if (data.isVoided && data.voidReason.isNotBlank()) {
            writer.drawNoteBox(
                if (arabic) "سبب الإلغاء" else "Void Reason",
                data.voidReason,
            )
        } else {
            writer.drawNoteBox(
                if (arabic) "اعتماد الخزنة" else "Treasury Verification",
                if (arabic) {
                    "تم استلام المبلغ الموضح أعلاه وقيده في خزنة سنتر ون. هذا الإيصال معتمد إلكترونياً."
                } else {
                    "The amount above has been received and recorded in the Center One treasury."
                },
            )
        }
        return writer.finish()
    }

    /** Fallback formal renderer for any generic contextual document. */
    fun render(
        title: String,
        lines: List<String>,
        language: AppLanguage,
    ): ByteArray {
        require(title.isNotBlank())
        val arabic = language == AppLanguage.Arabic
        val writer =
            FormalPortraitReportWriter(
                title = title,
                subtitle = if (arabic) "مستند رسمي" else "Official Document",
                periodOrRef = "Center One",
                generatedDateLabel = "",
                language = language,
            )
        val columns =
            listOf(
                TableColumnSpec("#", 0.5f, CellAlign.CENTER),
                TableColumnSpec(if (arabic) "البيان" else "Details", 5.5f, CellAlign.START),
            )
        val rows =
            lines.filter { it.isNotBlank() }.mapIndexed { idx, line ->
                listOf(
                    TableCellSpec((idx + 1).toString(), bold = true, color = PrintPalette.MutedInk),
                    TableCellSpec(line),
                )
            }
        writer.drawTable(columns, rows, if (arabic) "لا توجد بيانات" else "No details")
        return writer.finish()
    }

    private fun trackBadgeColors(trackLabel: String): Triple<Color, Color, Color> {
        val lower = trackLabel.lowercase()
        return when {
            "لغات" in trackLabel || "lang" in lower ->
                Triple(PrintPalette.IndigoTint, PrintPalette.IndigoInk, PrintPalette.IndigoInk)
            "مشترك" in trackLabel || "mix" in lower || "both" in lower ->
                Triple(PrintPalette.SuccessTint, PrintPalette.SuccessInk, PrintPalette.SuccessInk)
            "برايفت" in trackLabel || "priv" in lower ->
                Triple(PrintPalette.PrivateTint, PrintPalette.PrivateInk, PrintPalette.PrivateInk)
            else ->
                Triple(PrintPalette.GoldTint, PrintPalette.GoldInk, PrintPalette.GoldAccent)
        }
    }

    private companion object {
        const val TIMETABLE_MARGIN = 20f
        const val TIMETABLE_PERIOD_WIDTH = 108f
        const val TIMETABLE_HEADER_HEIGHT = 28f
    }
}
