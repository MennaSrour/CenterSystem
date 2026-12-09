package center.ui.localization

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PrintLocalizationHelpersTest {
    @Test
    fun resolvesGradeIdsAndAliasesInBothLanguages() {
        assertEquals("الصف 1 الابتدائي", GradeLabelResolver.resolve("primary-1", AppLanguage.Arabic))
        assertEquals("Grade 1", GradeLabelResolver.resolve("primary-1", AppLanguage.English))
        assertEquals("الصف 3 الثانوي", GradeLabelResolver.resolve("secondary-3", AppLanguage.Arabic))
        assertEquals("Grade 12", GradeLabelResolver.resolve("secondary-3", AppLanguage.English))
        assertEquals("Grade 12", GradeLabelResolver.resolve("الثالث الثانوي", AppLanguage.English))
    }

    @Test
    fun formatsPersonCodesAndEliminatesRawUuids() {
        assertEquals("ST-1024", PersonCodeFormatter.format("ST", "st-1024"))
        assertEquals("TR-1001", PersonCodeFormatter.format("TR", "TR-1001"))
        val formattedUuid = PersonCodeFormatter.format("ST", "550e8400-e29b-41d4-a716-446655440000")
        assertTrue(formattedUuid.matches(Regex("^ST-\\d{4}$")))
        val receiptCode = PersonCodeFormatter.format("RCP", "550e8400-e29b-41d4-a716-446655440000")
        assertTrue(receiptCode.matches(Regex("^RCP-\\d{4}$")))
    }

    @Test
    fun formatsCurrencyWithSeparatorsAndNegativeValues() {
        assertEquals("1,250 ج.م", CurrencyFormatter.formatMinor(125_000, AppLanguage.Arabic))
        assertEquals("1,250.50 EGP", CurrencyFormatter.formatMinor(125_050, AppLanguage.English))
        assertEquals("−450.25 EGP", CurrencyFormatter.formatMinor(-45_025, AppLanguage.English))
        assertEquals("0 ج.م", CurrencyFormatter.formatMinor(0, AppLanguage.Arabic))
    }

    @Test
    fun phoneSearchHandlesSpacesAndArabicIndicDigits() {
        assertTrue("+20 11 7845 2091".matchesPhoneSearch("01178452091"))
        assertTrue("+20 11 7845 2091".matchesPhoneSearch("٧٨٤٥ ٢٠٩١"))
        assertTrue("01012345678".matchesPhoneSearch("٠١٠١٢٣"))
        assertFalse("01012345678".matchesPhoneSearch("012999"))
    }
}
