package center.feature.students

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
import androidx.compose.material3.Checkbox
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
import center.ui.components.CenterOneChoiceGroup
import center.ui.components.CenterOneDropdown
import center.ui.components.CenterOneDropdownOption
import center.ui.components.CenterOneModal
import center.ui.components.CenterOneModalContent
import center.ui.components.CenterOnePrimaryButton
import center.ui.components.CenterOneTextButton
import center.ui.components.CenterOneTextField
import center.ui.localization.LocalAppLanguage
import center.ui.localization.LocalizedText

@Composable
fun AddStudentModal(
    state: AddStudentState,
    onEvent: (StudentsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    CenterOneModal(onDismissRequest = { if (!state.isSubmitting) onEvent(StudentsEvent.DismissAddStudent) }) {
        AddStudentModalContent(state, onEvent, modifier)
    }
}

@Composable
internal fun AddStudentModalContent(
    state: AddStudentState,
    onEvent: (StudentsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    CenterOneModalContent(
        title =
            if (state.editingId ==
                null
            ) {
                appString("add_title")
            } else {
                LocalizedText("تعديل الطالب", "Edit student").resolve(language)
            },
        subtitle = appString("add_subtitle"),
        closeLabel = appString("close"),
        onClose = { onEvent(StudentsEvent.DismissAddStudent) },
        modifier = modifier,
        enabled = !state.isSubmitting,
        maxWidth = 780.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val twoColumns = maxWidth >= 560.dp
            val identityFields: @Composable (Modifier) -> Unit = { columnModifier ->
                Column(columnModifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    CenterOneTextField(
                        value = state.name,
                        onValueChange = { onEvent(StudentsEvent.NameChanged(it)) },
                        label = { Text(appString("student_name")) },
                        enabled = !state.isSubmitting,
                        isError = state.nameError != null,
                        supportingText = state.nameError?.let { error -> ({ Text(error) }) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CenterOneTextField(
                        value = state.code,
                        onValueChange = { onEvent(StudentsEvent.CodeChanged(it)) },
                        label = { Text(appString("student_code")) },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                        enabled = !state.isSubmitting,
                        readOnly = state.editingId == null,
                        isError = state.codeError != null,
                        supportingText = state.codeError?.let { error -> ({ Text(error) }) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            val enrollmentFields: @Composable (Modifier) -> Unit = { columnModifier ->
                Column(columnModifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    CenterOneDropdown(
                        value =
                            state.grades
                                .firstOrNull { it.id == state.selectedGradeId }
                                ?.label
                                .orEmpty(),
                        label = appString("select_grade"),
                        options = state.grades.map { CenterOneDropdownOption(it.id, it.label) },
                        expanded = state.gradeMenuExpanded,
                        onExpandedChange = { onEvent(StudentsEvent.AddGradeMenuChanged(it)) },
                        onOptionSelected = { onEvent(StudentsEvent.AddGradeSelected(it)) },
                        enabled = !state.isSubmitting && state.grades.isNotEmpty(),
                        error = state.gradeError,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(appString("select_system"), style = MaterialTheme.typography.labelSmall)
                        CenterOneChoiceGroup(
                            labels = listOf(appString("arabic_system"), appString("languages_system")),
                            selectedIndex = StudentSystem.entries.indexOf(state.system),
                            onSelected = { onEvent(StudentsEvent.SystemSelected(StudentSystem.entries[it])) },
                            enabled = !state.isSubmitting,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    CenterOneTextField(
                        value = state.studentPhone,
                        onValueChange = { onEvent(StudentsEvent.StudentPhoneChanged(it)) },
                        label = { Text(LocalizedText("هاتف الطالب (اختياري)", "Student phone (optional)").resolve(language)) },
                        enabled = !state.isSubmitting,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CenterOneTextField(
                        value = state.parentPhone,
                        onValueChange = { onEvent(StudentsEvent.ParentPhoneChanged(it)) },
                        label = { Text(appString("phone_label")) },
                        enabled = !state.isSubmitting,
                        isError = state.phoneError != null,
                        supportingText = state.phoneError?.let { error -> ({ Text(error) }) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (twoColumns) {
                // The first child in an RTL row is the right-hand column.
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    identityFields(Modifier.weight(1f))
                    enrollmentFields(Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    identityFields(Modifier.fillMaxWidth())
                    enrollmentFields(Modifier.fillMaxWidth())
                }
            }
        }
        StudentAdditionalDetailsSection(state, onEvent, language)
        if (state.groupOptions.isNotEmpty()) {
            Text(LocalizedText("الدروس المسجل بها", "Enrolled lessons").resolve(language), style = MaterialTheme.typography.titleSmall)
            state.groupOptions.forEach { group ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = group.id in state.selectedGroupIds,
                        onCheckedChange = { onEvent(StudentsEvent.ToggleGroup(group.id)) },
                        enabled = !state.isSubmitting,
                    )
                    Text(group.label)
                }
                if (group.id in state.selectedGroupIds) {
                    CenterOneTextField(
                        value = state.customPrices[group.id].orEmpty(),
                        onValueChange = { onEvent(StudentsEvent.CustomPriceChanged(group.id, it)) },
                        label = { Text(LocalizedText("السعر الشهري للطالب (ج.م)", "Student monthly price (EGP)").resolve(language)) },
                        enabled = !state.isSubmitting,
                        isError = group.id in state.invalidCustomPrices,
                        supportingText =
                            if (group.id in state.invalidCustomPrices) {
                                { Text(LocalizedText("أدخل سعرًا صالحًا", "Enter a valid price").resolve(language)) }
                            } else {
                                null
                            },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CenterOneTextField(
                        value = state.discounts[group.id].orEmpty(),
                        onValueChange = { onEvent(StudentsEvent.DiscountChanged(group.id, it)) },
                        label = { Text(LocalizedText("الخصم الشهري (ج.م)", "Monthly discount (EGP)").resolve(language)) },
                        enabled = !state.isSubmitting,
                        isError = group.id in state.invalidDiscounts,
                        supportingText =
                            if (group.id in state.invalidDiscounts) {
                                {
                                    Text(
                                        LocalizedText(
                                            "أدخل مبلغًا صالحًا بمنزلتين عشريتين كحد أقصى",
                                            "Enter an amount with up to two decimal places",
                                        ).resolve(language),
                                    )
                                }
                            } else {
                                null
                            },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CenterOnePrimaryButton(onClick = {
                onEvent(StudentsEvent.SubmitAddStudent)
            }, enabled = state.canSubmit && !state.isSubmitting) { Text(appString("save_student")) }
            CenterOneTextButton(onClick = {
                onEvent(StudentsEvent.DismissAddStudent)
            }, enabled = !state.isSubmitting) { Text(appString("cancel")) }
        }
    }
}

@Composable
private fun StudentAdditionalDetailsSection(
    state: AddStudentState,
    onEvent: (StudentsEvent) -> Unit,
    language: center.ui.localization.AppLanguage,
) {
    val genderOptions =
        listOf(
            CenterOneDropdownOption("", LocalizedText("غير محدد", "Unspecified").resolve(language)),
            CenterOneDropdownOption("MALE", LocalizedText("ذكر", "Male").resolve(language)),
            CenterOneDropdownOption("FEMALE", LocalizedText("أنثى", "Female").resolve(language)),
        )
    val selectedGenderLabel = genderOptions.firstOrNull { it.id == state.gender }?.label.orEmpty()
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
                        .clickable(enabled = !state.isSubmitting) { onEvent(StudentsEvent.ToggleAdditionalDetails) }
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
                    imageVector = if (state.additionalExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedVisibility(visible = state.additionalExpanded) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val twoColumns = maxWidth >= 520.dp
                        val leftCol: @Composable (Modifier) -> Unit = { colMod ->
                            Column(colMod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CenterOneTextField(
                                    value = state.guardianName,
                                    onValueChange = { onEvent(StudentsEvent.GuardianNameChanged(it)) },
                                    label = { Text(LocalizedText("اسم ولي الأمر", "Guardian Name").resolve(language)) },
                                    enabled = !state.isSubmitting,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                CenterOneTextField(
                                    value = state.guardianPhone,
                                    onValueChange = { onEvent(StudentsEvent.GuardianPhoneChanged(it)) },
                                    label = {
                                        Text(
                                            LocalizedText(
                                                "هاتف ولي الأمر (إضافي)",
                                                "Guardian Phone (alternate)",
                                            ).resolve(language),
                                        )
                                    },
                                    enabled = !state.isSubmitting,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                CenterOneTextField(
                                    value = state.secondaryPhone,
                                    onValueChange = { onEvent(StudentsEvent.SecondaryPhoneChanged(it)) },
                                    label = { Text(LocalizedText("هاتف بديل / طوارئ", "Secondary Phone").resolve(language)) },
                                    enabled = !state.isSubmitting,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                CenterOneTextField(
                                    value = state.schoolName,
                                    onValueChange = { onEvent(StudentsEvent.SchoolNameChanged(it)) },
                                    label = { Text(LocalizedText("اسم المدرسة", "School Name").resolve(language)) },
                                    enabled = !state.isSubmitting,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        val rightCol: @Composable (Modifier) -> Unit = { colMod ->
                            Column(colMod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CenterOneDropdown(
                                    value = selectedGenderLabel,
                                    label = LocalizedText("النوع", "Gender").resolve(language),
                                    options = genderOptions,
                                    expanded = state.genderMenuExpanded,
                                    onExpandedChange = { onEvent(StudentsEvent.GenderMenuChanged(it)) },
                                    onOptionSelected = { onEvent(StudentsEvent.GenderSelected(it)) },
                                    enabled = !state.isSubmitting,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                CenterOneTextField(
                                    value = state.birthDate,
                                    onValueChange = { onEvent(StudentsEvent.BirthDateChanged(it)) },
                                    label = {
                                        Text(
                                            LocalizedText("تاريخ الميلاد (YYYY-MM-DD)", "Birth Date (YYYY-MM-DD)").resolve(language),
                                        )
                                    },
                                    enabled = !state.isSubmitting,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                CenterOneTextField(
                                    value = state.address,
                                    onValueChange = { onEvent(StudentsEvent.AddressChanged(it)) },
                                    label = { Text(LocalizedText("العنوان", "Address").resolve(language)) },
                                    enabled = !state.isSubmitting,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                CenterOneTextField(
                                    value = state.discountPercent,
                                    onValueChange = { onEvent(StudentsEvent.DiscountPercentChanged(it)) },
                                    label = { Text(LocalizedText("نسبة الخصم %", "Discount %").resolve(language)) },
                                    enabled = !state.isSubmitting,
                                    isError = state.discountPercentError != null,
                                    supportingText = state.discountPercentError?.let { err -> ({ Text(err) }) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (twoColumns) {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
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
                        value = state.notes,
                        onValueChange = { onEvent(StudentsEvent.NotesChanged(it)) },
                        label = { Text(LocalizedText("ملاحظات", "Notes").resolve(language)) },
                        enabled = !state.isSubmitting,
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
