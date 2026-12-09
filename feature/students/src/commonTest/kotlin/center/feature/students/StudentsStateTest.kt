package center.feature.students

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StudentsStateTest {
    @Test
    fun stageFiltersSelectTheCorrectRows() {
        val state = StudentsPreviewData.state()
        assertEquals(listOf("student-4"), state.copy(stageFilter = StudentStageFilter.Primary).visibleStudents.map { it.id })
        assertEquals(listOf("student-2"), state.copy(stageFilter = StudentStageFilter.Prep).visibleStudents.map { it.id })
        assertEquals(listOf("student-1", "student-3"), state.copy(stageFilter = StudentStageFilter.Secondary).visibleStudents.map { it.id })
        assertEquals(4, state.visibleStudents.size)
    }

    @Test
    fun gradeAndSearchFiltersCombineWithoutChangingTheOriginalSnapshot() {
        val state = StudentsPreviewData.state()
        val filtered = state.copy(stageFilter = StudentStageFilter.Secondary, selectedGradeId = "secondary-3", searchQuery = "  AHMED  ")
        assertEquals(listOf("student-1"), filtered.visibleStudents.map { it.id })
        assertEquals(listOf("student-2"), state.copy(searchQuery = "سارة").visibleStudents.map { it.id })
        assertEquals(listOf("student-3"), state.copy(searchQuery = "st-10452").visibleStudents.map { it.id })
        assertEquals(listOf("student-2"), state.copy(searchQuery = "7845 2091").visibleStudents.map { it.id })
        val withGuardian =
            state.copy(
                students =
                    state.students.mapIndexed { index, row ->
                        if (index == 3) {
                            row.copy(guardianName = "خالد أحمد", secondaryPhone = "01555667788")
                        } else {
                            row
                        }
                    },
            )
        assertEquals(listOf("student-4"), withGuardian.copy(searchQuery = "خالد أحمد").visibleStudents.map { it.id })
        assertEquals(listOf("student-4"), withGuardian.copy(searchQuery = "01555667788").visibleStudents.map { it.id })
        assertEquals(listOf("student-2"), state.copy(searchQuery = "01178452091").visibleStudents.map { it.id })
        assertEquals(listOf("student-2"), state.copy(searchQuery = "٠١١٧٨٤٥٢٠٩١").visibleStudents.map { it.id })
        assertTrue(state.copy(searchQuery = "missing").visibleStudents.isEmpty())
        assertEquals(4, state.visibleStudents.size)
    }

    @Test
    fun gradeOptionsFollowStageAndUnknownGradesAreNotAssignedAStage() {
        val state = StudentsPreviewData.state()
        val primary = state.copy(stageFilter = StudentStageFilter.Primary)
        assertTrue(primary.availableGrades.all { it.stage == EducationStage.Primary })
        val unknown = state.students.first().copy(id = "unknown", gradeId = "missing")
        assertTrue(primary.copy(students = listOf(unknown)).visibleStudents.isEmpty())
        assertEquals(listOf(unknown), state.copy(students = listOf(unknown)).visibleStudents)
    }

    @Test
    fun overdueStartsOnTheFifthAndOnlyIncludesUnpaidCurrentBalances() {
        val state = StudentsPreviewData.state(LocalDate(2026, 11, 4))
        assertTrue(state.overdueRows.isEmpty())
        val first = state.monthlyPayments.first()
        val extra =
            listOf(
                first.copy(id = "future", billingMonth = LocalDate(2026, 12, 1)),
                first.copy(id = "previous", billingMonth = LocalDate(2026, 10, 1)),
                first.copy(id = "unknown", studentId = "missing"),
            )
        val withExtra = state.copy(monthlyPayments = state.monthlyPayments + extra)
        assertTrue(withExtra.overdueRows.isEmpty())
        val afterDue = withExtra.copy(asOf = LocalDate(2026, 11, 5))
        assertEquals(listOf("payment-1", "payment-2"), afterDue.overdueRows.map { it.payment.id })
        assertEquals(
            listOf("payment-2"),
            afterDue.copy(stageFilter = StudentStageFilter.Overdue, searchQuery = "  NOHA  ").visibleOverdueRows.map { it.payment.id },
        )
    }
}
