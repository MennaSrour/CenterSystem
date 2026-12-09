package center.feature.reports

import kotlinx.datetime.LocalDate

data class LessonRosterStudentRow(
    val code: String,
    val name: String,
    val trackLabel: String,
    val parentPhone: String,
)

data class LessonRosterPdfDocument(
    val lessonName: String,
    val teacherName: String,
    val teacherCode: String,
    val gradeIdOrLabel: String,
    val lessonTypeLabel: String,
    val scheduleText: String,
    val roomLabel: String,
    val maxCapacity: Int,
    val generatedDate: LocalDate,
    val students: List<LessonRosterStudentRow>,
)

data class StudentAttendancePdfRow(
    val date: LocalDate,
    val lessonName: String,
    val sessionTypeLabel: String,
    val attended: Boolean,
    val checkIn: String,
    val checkOut: String,
)

data class StudentAttendancePdfDocument(
    val studentCode: String,
    val studentName: String,
    val gradeIdOrLabel: String,
    val systemLabel: String,
    val parentPhone: String,
    val month: LocalDate,
    val generatedDate: LocalDate,
    val scheduledSessions: Int,
    val makeupSessions: Int,
    val rescheduledDates: Int,
    val attendedCount: Int,
    val missedCount: Int,
    val rows: List<StudentAttendancePdfRow>,
)

data class TeacherStatementGroupRow(
    val groupName: String,
    val schedule: String,
)

data class TeacherStatementPayoutRow(
    val date: String,
    val amountMinor: Long,
    val notes: String,
)

data class TeacherStatementUnpaidRow(
    val studentCode: String,
    val studentName: String,
    val amountMinor: Long,
)

data class TeacherStatementPdfDocument(
    val teacherCode: String,
    val teacherName: String,
    val subject: String,
    val phone: String,
    val payoutMethod: String?,
    val payoutAccount: String?,
    val month: LocalDate,
    val generatedDate: LocalDate,
    val monthlySalaryMinor: Long?,
    val salaryPaid: Boolean,
    val assignedLessonCount: Int,
    val arabicStudentCount: Int,
    val languagesStudentCount: Int,
    val privateStudentCount: Int,
    val groups: List<TeacherStatementGroupRow>,
    val payouts: List<TeacherStatementPayoutRow>,
    val unpaidStudents: List<TeacherStatementUnpaidRow> = emptyList(),
)

data class PaymentReceiptPdfDocument(
    val receiptId: String,
    val studentCode: String,
    val studentName: String,
    val gradeIdOrLabel: String,
    val lessonName: String,
    val teacherName: String,
    val billingMonth: LocalDate?,
    val amountMinor: Long,
    val date: String,
    val time: String,
    val isVoided: Boolean,
    val voidReason: String,
    val generatedDate: LocalDate,
)
