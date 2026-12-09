package center.feature.teachers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import center.ui.components.AttendanceHistory
import center.ui.components.CenterOneDestructiveButton
import center.ui.components.CenterOneGradientCard
import center.ui.components.CenterOneModalContent
import center.ui.components.CenterOneOutlinedButton
import center.ui.components.CenterOnePrimaryButton
import center.ui.components.CenterOneTextField
import center.ui.components.LocalTeacherPortalDetails
import center.ui.components.StatusBadge
import center.ui.components.StatusTone
import center.ui.localization.AppStringKey
import center.ui.localization.AppStrings
import center.ui.localization.LocalAppLanguage
import center.ui.localization.LocalizedText
import center.ui.text.isolateLtr
import center.ui.theme.CenterOneBrushes
import center.ui.theme.GoldLight
import center.ui.theme.Navy
import center.ui.theme.PendingContainer
import center.ui.theme.PendingOutline

@Composable
internal fun TeacherDetails(
    teacher: Teacher,
    onEvent: (TeachersEvent) -> Unit,
    paying: Boolean = false,
    history: List<LocalizedText> = emptyList(),
    canDelete: Boolean = true,
) {
    val language = LocalAppLanguage.current
    CenterOneModalContent(
        title = teacher.name.resolve(language),
        subtitle = "${teacherString(TeacherText.Details)} · ${teacher.id.isolateLtr()}",
        closeLabel = teacherString(TeacherText.Close),
        onClose = { onEvent(TeachersEvent.CloseModal) },
        modifier = Modifier.padding(16.dp),
        maxWidth = 640.dp,
    ) {
        Text(teacher.subject.resolve(language), style = MaterialTheme.typography.titleMedium)
        Column {
            Text(teacherString(TeacherText.Phone), style = MaterialTheme.typography.labelMedium)
            Text(
                teacher.phone.ifBlank { "—" },
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
            )
        }
        val extraDetails =
            buildList {
                teacher.whatsappPhone?.takeIf { it.isNotBlank() }?.let {
                    add(LocalizedText("واتساب", "WhatsApp").resolve(language) to it.isolateLtr())
                }
                teacher.nationalId?.takeIf { it.isNotBlank() }?.let {
                    add(LocalizedText("الرقم القومي", "National ID").resolve(language) to it.isolateLtr())
                }
                teacher.qualification?.takeIf { it.isNotBlank() }?.let {
                    add(LocalizedText("المؤهل العلمي", "Qualification").resolve(language) to it)
                }
                teacher.specialization?.takeIf { it.isNotBlank() }?.let {
                    add(LocalizedText("التخصص", "Specialization").resolve(language) to it)
                }
                teacher.workplace?.takeIf { it.isNotBlank() }?.let {
                    add(LocalizedText("جهة العمل", "Workplace").resolve(language) to it)
                }
                teacher.payoutMethod?.takeIf { it.isNotBlank() }?.let {
                    add(LocalizedText("طريقة الصرف", "Payout method").resolve(language) to it)
                }
                teacher.payoutAccount?.takeIf { it.isNotBlank() }?.let {
                    add(LocalizedText("حساب الصرف", "Payout account").resolve(language) to it.isolateLtr())
                }
                teacher.notes.takeIf { it.isNotBlank() }?.let {
                    add(LocalizedText("ملاحظات", "Notes").resolve(language) to it)
                }
            }
        if (extraDetails.isNotEmpty()) {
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
                    extraDetails.forEach { (label, value) ->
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
        LocalTeacherPortalDetails.current(teacher.id)
        Text(
            teacherString(TeacherText.Details) + " · ${teacher.assignedLessonCount} " +
                LocalizedText("درس", "lessons").resolve(language),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            LocalizedText(
                "عربي ${teacher.arabicStudentCount} · لغات ${teacher.languagesStudentCount} · برايفت ${teacher.privateStudentCount}",
                "Arabic ${teacher.arabicStudentCount} · Languages ${teacher.languagesStudentCount} · Private ${teacher.privateStudentCount}",
            ).resolve(language),
        )
        Text(
            LocalizedText("الأيام والساعات المتوقعة", "Expected center days and hours").resolve(language),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(teacher.expectedSchedule.resolve(language).ifBlank { LocalizedText("لا يوجد جدول محدد", "No schedule set").resolve(language) })
        CenterOnePrimaryButton(onClick = {
            onEvent(TeachersEvent.EditTeacher(teacher.id))
        }, enabled = !paying) { Text(teacherString(TeacherText.Edit)) }
        SalaryBox(teacher, paying, onPay = { onEvent(TeachersEvent.PaySalary(teacher.id)) })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CenterOneOutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = { onEvent(TeachersEvent.TeacherStatementAction(teacher.id, print = false)) },
            ) { Text(AppStrings.get(AppStringKey.ExportPdf, language)) }
            CenterOneOutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = { onEvent(TeachersEvent.TeacherStatementAction(teacher.id, print = true)) },
            ) { Text(AppStrings.get(AppStringKey.PrintTeacherStatement, language)) }
        }
        Text(LocalizedText("سجل صرف المرتبات", "Salary payout history").resolve(language), style = MaterialTheme.typography.titleSmall)
        if (teacher.payoutHistory.isEmpty()) {
            Text(LocalizedText("لا توجد عمليات صرف مسجلة", "No salary payouts recorded").resolve(language))
        } else {
            teacher.payoutHistory.forEach { Text(it.resolve(language), style = MaterialTheme.typography.bodySmall) }
        }
        if (teacher.unpaidStudents.isNotEmpty()) CollectionDeficit(teacher.unpaidStudents)
        Text(
            LocalizedText("جدول الدروس النشطة", "Active lesson schedule").resolve(language),
            style = MaterialTheme.typography.titleMedium,
        )
        if (teacher.groups.isEmpty()) {
            Text(teacherString(TeacherText.NoGroups), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        teacher.groups.forEach { group ->
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(group.name.resolve(language), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge)
                Text(
                    group.schedule.resolve(language).ifBlank { LocalizedText("لم يحدد موعد", "No times set").resolve(language) },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        AttendanceHistory(history)
        if (canDelete) {
            CenterOneDestructiveButton(onClick = { onEvent(TeachersEvent.RequestDeleteTeacher(teacher.id)) }, enabled = !paying) {
                Text(staffLabel("حذف المدرس", "Delete teacher"))
            }
        }
    }
}

@Composable
private fun SalaryBox(
    teacher: Teacher,
    paying: Boolean,
    onPay: () -> Unit,
) {
    CenterOneGradientCard(CenterOneBrushes.Treasury) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                teacherString(if (teacher.salaryPaid) TeacherText.MonthlySalary else TeacherText.SalaryDue),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                teacher.monthlySalaryMinor?.let { formatEgp(it) } ?: teacherString(TeacherText.NoSalary),
                color = GoldLight,
                style = MaterialTheme.typography.headlineLarge,
            )
            Text(teacherString(TeacherText.SalaryPolicy), style = MaterialTheme.typography.bodySmall)
            if (teacher.salaryPaid) {
                StatusBadge(teacherString(TeacherText.Paid), StatusTone.Success)
            } else {
                CenterOnePrimaryButton(onClick = onPay, enabled = !paying && (teacher.monthlySalaryMinor ?: 0) > 0) {
                    Text(teacherString(TeacherText.PaySalary))
                }
            }
        }
    }
}

@Composable
private fun CollectionDeficit(students: List<UnpaidStudent>) {
    val language = LocalAppLanguage.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = PendingContainer,
        contentColor = Navy,
        border = BorderStroke(1.dp, PendingOutline),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(teacherString(TeacherText.DeficitTitle), style = MaterialTheme.typography.titleMedium)
            Text(
                teacherString(
                    TeacherText.DeficitDescription,
                    students
                        .distinctBy {
                            it.studentId
                        }.size
                        .toString(),
                    formatEgp(students.sumOf { it.subscriptionMinor }),
                ),
                style = MaterialTheme.typography.bodySmall,
            )
            students.forEach { student ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(student.name.resolve(language), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(formatEgp(student.subscriptionMinor), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun AddTeacherForm(
    draft: TeacherDraft,
    onEvent: (TeachersEvent) -> Unit,
    editing: Boolean = false,
    saving: Boolean = false,
    message: String? = null,
) {
    CenterOneModalContent(
        title = teacherString(if (editing) TeacherText.Edit else TeacherText.Add),
        subtitle = teacherString(TeacherText.AddHint),
        closeLabel = teacherString(TeacherText.Close),
        onClose = { onEvent(TeachersEvent.CloseModal) },
        modifier = Modifier.padding(16.dp),
        enabled = !saving,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val mainFields: @Composable (Modifier) -> Unit = { fieldModifier ->
                Column(fieldModifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CenterOneTextField(
                        draft.code,
                        {},
                        Modifier.fillMaxWidth(),
                        enabled = !saving,
                        readOnly = true,
                        label = { Text(staffLabel("كود المدرس", "Teacher ID")) },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                    )
                    CenterOneTextField(
                        draft.name,
                        { onEvent(TeachersEvent.NameChanged(it)) },
                        Modifier.fillMaxWidth(),
                        enabled = !saving,
                        label = { Text(teacherString(TeacherText.Name)) },
                    )
                }
            }
            val contactFields: @Composable (Modifier) -> Unit = { fieldModifier ->
                Column(fieldModifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CenterOneTextField(
                        draft.subject,
                        { onEvent(TeachersEvent.SubjectChanged(it)) },
                        Modifier.fillMaxWidth(),
                        enabled = !saving,
                        label = { Text(teacherString(TeacherText.Subject)) },
                    )
                    CenterOneTextField(
                        draft.phone,
                        { onEvent(TeachersEvent.PhoneChanged(it)) },
                        Modifier.fillMaxWidth(),
                        enabled = !saving,
                        label = { Text(teacherString(TeacherText.Phone)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                    )
                }
            }
            if (maxWidth >= 420.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    mainFields(Modifier.weight(1f))
                    contactFields(Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    mainFields(Modifier.fillMaxWidth())
                    contactFields(Modifier.fillMaxWidth())
                }
            }
        }
        TeacherAdditionalDetailsSection(draft, onEvent, saving)
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        CenterOnePrimaryButton(
            onClick = { onEvent(TeachersEvent.SaveTeacher) },
            modifier = Modifier.align(Alignment.End),
            enabled = draft.canSave && !saving,
        ) {
            Text(teacherString(TeacherText.Save))
        }
    }
}

@Composable
private fun TeacherAdditionalDetailsSection(
    draft: TeacherDraft,
    onEvent: (TeachersEvent) -> Unit,
    saving: Boolean,
) {
    val language = LocalAppLanguage.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !saving) { onEvent(TeachersEvent.ToggleAdditionalDetails) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    LocalizedText("بيانات إضافية", "Additional Details").resolve(language),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = if (draft.additionalExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedVisibility(visible = draft.additionalExpanded) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val twoColumns = maxWidth >= 420.dp
                        val leftCol: @Composable (Modifier) -> Unit = { colMod ->
                            Column(colMod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CenterOneTextField(
                                    draft.whatsappPhone,
                                    { onEvent(TeachersEvent.WhatsappPhoneChanged(it)) },
                                    Modifier.fillMaxWidth(),
                                    enabled = !saving,
                                    label = { Text(LocalizedText("رقم الواتساب", "WhatsApp Phone").resolve(language)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                                )
                                CenterOneTextField(
                                    draft.nationalId,
                                    { onEvent(TeachersEvent.NationalIdChanged(it)) },
                                    Modifier.fillMaxWidth(),
                                    enabled = !saving,
                                    label = { Text(LocalizedText("الرقم القومي", "National ID").resolve(language)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                                )
                                CenterOneTextField(
                                    draft.qualification,
                                    { onEvent(TeachersEvent.QualificationChanged(it)) },
                                    Modifier.fillMaxWidth(),
                                    enabled = !saving,
                                    label = { Text(LocalizedText("المؤهل العلمي", "Qualification").resolve(language)) },
                                )
                                CenterOneTextField(
                                    draft.specialization,
                                    { onEvent(TeachersEvent.SpecializationChanged(it)) },
                                    Modifier.fillMaxWidth(),
                                    enabled = !saving,
                                    label = { Text(LocalizedText("التخصص", "Specialization").resolve(language)) },
                                )
                            }
                        }
                        val rightCol: @Composable (Modifier) -> Unit = { colMod ->
                            Column(colMod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CenterOneTextField(
                                    draft.workplace,
                                    { onEvent(TeachersEvent.WorkplaceChanged(it)) },
                                    Modifier.fillMaxWidth(),
                                    enabled = !saving,
                                    label = { Text(LocalizedText("جهة العمل", "Workplace").resolve(language)) },
                                )
                                CenterOneTextField(
                                    draft.payoutMethod,
                                    { onEvent(TeachersEvent.PayoutMethodChanged(it)) },
                                    Modifier.fillMaxWidth(),
                                    enabled = !saving,
                                    label = {
                                        Text(
                                            LocalizedText(
                                                "طريقة الصرف (نقدي / محفظة / بنكي)",
                                                "Payout Method (Cash / Wallet / Bank)",
                                            ).resolve(language),
                                        )
                                    },
                                )
                                CenterOneTextField(
                                    draft.payoutAccount,
                                    { onEvent(TeachersEvent.PayoutAccountChanged(it)) },
                                    Modifier.fillMaxWidth(),
                                    enabled = !saving,
                                    label = { Text(LocalizedText("حساب الصرف / المحفظة", "Payout Account").resolve(language)) },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                                )
                            }
                        }
                        if (twoColumns) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                leftCol(Modifier.weight(1f))
                                rightCol(Modifier.weight(1f))
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                leftCol(Modifier.fillMaxWidth())
                                rightCol(Modifier.fillMaxWidth())
                            }
                        }
                    }
                    CenterOneTextField(
                        draft.notes,
                        { onEvent(TeachersEvent.NotesChanged(it)) },
                        Modifier.fillMaxWidth(),
                        enabled = !saving,
                        label = { Text(teacherString(TeacherText.Notes)) },
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4,
                    )
                }
            }
        }
    }
}
