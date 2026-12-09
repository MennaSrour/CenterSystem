package center.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import center.domain.model.ClassGroup
import center.domain.model.EducationSystem
import center.domain.model.GroupScheduleSlot
import center.domain.model.GroupStatus
import center.domain.model.LessonEnrollment
import center.domain.model.LessonType
import center.domain.model.MakeupSession
import center.domain.model.StudentTrack
import center.feature.courses.CourseGrade
import center.feature.courses.CourseGroup
import center.feature.courses.CourseLessonType
import center.feature.courses.CourseRoom
import center.feature.courses.CourseSchedule
import center.feature.courses.CourseStage
import center.feature.courses.CourseStudent
import center.feature.courses.CourseSystem
import center.feature.courses.CourseTeacher
import center.feature.courses.CoursesDestination
import center.feature.courses.CoursesEvent
import center.feature.courses.CoursesModal
import center.feature.courses.CoursesScreen
import center.feature.courses.CoursesState
import center.feature.courses.CoursesSummary
import center.feature.courses.DeleteGroupState
import center.feature.courses.GroupFormMode
import center.feature.courses.GroupFormState
import center.feature.courses.GroupTimeSlotState
import center.feature.courses.MakeupSessionFormState
import center.feature.courses.ScheduleDay
import center.feature.courses.TimetableBuilder
import center.feature.courses.TimetableTrack
import center.feature.courses.lessonTrackLabel
import center.feature.courses.trackLabel
import center.feature.reports.ContextualPdfPlatform
import center.feature.reports.LessonRosterPdfDocument
import center.feature.reports.LessonRosterStudentRow
import center.feature.reports.TimetablePdfDocument
import center.feature.reports.TimetablePdfLesson
import center.feature.reports.TimetablePdfPeriod
import center.ui.localization.AppLanguage
import center.ui.localization.AppStringKey
import center.ui.localization.AppStrings
import center.ui.localization.LocalAppLanguage
import center.ui.localization.LocalizedText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

