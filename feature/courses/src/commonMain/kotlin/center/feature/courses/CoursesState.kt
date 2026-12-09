package center.feature.courses

enum class CourseStage { Primary, Prep, Secondary }

enum class CourseStageFilter { All, Primary, Prep, Secondary }

enum class CourseSystem { Arabic, Languages, Mixed }

enum class CourseLessonType { Arabic, Languages, Mixed, Private }

enum class CoursesDestination { Home, Students, Teachers, Courses, Schedule, Financials, Reports, Print, Settings }

enum class ScheduleDay { Saturday, Sunday, Monday, Tuesday, Wednesday, Thursday, Friday }

enum class GroupDropdown { Teacher, Grade, Room }

data class CourseTeacher(
    val id: String,
    val name: String,
)

data class CourseGrade(
    val id: String,
    val label: String,
    val stage: CourseStage,
    val arabicLabel: String = label,
    val englishLabel: String = label,
)

data class CourseRoom(
    val id: String,
    val label: String,
)

data class CourseSchedule(
    val id: String,
    val day: ScheduleDay,
    val from: String,
    val to: String,
)

data class CourseStudent(
    val id: String,
    val name: String,
    val gradeId: String,
    val gradeLabel: String,
    val enrolledGroupIds: Set<String>,
    val groupTracks: Map<String, center.domain.model.StudentTrack>,
    val groupCustomPricesMinor: Map<String, Long>,
    val code: String = id,
    val parentPhone: String = "",
    val studentPhone: String? = null,
    val guardianName: String? = null,
    val guardianPhone: String? = null,
    val secondaryPhone: String? = null,
)

data class CourseStudentEnrollment(
    val track: center.domain.model.StudentTrack,
    val price: String,
)

data class CourseGroup(
    val id: String,
    val subject: String,
    val teacherId: String,
    val gradeId: String,
    val system: CourseSystem,
    val monthlyPrice: String,
    val teacherCommission: String,
    val roomId: String,
    val enrolled: Int,
    val maxCapacity: Int,
    val schedule: List<CourseSchedule>,
    val isActive: Boolean = true,
    val lessonType: CourseLessonType =
        when (system) {
            CourseSystem.Arabic -> CourseLessonType.Arabic
            CourseSystem.Languages -> CourseLessonType.Languages
            CourseSystem.Mixed -> CourseLessonType.Mixed
        },
    val languagesPrice: String = "",
) {
    val capacityProgress: Float get() = if (maxCapacity > 0) (enrolled.toFloat() / maxCapacity).coerceIn(0f, 1f) else 0f
}

data class CoursesSummary(
    val totalGroups: String,
    val activeGroups: String,
    val totalTeachers: String,
)

data class CoursesState(
    val summary: CoursesSummary,
    val groups: List<CourseGroup>,
    val teachers: List<CourseTeacher>,
    val grades: List<CourseGrade>,
    val rooms: List<CourseRoom>,
    val userName: String,
    val dateLabel: String,
    val selectedTeacherId: String? = null,
    val selectedGradeId: String? = null,
    val stageFilter: CourseStageFilter = CourseStageFilter.All,
    val searchQuery: String = "",
    val expandedGroupMenuId: String? = null,
    val modal: CoursesModal = CoursesModal.Closed,
    val canDelete: Boolean = true,
    val students: List<CourseStudent> = emptyList(),
) {
    val visibleGroups: List<CourseGroup>
        get() {
            val query = searchQuery.trim()
            val teachersById = teachers.associateBy { it.id }
            val gradesById = grades.associateBy { it.id }
            return groups.filter { group ->
                if (selectedTeacherId != null && group.teacherId != selectedTeacherId) return@filter false
                if (selectedGradeId != null && group.gradeId != selectedGradeId) return@filter false
                val stage = gradesById[group.gradeId]?.stage
                val matchesStage =
                    when (stageFilter) {
                        CourseStageFilter.All -> true
                        CourseStageFilter.Primary -> stage == CourseStage.Primary
                        CourseStageFilter.Prep -> stage == CourseStage.Prep
                        CourseStageFilter.Secondary -> stage == CourseStage.Secondary
                    }
                matchesStage &&
                    (
                        query.isEmpty() ||
                            group.subject.contains(query, true) ||
                            teachersById[group.teacherId]?.name?.contains(query, true) == true
                    )
            }
        }
}

sealed interface GroupFormMode {
    data object Add : GroupFormMode

    data class Edit(
        val groupId: String,
    ) : GroupFormMode
}

data class GroupTimeSlotState(
    val id: String,
    val day: ScheduleDay? = null,
    val from: String = "",
    val to: String = "",
    val error: String? = null,
)

data class GroupFormState(
    val mode: GroupFormMode = GroupFormMode.Add,
    val subject: String = "",
    val teachers: List<CourseTeacher> = emptyList(),
    val grades: List<CourseGrade> = emptyList(),
    val rooms: List<CourseRoom> = emptyList(),
    val selectedTeacherId: String? = null,
    val selectedGradeId: String? = null,
    val system: CourseSystem = CourseSystem.Arabic,
    val lessonType: CourseLessonType = CourseLessonType.Arabic,
    val monthlyPrice: String = "",
    val languagesPrice: String = "",
    val teacherCommission: String = "70",
    val maxCapacity: String = "",
    val selectedRoomId: String? = null,
    val expandedDropdown: GroupDropdown? = null,
    val expandedDaySlotId: String? = null,
    val timeSlots: List<GroupTimeSlotState> = emptyList(),
    val students: List<CourseStudent> = emptyList(),
    val studentSearch: String = "",
    val showOtherGrades: Boolean = false,
    val enrollments: Map<String, CourseStudentEnrollment> = emptyMap(),
    val fieldErrors: Map<GroupField, String> = emptyMap(),
    val message: String? = null,
    val canSubmit: Boolean = false,
    val isSubmitting: Boolean = false,
)

enum class GroupField { Subject, Teacher, Grade, MonthlyPrice, LanguagesPrice, Commission, MaxCapacity, Room }

data class DeleteGroupState(
    val groupId: String,
    val groupTitle: String,
    val isDeleting: Boolean = false,
    val message: String? = null,
)

data class MakeupSessionFormState(
    val lessonId: String,
    val lessonName: String,
    val makeupDate: String,
    val startTime: String = "",
    val endTime: String = "",
    val originalCanceledDate: String = "",
    val notes: String = "",
    val isSubmitting: Boolean = false,
    val message: String? = null,
) {
    val canSubmit: Boolean
        get() = makeupDate.isNotBlank() && startTime.isNotBlank() && endTime.isNotBlank() && !isSubmitting
}

sealed interface CoursesModal {
    data object Closed : CoursesModal

    data class Form(
        val state: GroupFormState,
    ) : CoursesModal

    data class Delete(
        val state: DeleteGroupState,
    ) : CoursesModal

    data class Makeup(
        val state: MakeupSessionFormState,
    ) : CoursesModal
}
