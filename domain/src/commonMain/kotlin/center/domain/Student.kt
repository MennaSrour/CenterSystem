package center.domain

import center.domain.model.EducationSystem

typealias Student = center.domain.model.Student
typealias StudentRepository = center.domain.repository.StudentRepository

class RegisterStudent(
    private val repository: StudentRepository,
) {
    suspend operator fun invoke(
        id: String,
        name: String,
    ) {
        require(id.isNotBlank()) { "Student ID is required" }
        require(name.isNotBlank()) { "Student name is required" }
        val key = id.trim()
        val existing = repository.getStudentByCode(key) ?: repository.getStudentById(key)
        repository.save(existing?.copy(fullName = name.trim()) ?: Student(key, name.trim()))
    }

    suspend operator fun invoke(student: Student) {
        require(student.code.isNotBlank() && student.fullName.isNotBlank()) { "Student code and name are required" }
        require(
            student.gradeLevel.isNotBlank() && student.stage != null && student.system != null,
        ) { "Grade, stage and system are required" }
        require(student.system != EducationSystem.BOTH) { "Students must use one education system" }
        require(student.parentPhone.isNotBlank()) { "Parent phone is required" }
        student.discountPercent?.let { require(it.isFinite() && it in 0.0..100.0) { "Discount percent must be between 0 and 100" } }
        repository.save(
            student.copy(
                code = student.code.trim(),
                fullName = student.fullName.trim(),
                parentPhone = student.parentPhone.trim(),
                studentPhone = student.studentPhone?.trim()?.takeIf { it.isNotEmpty() },
                guardianName = student.guardianName?.trim()?.takeIf { it.isNotEmpty() },
                guardianPhone = student.guardianPhone?.trim()?.takeIf { it.isNotEmpty() },
                secondaryPhone = student.secondaryPhone?.trim()?.takeIf { it.isNotEmpty() },
                schoolName = student.schoolName?.trim()?.takeIf { it.isNotEmpty() },
                address = student.address?.trim()?.takeIf { it.isNotEmpty() },
                gender = student.gender?.trim()?.takeIf { it.isNotEmpty() },
                birthDate = student.birthDate?.trim()?.takeIf { it.isNotEmpty() },
                notes = student.notes?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
    }
}
