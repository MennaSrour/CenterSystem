package center.ui.localization

import kotlin.math.abs

/** Canonical grade localization across UI and printable PDF reports. */
object GradeLabelResolver {
    private data class GradeDef(
        val id: String,
        val arabic: String,
        val english: String,
    )

    private val grades =
        listOf(
            GradeDef("primary-1", "الصف 1 الابتدائي", "Grade 1"),
            GradeDef("primary-2", "الصف 2 الابتدائي", "Grade 2"),
            GradeDef("primary-3", "الصف 3 الابتدائي", "Grade 3"),
            GradeDef("primary-4", "الصف 4 الابتدائي", "Grade 4"),
            GradeDef("primary-5", "الصف 5 الابتدائي", "Grade 5"),
            GradeDef("primary-6", "الصف 6 الابتدائي", "Grade 6"),
            GradeDef("prep-1", "الصف 1 الإعدادي", "Grade 7"),
            GradeDef("prep-2", "الصف 2 الإعدادي", "Grade 8"),
            GradeDef("prep-3", "الصف 3 الإعدادي", "Grade 9"),
            GradeDef("secondary-1", "الصف 1 الثانوي", "Grade 10"),
            GradeDef("secondary-2", "الصف 2 الثانوي", "Grade 11"),
            GradeDef("secondary-3", "الصف 3 الثانوي", "Grade 12"),
        )

    private val byKey: Map<String, GradeDef> =
        buildMap {
            grades.forEach { def ->
                put(def.id.lowercase(), def)
                put(def.arabic.lowercase(), def)
                put(def.english.lowercase(), def)
            }
            put("الأول الابتدائي", grades[0])
            put("الثاني الابتدائي", grades[1])
            put("الثالث الابتدائي", grades[2])
            put("الرابع الابتدائي", grades[3])
            put("الخامس الابتدائي", grades[4])
            put("السادس الابتدائي", grades[5])
            put("الأول الإعدادي", grades[6])
            put("الثاني الإعدادي", grades[7])
            put("الثالث الإعدادي", grades[8])
            put("الأول الثانوي", grades[9])
            put("الثاني الثانوي", grades[10])
            put("الثالث الثانوي", grades[11])
        }

    fun resolve(
        gradeIdOrLabel: String?,
        language: AppLanguage,
    ): String {
        val trimmed = gradeIdOrLabel?.trim().orEmpty()
        if (trimmed.isEmpty()) return "—"
        val matched = byKey[trimmed.lowercase()] ?: return trimmed
        return if (language == AppLanguage.Arabic) matched.arabic else matched.english
    }
}

/** Ensures human-readable ST-XXXX / TR-XXXX / SF-XXXX / RCP-XXXX identifiers, never raw UUIDs. */
object PersonCodeFormatter {
    private val uuidRegex =
        Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
    private val cleanCodeRegex = Regex("^(ST|TR|SF|RCP)-[A-Za-z0-9]{1,12}$", RegexOption.IGNORE_CASE)

    fun format(
        prefix: String,
        rawCodeOrId: String?,
    ): String {
        val value = rawCodeOrId?.trim().orEmpty()
        if (value.isEmpty()) return "$prefix-0000"
        if (cleanCodeRegex.matches(value)) return value.uppercase()
        if (!uuidRegex.matches(value) && value.length <= 16) return value
        val numeric = (abs(value.hashCode()) % 9000) + 1000
        return "$prefix-$numeric"
    }
}

/** Currency formatting for EGP / ج.م using minor units (piasters). */
object CurrencyFormatter {
    fun formatMinor(
        minor: Long,
        language: AppLanguage,
    ): String {
        val absolute = abs(minor)
        val whole =
            (absolute / 100)
                .toString()
                .reversed()
                .chunked(3)
                .joinToString(",")
                .reversed()
        val fraction = absolute % 100
        val number =
            buildString {
                if (minor < 0) append('−')
                append(whole)
                if (fraction != 0L) {
                    append('.')
                    append(fraction.toString().padStart(2, '0'))
                }
            }
        val suffix = if (language == AppLanguage.Arabic) "ج.م" else "EGP"
        return "$number $suffix"
    }
}

/** Normalizes Arabic-Indic digits and supports flexible phone matching across modules. */
fun String.normalizeDigitsOnly(): String = map { ch -> ch.digitToIntOrNull()?.digitToChar() ?: ch }.joinToString("")

fun String?.matchesPhoneSearch(query: String): Boolean {
    if (this.isNullOrBlank()) return false
    val normalizedValue = normalizeDigitsOnly()
    val normalizedQuery = query.trim().normalizeDigitsOnly()
    if (normalizedQuery.isEmpty()) return true
    if (normalizedValue.contains(normalizedQuery, ignoreCase = true)) return true
    val compactValue = normalizedValue.filter(Char::isDigit)
    val compactQuery = normalizedQuery.filter(Char::isDigit)
    return compactQuery.isNotEmpty() && compactValue.contains(compactQuery)
}
