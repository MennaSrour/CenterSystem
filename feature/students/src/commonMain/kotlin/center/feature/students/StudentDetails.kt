package center.feature.students

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import center.ui.components.AttendanceHistory
import center.ui.components.CenterOneDestructiveButton
import center.ui.components.CenterOneModal
import center.ui.components.CenterOneModalContent
import center.ui.components.CenterOneOutlinedButton
import center.ui.components.CenterOneTextButton
import center.ui.components.LocalStudentPortalDetails
import center.ui.localization.AppStringKey
import center.ui.localization.AppStrings
import center.ui.localization.LocalAppLanguage
import center.ui.localization.LocalizedText
import center.ui.text.isolateLtr

data class StudentDetailsState(
    val id: String,
    val name: String,
    val code: String,
    val studentPhone: String?,
    val parentPhone: String,
    val groups: List<LocalizedText>,
    val history: List<LocalizedText> = emptyList(),
    val grade: String = "",
    val enrolledLessons: List<StudentEnrolledLesson> = emptyList(),
    val financialSummary: List<LocalizedText> = emptyList(),
    val paymentHistory: List<LocalizedText> = emptyList(),
    val lessonAttendance: List<LocalizedText> = emptyList(),
    val canDeleteEnrollments: Boolean = false,
    val systemLabel: LocalizedText? = null,
    val guardianName: String? = null,
    val guardianPhone: String? = null,
    val secondaryPhone: String? = null,
    val schoolName: String? = null,
    val address: String? = null,
    val gender: LocalizedText? = null,
    val birthDate: String? = null,
    val discountPercent: String? = null,
    val notes: String? = null,
)

data class StudentEnrolledLesson(
    val id: String,
    val description: LocalizedText,
)

@Composable
internal fun StudentDetails(
    state: StudentDetailsState,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onEditEnrollment: (String) -> Unit,
    onRemoveEnrollment: (String) -> Unit,
    onExportAttendanceReport: () -> Unit = {},
    onPrintAttendanceReport: () -> Unit = {},
) {
    val language = LocalAppLanguage.current
    CenterOneModal(onClose) {
        CenterOneModalContent(
            title = state.name,
            subtitle = state.code.isolateLtr(),
            closeLabel = LocalizedText("إغلاق", "Close").resolve(language),
            onClose = onClose,
        ) {
            CenterOneTextButton(onClick = onEdit) {
                Text(LocalizedText("تعديل بيانات الطالب", "Edit student").resolve(language))
            }
            state.studentPhone?.let {
                Text(LocalizedText("هاتف الطالب", "Student phone").resolve(language) + " · " + it.isolateLtr())
            }
            Text(LocalizedText("هاتف ولي الأمر", "Parent phone").resolve(language) + " · " + state.parentPhone.isolateLtr())
            if (state.grade.isNotBlank()) Text(LocalizedText("الصف الدراسي", "Grade").resolve(language) + " · " + state.grade)
            state.systemLabel?.let {
                Text(LocalizedText("النظام الدراسي", "System").resolve(language) + " · " + it.resolve(language))
            }
            val extraRows =
                buildList {
                    state.guardianName?.takeIf { it.isNotBlank() }?.let {
                        add(LocalizedText("اسم ولي الأمر", "Guardian name").resolve(language) to it)
                    }
                    state.guardianPhone?.takeIf { it.isNotBlank() }?.let {
                        add(LocalizedText("هاتف ولي الأمر الإضافي", "Guardian phone").resolve(language) to it.isolateLtr())
                    }
                    state.secondaryPhone?.takeIf { it.isNotBlank() }?.let {
                        add(LocalizedText("هاتف بديل", "Secondary phone").resolve(language) to it.isolateLtr())
                    }
                    state.schoolName?.takeIf { it.isNotBlank() }?.let {
                        add(LocalizedText("المدرسة", "School").resolve(language) to it)
                    }
                    state.address?.takeIf { it.isNotBlank() }?.let {
                        add(LocalizedText("العنوان", "Address").resolve(language) to it)
                    }
                    state.gender?.let {
                        add(LocalizedText("النوع", "Gender").resolve(language) to it.resolve(language))
                    }
                    state.birthDate?.takeIf { it.isNotBlank() }?.let {
                        add(LocalizedText("تاريخ الميلاد", "Birth date").resolve(language) to it.isolateLtr())
                    }
                    state.discountPercent?.takeIf { it.isNotBlank() }?.let {
                        add(LocalizedText("نسبة الخصم", "Discount %").resolve(language) to "$it%".isolateLtr())
                    }
                    state.notes?.takeIf { it.isNotBlank() }?.let {
                        add(LocalizedText("ملاحظات", "Notes").resolve(language) to it)
                    }
                }
            if (extraRows.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            LocalizedText("بيانات إضافية", "Additional Details").resolve(language),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        extraRows.forEach { (label, value) ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    label,
                                    Modifier.weight(0.42f),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    value,
                                    Modifier.weight(0.58f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
            Text(
                LocalizedText("جدول الدروس النشطة", "Active lesson schedule").resolve(language),
                style = MaterialTheme.typography.titleSmall,
            )
            if (state.groups.isEmpty()) Text(LocalizedText("لا توجد دروس نشطة", "No active lessons").resolve(language))
            state.groups.forEach { Text(it.resolve(language)) }
            Text(LocalizedText("الدروس المسجل بها", "Enrolled lessons").resolve(language), style = MaterialTheme.typography.titleSmall)
            if (state.enrolledLessons.isEmpty()) Text(LocalizedText("لا توجد دروس مسجلة", "No enrolled lessons").resolve(language))
            state.enrolledLessons.forEach { lesson ->
                Text(lesson.description.resolve(language))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CenterOneTextButton(onClick = { onEditEnrollment(lesson.id) }) {
                        Text(LocalizedText("تعديل السعر", "Edit price").resolve(language))
                    }
                    if (state.canDeleteEnrollments) {
                        CenterOneDestructiveButton(onClick = { onRemoveEnrollment(lesson.id) }) {
                            Text(LocalizedText("إزالة من الدرس", "Remove from lesson").resolve(language))
                        }
                    }
                }
            }
            Text(LocalizedText("الملخص المالي", "Financial summary").resolve(language), style = MaterialTheme.typography.titleSmall)
            state.financialSummary.forEach { Text(it.resolve(language)) }
            if (state.paymentHistory.isNotEmpty()) {
                Text(LocalizedText("سجل المدفوعات", "Payment history").resolve(language), style = MaterialTheme.typography.titleSmall)
                state.paymentHistory.forEach { Text(it.resolve(language)) }
            }
            if (state.lessonAttendance.isNotEmpty()) {
                Text(
                    LocalizedText("حضور الدروس وغيابها", "Lesson attendance").resolve(language),
                    style = MaterialTheme.typography.titleSmall,
                )
                state.lessonAttendance.forEach { Text(it.resolve(language)) }
            }
            LocalStudentPortalDetails.current(state.id, state.parentPhone)
            AttendanceHistory(state.history)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CenterOneOutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = onExportAttendanceReport,
                ) { Text(AppStrings.get(AppStringKey.ExportPdf, language)) }
                CenterOneOutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = onPrintAttendanceReport,
                ) { Text(LocalizedText("طباعة تقرير الحضور", "Print attendance report").resolve(language)) }
            }
        }
    }
}