@Composable
internal fun CoursesRoute(
    root: RootComponent,
    services: DirectoryServices,
    canDelete: () -> Boolean,
    onLanguageSelected: (AppLanguage) -> Unit,
    printPlatform: ContextualPdfPlatform? = null,
) {
    val language = LocalAppLanguage.current
    val scope = rememberDirectoryScope(language)
    val holder = remember(services, scope, language) { CoursesStateHolder(services, scope, language, canDelete) }
    val state by holder.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val unavailable = AppStrings.get(AppStringKey.FeatureUnavailable, language)

    fun notify(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }
    LaunchedEffect(holder) { holder.feedback.collect { snackbar.showSnackbar(it) } }
    Box(Modifier.fillMaxSize()) {
        CoursesScreen(state, onEvent = { event ->
            when (event) {
                is CoursesEvent.Navigate ->
                    when (event.destination) {
                        CoursesDestination.Home -> root.navigate(Destination.Dashboard)
                        CoursesDestination.Students -> root.navigate(Destination.Students)
                        CoursesDestination.Financials -> root.navigate(Destination.Financials)
                        CoursesDestination.Reports -> root.navigate(Destination.Reports)
                        CoursesDestination.Courses -> Unit
                        CoursesDestination.Teachers -> root.navigate(Destination.Teachers)
                        CoursesDestination.Print -> root.navigate(Destination.Print)
                        CoursesDestination.Settings -> root.navigate(Destination.Settings)
                        CoursesDestination.Schedule -> notify(unavailable)
                    }
                is CoursesEvent.LanguageSelected -> onLanguageSelected(event.language)
                is CoursesEvent.ExportLessonRoster ->
                    createLessonRoster(state, event.id, services, printPlatform, language, scope, ::notify, print = false)
                is CoursesEvent.PrintLessonRoster ->
                    createLessonRoster(state, event.id, services, printPlatform, language, scope, ::notify, print = true)
                is CoursesEvent.ExportTimetable ->
                    createTimetablePdf(
                        state,
                        event.gradeId,
                        event.track,
                        event.language,
                        language,
                        services,
                        printPlatform,
                        scope,
                        ::notify,
                        print = false,
                    )
                is CoursesEvent.PrintTimetable ->
                    createTimetablePdf(
                        state,
                        event.gradeId,
                        event.track,
                        event.language,
                        language,
                        services,
                        printPlatform,
                        scope,
                        ::notify,
                        print = true,
                    )
                CoursesEvent.OpenNotifications, CoursesEvent.LogOut -> notify(unavailable)
                else -> holder.onEvent(event)
            }
        })
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

private fun createLessonRoster(
    state: CoursesState,
    groupId: String,
    services: DirectoryServices,
    platform: ContextualPdfPlatform?,
    language: AppLanguage,
    scope: CoroutineScope,
    notify: (String) -> Unit,
    print: Boolean,
) {
    if (platform == null) {
        notify(AppStrings.get(AppStringKey.FeatureUnavailable, language))
        return
    }
    val group = state.groups.firstOrNull { it.id == groupId } ?: return
    val title = AppStrings.get(AppStringKey.PrintRoster, language)
    val teacher =
        state.teachers
            .firstOrNull { it.id == group.teacherId }
    val students = state.students.filter { groupId in it.enrolledGroupIds }.sortedBy { it.code }
    val dayKeys =
        mapOf(
            ScheduleDay.Saturday to AppStringKey.Saturday,
            ScheduleDay.Sunday to AppStringKey.Sunday,
            ScheduleDay.Monday to AppStringKey.Monday,
            ScheduleDay.Tuesday to AppStringKey.Tuesday,
            ScheduleDay.Wednesday to AppStringKey.Wednesday,
            ScheduleDay.Thursday to AppStringKey.Thursday,
            ScheduleDay.Friday to AppStringKey.Friday,
        )
    val scheduleText =
        group.schedule.joinToString(" · ") { slot ->
            val day = AppStrings.get(dayKeys.getValue(slot.day), language)
            "$day ${slot.from}–${slot.to}"
        }
    val roomLabel = state.rooms.firstOrNull { it.id == group.roomId }?.label ?: group.roomId
    val document =
        LessonRosterPdfDocument(
            lessonName = group.subject,
            teacherName = teacher?.name.orEmpty(),
            teacherCode = teacher?.id ?: group.teacherId,
            gradeIdOrLabel = group.gradeId,
            lessonTypeLabel = lessonTrackLabel(group.lessonType, language),
            scheduleText = scheduleText,
            roomLabel = roomLabel,
            maxCapacity = group.maxCapacity,
            generatedDate = services.today(),
            students =
                students.map { student ->
                    val track =
                        student.groupTracks[groupId] ?: when (group.lessonType) {
                            CourseLessonType.Languages -> StudentTrack.LANGUAGES
                            CourseLessonType.Private -> StudentTrack.PRIVATE
                            else -> StudentTrack.ARABIC
                        }
                    val trackLabel =
                        when (track) {
                            StudentTrack.ARABIC -> AppStrings.get(AppStringKey.Arabic, language)
                            StudentTrack.LANGUAGES -> AppStrings.get(AppStringKey.Languages, language)
                            StudentTrack.PRIVATE -> AppStrings.get(AppStringKey.Private, language)
                        }
                    LessonRosterStudentRow(
                        code = student.code,
                        name = student.name,
                        trackLabel = trackLabel,
                        parentPhone = student.parentPhone,
                    )
                },
        )
    val bytes = platform.createLessonRosterPdf(document, language)
    scope.launch {
        runCatching {
            if (print) {
                platform.printContextPdf(title, bytes)
            } else {
                platform.saveContextPdf(
                    title,
                    "Lesson_Roster_${group.subject.replace(Regex("[^A-Za-z0-9_-]"), "_")}.pdf",
                    LocalizedText("استبدال الملف الموجود؟", "Replace the existing file?").resolve(language),
                    bytes,
                )
            }
        }.onFailure { notify(AppStrings.get(AppStringKey.Error, language)) }
    }
}

private fun createTimetablePdf(
    state: CoursesState,
    gradeId: String?,
    track: TimetableTrack,
    outputLanguage: AppLanguage,
    appLanguage: AppLanguage,
    services: DirectoryServices,
    platform: ContextualPdfPlatform?,
    scope: CoroutineScope,
    notify: (String) -> Unit,
    print: Boolean,
) {
    if (platform == null) {
        notify(AppStrings.get(AppStringKey.FeatureUnavailable, appLanguage))
        return
    }
    val timetable = TimetableBuilder.build(state.groups, state.teachers, gradeId, track)
    if (timetable.isEmpty) {
        notify(AppStrings.get(AppStringKey.TimetableEmpty, outputLanguage))
        return
    }
    val grade =
        gradeId?.let { id ->
            state.grades.firstOrNull { it.id == id }?.let {
                if (outputLanguage == AppLanguage.Arabic) it.arabicLabel else it.englishLabel
            }
        } ?: AppStrings.get(AppStringKey.AllGrades, outputLanguage)
    val trackName = trackLabel(track, outputLanguage)
    val dayKeys =
        mapOf(
            ScheduleDay.Saturday to AppStringKey.Saturday,
            ScheduleDay.Sunday to AppStringKey.Sunday,
            ScheduleDay.Monday to AppStringKey.Monday,
            ScheduleDay.Tuesday to AppStringKey.Tuesday,
            ScheduleDay.Wednesday to AppStringKey.Wednesday,
            ScheduleDay.Thursday to AppStringKey.Thursday,
            ScheduleDay.Friday to AppStringKey.Friday,
        )
    val orderedDays = if (outputLanguage == AppLanguage.Arabic) timetable.days.reversed() else timetable.days

    fun timeLabel(minute: Int): String {
        val hour = minute / 60
        val hour12 = (hour % 12).let { if (it == 0) 12 else it }
        val suffix =
            when (outputLanguage) {
                AppLanguage.Arabic -> if (hour < 12) "ص" else "م"
                AppLanguage.English -> if (hour < 12) "AM" else "PM"
            }
        return "$hour12:${(minute % 60).toString().padStart(2, '0')} $suffix"
    }
    val document =
        TimetablePdfDocument(
            title = AppStrings.get(AppStringKey.WeeklyTimetable, outputLanguage),
            subtitle = "$grade · $trackName",
            generatedDate = "${AppStrings.get(AppStringKey.TimetableGenerated, outputLanguage)}: ${services.today()}",
            timeHeader = AppStrings.get(AppStringKey.TimeLabel, outputLanguage),
            dayHeaders = orderedDays.map { AppStrings.get(dayKeys.getValue(it), outputLanguage) },
            periods =
                timetable.periods.map { period ->
                    TimetablePdfPeriod(
                        periodLabel = AppStrings.get(AppStringKey.PeriodNumber, outputLanguage, period.number.toString()),
                        timeRange = "${timeLabel(period.startMinute)} – ${timeLabel(period.endMinute)}",
                        dayLessons =
                            orderedDays.map { day ->
                                period.lessonsByDay[day].orEmpty().map { lesson ->
                                    TimetablePdfLesson(
                                        subject = lesson.subject,
                                        teacher = lesson.teacher,
                                        trackLabel =
                                            if (track ==
                                                TimetableTrack.ALL
                                            ) {
                                                lessonTrackLabel(lesson.lessonType, outputLanguage)
                                            } else {
                                                null
                                            },
                                    )
                                }
                            },
                    )
                },
        )
    val bytes = platform.createTimetablePdf(document, outputLanguage)
    val safeGrade = (gradeId ?: "All").replace(Regex("[^A-Za-z0-9_-]"), "_")
    val safeTrack = track.name.lowercase()
    val safeLanguage = if (outputLanguage == AppLanguage.Arabic) "Arabic" else "English"
    val title = AppStrings.get(AppStringKey.WeeklyTimetable, outputLanguage)
    scope.launch {
        runCatching {
            if (print) {
                platform.printContextPdf(title, bytes)
            } else {
                platform.saveContextPdf(
                    title,
                    "CenterOne_Timetable_${safeGrade}_${safeTrack}_$safeLanguage.pdf",
                    LocalizedText("استبدال الملف الموجود؟", "Replace the existing file?").resolve(outputLanguage),
                    bytes,
                )
            }
        }.onFailure { notify(AppStrings.get(AppStringKey.Error, appLanguage)) }
    }
}

internal class CoursesStateHolder(
    private val services: DirectoryServices,
    private val scope: CoroutineScope,
    private val language: AppLanguage,
    private val canDelete: () -> Boolean,
) {
    private val arabicGradeLabels = gradeCatalog(AppLanguage.Arabic).associate { it.id to it.label }
    private val englishGradeLabels = gradeCatalog(AppLanguage.English).associate { it.id to it.label }
    private val grades =
        gradeCatalog(language).map {
            CourseGrade(
                it.id,
                it.label,
                CourseStage.valueOf(
                    it.stage.name
                        .lowercase()
                        .replaceFirstChar(Char::uppercase),
                ),
                arabicLabel = arabicGradeLabels[it.id] ?: it.label,
                englishLabel = englishGradeLabels[it.id] ?: it.label,
            )
        }
    private val rooms = (1..8).map { CourseRoom(it.toString(), if (language == AppLanguage.Arabic) "قاعة $it" else "Room $it") }
    private val mutableState =
        MutableStateFlow(
            CoursesState(
                CoursesSummary("0", "0", "0"),
                emptyList(),
                emptyList(),
                grades,
                rooms,
                "",
                services.today().toString(),
                canDelete = canDelete(),
            ),
        )
    val uiState = mutableState.asStateFlow()
    private val mutableFeedback = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedback = mutableFeedback.asSharedFlow()
    private val failure =
        LocalizedText(
            "تعذر حفظ التغيير. تحقق من البيانات والسجلات المرتبطة.",
            "Could not save the change. Check the values and linked records.",
        ).resolve(language)
    private var state: CoursesState
        get() = mutableState.value
        set(value) {
            mutableState.value = value
        }
    private var nextSlot = 2L

    init {
        scope.launch {
            combine(
                services.groups.observeGroups(),
                services.teachers.observeTeachers(),
                services.students.observeStudents(),
            ) { groups, teachers, students ->
                val counts =
                    students
                        .filter { it.isActive }
                        .flatMap { it.enrolledGroupIds }
                        .groupingBy { it }
                        .eachCount()
                val directory = teachers.map { CourseTeacher(it.id, it.fullName) }
                val models =
                    groups.map { group ->
                        CourseGroup(
                            group.id,
                            group.name,
                            group.teacherId,
                            group.gradeId.orEmpty(),
                            group.system.toUi(),
                            group.monthlyPriceMinor?.decimalMinor().orEmpty(),
                            group.commissionBasisPoints
                                ?.toLong()
                                ?.decimalMinor()
                                .orEmpty(),
                            group.roomNumber?.toString().orEmpty(),
                            counts[group.id] ?: 0,
                            group.maxCapacity ?: 0,
                            group.schedule.mapIndexed {
                                index,
                                it,
                                ->
                                CourseSchedule(
                                    "${group.id}-$index",
                                    ScheduleDay.valueOf(
                                        it.day.name
                                            .lowercase()
                                            .replaceFirstChar(Char::uppercase),
                                    ),
                                    it.from.toString(),
                                    it.to.toString(),
                                )
                            },
                            group.status == GroupStatus.ACTIVE,
                            group.lessonType.toUi(),
                            group.languagesPriceMinor?.decimalMinor().orEmpty(),
                        )
                    }
                val studentOptions =
                    students.filter { it.isActive || it.enrolledGroupIds.isNotEmpty() }.map { student ->
                        val gradeId = grades.firstOrNull { it.id == student.gradeLevel }?.id.orEmpty()
                        val gradeLabel = grades.firstOrNull { it.id == gradeId }?.label ?: student.gradeLevel
                        CourseStudent(
                            student.id,
                            student.fullName,
                            gradeId,
                            gradeLabel,
                            student.enrolledGroupIds,
                            student.groupTracks,
                            student.groupCustomPricesMinor,
                            code = student.code,
                            parentPhone = student.parentPhone,
                            studentPhone = student.studentPhone,
                            guardianName = student.guardianName,
                            guardianPhone = student.guardianPhone,
                            secondaryPhone = student.secondaryPhone,
                        )
                    }
                Triple(directory, models, studentOptions)
            }.catch { mutableFeedback.emit(failure) }.collect { (directory, groups, studentOptions) ->
                mutableState.update {
                    val form = it.modal as? CoursesModal.Form
                    it.copy(
                        teachers = directory,
                        groups = groups,
                        students = studentOptions,
                        summary =
                            CoursesSummary(
                                groups.size.toString(),
                                groups
                                    .count { group ->
                                        group.isActive
                                    }.toString(),
                                directory.size.toString(),
                            ),
                        modal =
                            form?.let { modal ->
                                CoursesModal.Form(modal.state.copy(teachers = directory, students = studentOptions))
                            } ?: it.modal,
                    )
                }
            }
        }
    }

    private fun editForm(edit: (GroupFormState) -> GroupFormState) {
        val modal = state.modal as? CoursesModal.Form ?: return
        if (modal.state.isSubmitting) return
        val form = edit(modal.state)
        val complete =
            listOf(form.subject, form.monthlyPrice, form.teacherCommission, form.maxCapacity).all { it.isNotBlank() } &&
                form.selectedTeacherId != null &&
                form.selectedGradeId != null &&
                form.selectedRoomId != null &&
                form.timeSlots.isNotEmpty() &&
                form.timeSlots.all { it.day != null && it.from.isNotBlank() && it.to.isNotBlank() }
        state = state.copy(modal = CoursesModal.Form(form.copy(canSubmit = complete, message = null)))
    }

    private fun editMakeup(edit: (MakeupSessionFormState) -> MakeupSessionFormState) {
        val modal = state.modal as? CoursesModal.Makeup ?: return
        if (modal.state.isSubmitting) return
        state = state.copy(modal = CoursesModal.Makeup(edit(modal.state)))
    }

    fun onEvent(event: CoursesEvent) {
        when (event) {
            is CoursesEvent.TeacherFilterSelected -> state = state.copy(selectedTeacherId = event.id)
            is CoursesEvent.GradeFilterSelected -> state = state.copy(selectedGradeId = event.id)
            is CoursesEvent.StageSelected -> state = state.copy(stageFilter = event.filter, expandedGroupMenuId = null)
            is CoursesEvent.SearchChanged -> state = state.copy(searchQuery = event.value, expandedGroupMenuId = null)
            is CoursesEvent.GroupMenuChanged ->
                if (state.modal == CoursesModal.Closed &&
                    (event.groupId == null || state.groups.any { it.id == event.groupId })
                ) {
                    state =
                        state.copy(expandedGroupMenuId = event.groupId)
                }
            CoursesEvent.OpenAddGroup ->
                state =
                    state.copy(
                        modal = CoursesModal.Form(newForm()),
                        expandedGroupMenuId = null,
                    )
            is CoursesEvent.EditGroup ->
                state.groups.firstOrNull { it.id == event.id }?.let { group ->
                    state =
                        state.copy(
                            modal = CoursesModal.Form(newForm(group)),
                            expandedGroupMenuId = null,
                        )
                }
            is CoursesEvent.AddMakeupSession ->
                state.groups.firstOrNull { it.id == event.id }?.let { group ->
                    state =
                        state.copy(
                            modal = CoursesModal.Makeup(MakeupSessionFormState(group.id, group.subject, services.today().toString())),
                            expandedGroupMenuId = null,
                        )
                }
            is CoursesEvent.ExportLessonRoster, is CoursesEvent.PrintLessonRoster,
            is CoursesEvent.ExportTimetable, is CoursesEvent.PrintTimetable,
            -> Unit
            is CoursesEvent.MakeupDateChanged -> editMakeup { it.copy(makeupDate = event.value, message = null) }
            is CoursesEvent.MakeupStartTimeChanged -> editMakeup { it.copy(startTime = event.value, message = null) }
            is CoursesEvent.MakeupEndTimeChanged -> editMakeup { it.copy(endTime = event.value, message = null) }
            is CoursesEvent.OriginalCanceledDateChanged -> editMakeup { it.copy(originalCanceledDate = event.value, message = null) }
            is CoursesEvent.MakeupNotesChanged -> editMakeup { it.copy(notes = event.value, message = null) }
            CoursesEvent.SubmitMakeupSession -> submitMakeup()
            is CoursesEvent.DeactivateGroup -> {
                state = state.copy(expandedGroupMenuId = null)
                scope.launch { if (directoryResult { services.groups.archive(event.id) }.isFailure) mutableFeedback.emit(failure) }
            }
            is CoursesEvent.RequestDeleteGroup ->
                if (canDelete()) {
                    state.groups.firstOrNull { it.id == event.id }?.let { group ->
                        state =
                            state.copy(
                                modal = CoursesModal.Delete(DeleteGroupState(group.id, group.subject)),
                                expandedGroupMenuId = null,
                            )
                    }
                }
            CoursesEvent.DismissModal -> {
                val busy =
                    when (val modal = state.modal) {
                        CoursesModal.Closed -> false
                        is CoursesModal.Form -> modal.state.isSubmitting
                        is CoursesModal.Delete -> modal.state.isDeleting
                        is CoursesModal.Makeup -> modal.state.isSubmitting
                    }
                if (!busy) state = state.copy(modal = CoursesModal.Closed)
            }
            is CoursesEvent.SubjectChanged -> editForm { it.copy(subject = event.value) }
            is CoursesEvent.DropdownChanged -> editForm { it.copy(expandedDropdown = event.dropdown, expandedDaySlotId = null) }
            is CoursesEvent.TeacherSelected ->
                editForm {
                    if (it.teachers.any { teacher ->
                            teacher.id == event.id
                        }
                    ) {
                        it.copy(selectedTeacherId = event.id, expandedDropdown = null)
                    } else {
                        it
                    }
                }
            is CoursesEvent.GradeSelected ->
                editForm {
                    if (it.grades.any { grade ->
                            grade.id == event.id
                        }
                    ) {
                        it.copy(selectedGradeId = event.id, expandedDropdown = null)
                    } else {
                        it
                    }
                }
            is CoursesEvent.SystemSelected -> editForm { it.copy(system = event.system) }
            is CoursesEvent.LessonTypeSelected ->
                editForm {
                    it.copy(
                        lessonType = event.lessonType,
                        system = event.lessonType.toSystem(),
                        languagesPrice = if (event.lessonType == CourseLessonType.Mixed) it.languagesPrice else "",
                    )
                }
            is CoursesEvent.MonthlyPriceChanged -> editForm { it.copy(monthlyPrice = event.value) }
            is CoursesEvent.LanguagesPriceChanged -> editForm { it.copy(languagesPrice = event.value) }
            is CoursesEvent.CommissionChanged -> editForm { it.copy(teacherCommission = event.value) }
            is CoursesEvent.MaxCapacityChanged -> editForm { it.copy(maxCapacity = event.value) }
            is CoursesEvent.RoomSelected ->
                editForm {
                    if (it.rooms.any { room ->
                            room.id == event.id
                        }
                    ) {
                        it.copy(selectedRoomId = event.id, expandedDropdown = null)
                    } else {
                        it
                    }
                }
            CoursesEvent.AddTimeSlot -> {
                val modal = state.modal as? CoursesModal.Form
                if (modal != null && !modal.state.isSubmitting) {
                    val slot = GroupTimeSlotState("draft-slot-${nextSlot++}")
                    editForm { it.copy(timeSlots = it.timeSlots + slot) }
                }
            }
            is CoursesEvent.RemoveTimeSlot ->
                editForm {
                    it.copy(
                        timeSlots =
                            it.timeSlots.filterNot { slot ->
                                slot.id == event.id
                            },
                        expandedDaySlotId = null,
                    )
                }
            is CoursesEvent.DayMenuChanged -> editForm { it.copy(expandedDaySlotId = event.slotId, expandedDropdown = null) }
            is CoursesEvent.DaySelected ->
                editForm {
                    it.copy(
                        timeSlots =
                            it.timeSlots.map { slot ->
                                if (slot.id ==
                                    event.slotId
                                ) {
                                    slot.copy(day = event.day)
                                } else {
                                    slot
                                }
                            },
                        expandedDaySlotId = null,
                    )
                }
            is CoursesEvent.FromTimeChanged ->
                editForm {
                    it.copy(
                        timeSlots =
                            it.timeSlots.map { slot ->
                                if (slot.id ==
                                    event.slotId
                                ) {
                                    slot.copy(from = event.value)
                                } else {
                                    slot
                                }
                            },
                    )
                }
            is CoursesEvent.ToTimeChanged ->
                editForm {
                    it.copy(
                        timeSlots =
                            it.timeSlots.map { slot ->
                                if (slot.id ==
                                    event.slotId
                                ) {
                                    slot.copy(to = event.value)
                                } else {
                                    slot
                                }
                            },
                    )
                }
            is CoursesEvent.ToggleScheduleDay ->
                editForm { form ->
                    val selected = form.timeSlots.firstOrNull { it.day == event.day }
                    if (selected != null) {
                        form.copy(timeSlots = form.timeSlots.filterNot { it.day == event.day })
                    } else {
                        form.copy(
                            timeSlots =
                                form.timeSlots +
                                    GroupTimeSlotState(
                                        "draft-slot-${nextSlot++}",
                                        event.day,
                                        "09:00",
                                        "10:00",
                                    ),
                        )
                    }
                }
            is CoursesEvent.StudentSearchChanged -> editForm { it.copy(studentSearch = event.value) }
            is CoursesEvent.ShowOtherGradesChanged -> editForm { it.copy(showOtherGrades = event.show) }
            is CoursesEvent.StudentEnrollmentToggled ->
                editForm { form ->
                    if (event.selected) {
                        val student = form.students.firstOrNull { it.id == event.studentId } ?: return@editForm form
                        form.copy(enrollments = form.enrollments + (student.id to enrollmentFor(form, student)))
                    } else {
                        form.copy(enrollments = form.enrollments - event.studentId)
                    }
                }
            is CoursesEvent.StudentTrackSelected ->
                editForm { form ->
                    val student = form.students.firstOrNull { it.id == event.studentId } ?: return@editForm form
                    form.copy(
                        enrollments =
                            form.enrollments +
                                (student.id to enrollmentFor(form, student, event.track)),
                    )
                }
            is CoursesEvent.StudentPriceChanged ->
                editForm { form ->
                    val enrollment = form.enrollments[event.studentId] ?: return@editForm form
                    form.copy(enrollments = form.enrollments + (event.studentId to enrollment.copy(price = event.value)))
                }
            CoursesEvent.SubmitGroup -> submit()
            CoursesEvent.ConfirmDeleteGroup -> delete()
            is CoursesEvent.Navigate, CoursesEvent.OpenNotifications, is CoursesEvent.LanguageSelected, CoursesEvent.LogOut -> Unit
        }
    }

    private fun newForm(group: CourseGroup? = null): GroupFormState =
        GroupFormState(
            mode = group?.let { GroupFormMode.Edit(it.id) } ?: GroupFormMode.Add,
            subject = group?.subject.orEmpty(),
            teachers = state.teachers,
            grades = grades,
            rooms = rooms,
            selectedTeacherId = group?.teacherId,
            selectedGradeId = group?.gradeId?.takeIf { it.isNotBlank() },
            system = group?.system ?: CourseSystem.Arabic,
            monthlyPrice = group?.monthlyPrice.orEmpty(),
            lessonType = group?.lessonType ?: CourseLessonType.Arabic,
            languagesPrice = group?.languagesPrice.orEmpty(),
            teacherCommission = group?.teacherCommission?.takeIf { it.isNotBlank() } ?: "70",
            maxCapacity =
                group
                    ?.maxCapacity
                    ?.takeIf { it > 0 }
                    ?.toString()
                    .orEmpty(),
            selectedRoomId = group?.roomId?.takeIf { it.isNotBlank() },
            timeSlots =
                group
                    ?.schedule
                    .orEmpty()
                    .map { GroupTimeSlotState(it.id, it.day, it.from, it.to) }
                    .ifEmpty { emptyList() },
            students = state.students,
            enrollments =
                group
                    ?.let { existing ->
                        state.students.filter { existing.id in it.enrolledGroupIds }.associate { student ->
                            student.id to
                                enrollmentFor(
                                    GroupFormState(
                                        lessonType = existing.lessonType,
                                        monthlyPrice = existing.monthlyPrice,
                                        languagesPrice = existing.languagesPrice,
                                    ),
                                    student,
                                    student.groupTracks[existing.id],
                                    student.groupCustomPricesMinor[existing.id]?.decimalMinor(),
                                )
                        }
                    }.orEmpty(),
            canSubmit = group?.maxCapacity?.let { it > 0 } == true && group.monthlyPrice.isNotBlank() && group.gradeId.isNotBlank(),
        )

    private fun enrollmentFor(
        form: GroupFormState,
        student: CourseStudent,
        trackOverride: StudentTrack? = null,
        priceOverride: String? = null,
    ): center.feature.courses.CourseStudentEnrollment {
        val groupId = (form.mode as? GroupFormMode.Edit)?.groupId
        val track =
            trackOverride ?: groupId?.let(student.groupTracks::get) ?: when (form.lessonType) {
                CourseLessonType.Arabic -> StudentTrack.ARABIC
                CourseLessonType.Languages -> StudentTrack.LANGUAGES
                CourseLessonType.Mixed -> StudentTrack.ARABIC
                CourseLessonType.Private -> StudentTrack.PRIVATE
            }
        val existingPrice = groupId?.let(student.groupCustomPricesMinor::get)?.decimalMinor()
        val defaultPrice =
            if (form.lessonType == CourseLessonType.Mixed && track == StudentTrack.LANGUAGES) {
                form.languagesPrice
            } else {
                form.monthlyPrice
            }
        return center.feature.courses.CourseStudentEnrollment(track, priceOverride ?: existingPrice ?: defaultPrice)
    }

    private fun submit() {
        val form = (state.modal as? CoursesModal.Form)?.state ?: return
        if (!form.canSubmit || form.isSubmitting) return
        state = state.copy(modal = CoursesModal.Form(form.copy(isSubmitting = true, message = null)))
        scope.launch {
            val result =
                directoryResult {
                    val mode = form.mode as? GroupFormMode.Edit
                    val id = mode?.groupId ?: services.ids.newId()
                    val archived = state.groups.firstOrNull { it.id == id }?.isActive == false
                    services.groups.save(
                        ClassGroup(
                            id,
                            form.subject.trim(),
                            requireNotNull(form.selectedTeacherId),
                            requireNotNull(form.monthlyPrice.parseMinor()),
                            requireNotNull(form.teacherCommission.parseMinor()).also { require(it <= 10_000) }.toInt(),
                            requireNotNull(form.selectedRoomId?.toIntOrNull()),
                            form.system.toDomain(),
                            if (archived) GroupStatus.ARCHIVED else GroupStatus.ACTIVE,
                            form.timeSlots.map {
                                GroupScheduleSlot(
                                    DayOfWeek.valueOf(requireNotNull(it.day).name.uppercase()),
                                    LocalTime.parse(it.from.trim()),
                                    LocalTime.parse(it.to.trim()),
                                )
                            },
                            requireNotNull(form.selectedGradeId),
                            requireNotNull(form.maxCapacity.trim().toIntOrNull()).also { require(it > 0) },
                            form.lessonType.toDomain(),
                            form.languagesPrice.parseMinor(),
                            form.enrollments.mapValues { (_, enrollment) ->
                                LessonEnrollment(
                                    requireNotNull(enrollment.price.parseMinor()),
                                    enrollment.track,
                                )
                            },
                        ),
                    )
                }
            state = state.copy(modal = if (result.isSuccess) CoursesModal.Closed else CoursesModal.Form(form.copy(message = failure)))
        }
    }

    private fun delete() {
        if (!canDelete()) return
        val form = (state.modal as? CoursesModal.Delete)?.state ?: return
        if (form.isDeleting) return
        state = state.copy(modal = CoursesModal.Delete(form.copy(isDeleting = true, message = null)))
        scope.launch {
            val result = directoryResult { services.groups.delete(form.groupId) }
            state = state.copy(modal = if (result.isSuccess) CoursesModal.Closed else CoursesModal.Delete(form.copy(message = failure)))
        }
    }

    private fun submitMakeup() {
        val form = (state.modal as? CoursesModal.Makeup)?.state ?: return
        if (!form.canSubmit) return
        state = state.copy(modal = CoursesModal.Makeup(form.copy(isSubmitting = true, message = null)))
        scope.launch {
            val result =
                directoryResult {
                    services.makeupSessions.save(
                        MakeupSession(
                            id = services.ids.newId(),
                            lessonId = form.lessonId,
                            originalCanceledDate =
                                form.originalCanceledDate
                                    .trim()
                                    .takeIf { it.isNotEmpty() }
                                    ?.let { LocalDate.parse(it) },
                            makeupDate = LocalDate.parse(form.makeupDate.trim()),
                            startTime = LocalTime.parse(form.startTime.trim()),
                            endTime = LocalTime.parse(form.endTime.trim()),
                            notes = form.notes.trim(),
                            createdAt = services.clock.nowMillis(),
                        ),
                    )
                }
            state =
                state.copy(
                    modal =
                        if (result.isSuccess) {
                            CoursesModal.Closed
                        } else {
                            CoursesModal.Makeup(
                                form.copy(
                                    isSubmitting = false,
                                    message =
                                        LocalizedText(
                                            "تحقق من التاريخ والوقت وتأكد أن وقت النهاية بعد البداية.",
                                            "Check the dates and times, and make sure the end time is after the start time.",
                                        ).resolve(language),
                                ),
                            )
                        },
                )
        }
    }
}

private fun EducationSystem.toUi(): CourseSystem =
    when (this) {
        EducationSystem.ARABIC -> CourseSystem.Arabic
        EducationSystem.LANGUAGES -> CourseSystem.Languages
        EducationSystem.BOTH -> CourseSystem.Mixed
    }

private fun LessonType.toUi(): CourseLessonType = CourseLessonType.valueOf(name.lowercase().replaceFirstChar(Char::uppercase))

private fun CourseLessonType.toDomain(): LessonType = LessonType.valueOf(name.uppercase())

private fun CourseLessonType.toSystem(): CourseSystem =
    when (this) {
        CourseLessonType.Arabic -> CourseSystem.Arabic
        CourseLessonType.Languages -> CourseSystem.Languages
        CourseLessonType.Mixed -> CourseSystem.Mixed
        CourseLessonType.Private -> CourseSystem.Arabic
    }

private fun CourseSystem.toDomain(): EducationSystem =
    when (this) {
        CourseSystem.Arabic -> EducationSystem.ARABIC
        CourseSystem.Languages -> EducationSystem.LANGUAGES
        CourseSystem.Mixed -> EducationSystem.BOTH
    }
