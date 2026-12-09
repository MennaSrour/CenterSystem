package center.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import center.database.repository.SqlTeacherRepository
import center.domain.model.EducationStage
import center.domain.model.EducationSystem
import center.domain.model.Student
import center.domain.model.Teacher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PortalMigrationTest {
    @Test
    fun versionNineAddsStaffSalaryAndPreservesLessonAttendanceHistory() {
        val path = Files.createTempDirectory("center-people-migration")
        try {
            JdbcSqliteDriver("jdbc:sqlite:${path.resolve("center.db")}").use { driver ->
                driver.execute(null, "CREATE TABLE student (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)", 0)
                CenterDatabase.Schema.migrate(driver, 1, 8)
                driver.execute(null, "INSERT INTO student (id, name) VALUES ('s', 'Student')", 0)
                driver.execute(null, "INSERT INTO teacher (id, fullName, subject) VALUES ('t', 'Teacher', 'Math')", 0)
                driver.execute(null, "INSERT INTO class_group (id, name, teacherId, sessionPrice) VALUES ('g', 'Group', 't', 10)", 0)
                driver.execute(
                    null,
                    "INSERT INTO attendance (id, studentId, classId, timestamp, status) VALUES ('a', 's', 'g', 1772362800000, 'PRESENT')",
                    0,
                )
                driver.execute(
                    null,
                    "INSERT INTO staff_member (id, name, role, phone, isActive) VALUES ('SF-1001', 'Staff', 'Reception', '010', 1)",
                    0,
                )
                driver.execute(null, "PRAGMA user_version = 8", 0)
            }

            openDatabase(path).use { driver ->
                val database = CenterDatabase(driver)
                val staff = database.peopleQueries.selectStaffById("SF-1001").executeAsOne()
                assertEquals(null, staff.monthlySalaryMinor)
                val attendance =
                    database.peopleQueries
                        .lessonAttendanceForStudent("s")
                        .executeAsList()
                        .single()
                assertEquals("g", attendance.classId)
                assertEquals(true, attendance.attended)
            }
        } finally {
            path.toFile().deleteRecursively()
        }
    }

    @Test
    fun versionSixMigratesExistingStudentsPaymentsAndAttendance() {
        val path = Files.createTempDirectory("center-portal-migration")
        try {
            JdbcSqliteDriver("jdbc:sqlite:${path.resolve("center.db")}").use { driver ->
                driver.execute(null, "CREATE TABLE student (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)", 0)
                CenterDatabase.Schema.migrate(driver, 1, 6)
                driver.execute(null, "INSERT INTO student (id, name) VALUES ('s', 'Student')", 0)
                driver.execute(null, "INSERT INTO teacher (id, fullName, subject) VALUES ('t', 'Teacher', 'Math')", 0)
                driver.execute(null, "INSERT INTO class_group (id, name, teacherId, sessionPrice) VALUES ('g', 'Group', 't', 10)", 0)
                driver.execute(null, "UPDATE class_group SET monthlyPriceMinor = 12000 WHERE id = 'g'", 0)
                driver.execute(null, "INSERT INTO enrollment(studentId, classId, discountAmount) VALUES ('s', 'g', 2)", 0)
                driver.execute(
                    null,
                    """INSERT INTO payment (id, studentId, classId, amountPaid, teacherShare, centerShare, paymentDate)
                       VALUES ('p', 's', 'g', 10, 7, 3, 1)""",
                    0,
                )
                driver.execute(
                    null,
                    """INSERT INTO attendance_session (personType, personId, groupId, date, checkInTime)
                       VALUES ('STUDENT', 's', 'g', '2026-03-01', 10)""",
                    0,
                )
                driver.execute(null, "PRAGMA user_version = 6", 0)
            }

            openDatabase(path).use { driver ->
                val db = CenterDatabase(driver)
                val student = db.studentQueries.selectById("s").executeAsOne()
                assertEquals("PENDING", student.syncStatus)
                assertEquals(0L, student.updatedAt)
                val payment = db.paymentQueries.selectById("p").executeAsOne()
                assertEquals(10.0, payment.amountPaid)
                assertEquals("PENDING", payment.syncStatus)
                val migratedLesson = db.classGroupQueries.selectById("g").executeAsOne()
                assertEquals("MIXED", migratedLesson.lessonType)
                assertEquals(null, migratedLesson.languagesPriceMinor)
                val enrollment = db.operationsQueries.selectEnrollmentDetails("s", "g").executeAsOne()
                assertEquals(11_800L, enrollment.customPriceMinor)
                assertEquals("ARABIC", enrollment.studentTrack)
                assertEquals(
                    "",
                    db.teacherQueries
                        .selectById("t")
                        .executeAsOne()
                        .portalPin,
                )
                db.peopleQueries.setCheckOut(20, "STUDENT", "s", "g", "2026-03-01")
                val session = db.peopleQueries.selectSession("STUDENT", "s", "g", "2026-03-01").executeAsOne()
                assertEquals(20L, session.checkOutTime)
                assertTrue(session.updatedAt > 0)
                driver.execute(null, "UPDATE student SET syncStatus = 'SYNCED' WHERE id = 's'", 0)
                db.studentQueries.updateRow("New Name", "", null, "01012345678", true, "s")
                val updated = db.studentQueries.selectById("s").executeAsOne()
                assertEquals("PENDING", updated.syncStatus)
                assertTrue(updated.updatedAt > 0)
            }
        } finally {
            path.toFile().deleteRecursively()
        }
    }

    @Test
    fun versionTwelveAddsNullableStudentAndTeacherProfileColumnsWithoutDataLoss() =
        runTest {
            val path = Files.createTempDirectory("center-profile-migration")
            try {
                JdbcSqliteDriver("jdbc:sqlite:${path.resolve("center.db")}").use { driver ->
                    driver.execute(null, "CREATE TABLE student (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)", 0)
                    CenterDatabase.Schema.migrate(driver, 1, 12)
                    driver.execute(
                        null,
                        """INSERT INTO student(id, name, gradeLevel, studentPhone, parentPhone, isActive, code, stage, system)
                           VALUES ('s-1', 'Salma', 'primary-3', '01099999999', '01011111111', 1, 'ST-1001', 'PRIMARY', 'ARABIC')""",
                        0,
                    )
                    driver.execute(
                        null,
                        "INSERT INTO teacher(id, fullName, subject, commissionRate, phone, notes) VALUES ('TR-1001', 'Karim', 'Math', 0.75, '01200000000', 'Senior')",
                        0,
                    )
                    driver.execute(null, "PRAGMA user_version = 12", 0)
                }

                openDatabase(path).use { driver ->
                    val db = CenterDatabase(driver)
                    val dispatcher = StandardTestDispatcher(testScheduler)
                    val students = SqlStudentRepository(db, dispatcher)
                    val teachers = SqlTeacherRepository(db, dispatcher)

                    val migratedStudent = students.getStudentById("s-1")!!
                    assertEquals("Salma", migratedStudent.fullName)
                    assertEquals("ST-1001", migratedStudent.code)
                    assertEquals("01099999999", migratedStudent.studentPhone)
                    assertEquals("01011111111", migratedStudent.parentPhone)
                    assertNull(migratedStudent.guardianName)
                    assertNull(migratedStudent.guardianPhone)
                    assertNull(migratedStudent.secondaryPhone)
                    assertNull(migratedStudent.schoolName)
                    assertNull(migratedStudent.address)
                    assertNull(migratedStudent.gender)
                    assertNull(migratedStudent.birthDate)
                    assertNull(migratedStudent.discountPercent)
                    assertNull(migratedStudent.notes)

                    val migratedTeacher = teachers.observeTeachers().first().single()
                    assertEquals("TR-1001", migratedTeacher.id)
                    assertEquals("Karim", migratedTeacher.fullName)
                    assertEquals("01200000000", migratedTeacher.phone)
                    assertEquals("Senior", migratedTeacher.notes)
                    assertNull(migratedTeacher.whatsappPhone)
                    assertNull(migratedTeacher.nationalId)
                    assertNull(migratedTeacher.qualification)
                    assertNull(migratedTeacher.specialization)
                    assertNull(migratedTeacher.workplace)
                    assertNull(migratedTeacher.payoutMethod)
                    assertNull(migratedTeacher.payoutAccount)

                    val updatedStudent =
                        migratedStudent.copy(
                            stage = EducationStage.PRIMARY,
                            system = EducationSystem.ARABIC,
                            guardianName = "Mohamed",
                            guardianPhone = "01022222222",
                            secondaryPhone = "01033333333",
                            schoolName = "Orman School",
                            address = "Maadi, Cairo",
                            gender = "FEMALE",
                            birthDate = "2016-04-15",
                            discountPercent = 15.0,
                            notes = "Sibling discount",
                        )
                    students.save(updatedStudent)
                    assertEquals(updatedStudent, students.getStudentById("s-1"))

                    val updatedTeacher =
                        migratedTeacher.copy(
                            whatsappPhone = "01200000001",
                            nationalId = "29001011234567",
                            qualification = "MSc Physics",
                            specialization = "Mechanics",
                            workplace = "Cairo University",
                            payoutMethod = "InstaPay",
                            payoutAccount = "karim@instapay",
                        )
                    teachers.save(updatedTeacher)
                    assertEquals(updatedTeacher, teachers.observeTeachers().first().single())
                }
            } finally {
                path.toFile().deleteRecursively()
            }
        }
}
