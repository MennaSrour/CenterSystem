package center.feature.courses

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import center.ui.components.CenterOneCard
import center.ui.components.CenterOneDropdown
import center.ui.components.CenterOneDropdownOption
import center.ui.components.CenterOneModal
import center.ui.components.CenterOneModalContent
import center.ui.components.CenterOnePrimaryButton
import center.ui.components.CenterOneTextButton
import center.ui.components.LocalCenterOneLogo
import center.ui.localization.AppLanguage
import center.ui.localization.AppStringKey
import center.ui.localization.AppStrings
import center.ui.localization.LocalAppLanguage
import center.ui.text.isolateLtr
import center.ui.theme.CenterOneSpacing

private val TimetableNavy = Color(0xFF1B365D)
private val TimetableGold = Color(0xFFD5A94F)
private val TimetableBorder = Color(0xFFCBD5E1)
private val TimetableAltRow = Color(0xFFF4F7FB)
private val TimetablePeriodBg = Color(0xFFF7F3E8)
private val TimetableInk = Color(0xFF172554)
private val TimetableSubInk = Color(0xFF475569)

@Composable
internal fun WeeklyTimetableDialog(
    state: CoursesState,
    onEvent: (CoursesEvent) -> Unit,
    onClose: () -> Unit,
) {
    val activeLanguage = LocalAppLanguage.current
    val selectedGrade = remember { mutableStateOf<String?>(null) }
    val selectedTrack = remember { mutableStateOf(TimetableTrack.ALL) }
    val outputLanguage = remember { mutableStateOf(activeLanguage) }
    val gradeMenu = remember { mutableStateOf(false) }
    val trackMenu = remember { mutableStateOf(false) }
    val languageMenu = remember { mutableStateOf(false) }
    val timetable = TimetableBuilder.build(state.groups, state.teachers, selectedGrade.value, selectedTrack.value)
    val activeGradeLabel =
        selectedGrade.value?.let { id -> state.grades.firstOrNull { it.id == id }?.label }
            ?: AppStrings.get(AppStringKey.AllGrades, activeLanguage)
    val gradeLabel =
        selectedGrade.value?.let { id ->
            state.grades.firstOrNull { it.id == id }?.let {
                if (outputLanguage.value == AppLanguage.Arabic) it.arabicLabel else it.englishLabel
            }
        } ?: AppStrings.get(AppStringKey.AllGrades, outputLanguage.value)
    val trackLabel = trackLabel(selectedTrack.value, outputLanguage.value)
    CenterOneModal(onDismissRequest = onClose) {
        CenterOneModalContent(
            title = AppStrings.get(AppStringKey.WeeklyTimetable, activeLanguage),
            subtitle = "$gradeLabel • $trackLabel",
            closeLabel = AppStrings.get(AppStringKey.Close, activeLanguage),
            onClose = onClose,
            maxWidth = 1260.dp,
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gradeDropdown: @Composable (Modifier) -> Unit = { mod ->
                    CenterOneDropdown(
                        value = activeGradeLabel,
                        label = AppStrings.get(AppStringKey.GradeSelector, activeLanguage),
                        options =
                            listOf(CenterOneDropdownOption("", AppStrings.get(AppStringKey.AllGrades, activeLanguage))) +
                                state.grades.map { CenterOneDropdownOption(it.id, it.label) },
                        expanded = gradeMenu.value,
                        onExpandedChange = { gradeMenu.value = it },
                        onOptionSelected = {
                            selectedGrade.value = it.ifEmpty { null }
                            gradeMenu.value = false
                        },
                        modifier = mod,
                    )
                }
                val trackDropdown: @Composable (Modifier) -> Unit = { mod ->
                    CenterOneDropdown(
                        value = trackLabel(selectedTrack.value, activeLanguage),
                        label = AppStrings.get(AppStringKey.TrackSelector, activeLanguage),
                        options =
                            listOf(
                                CenterOneDropdownOption("ALL", AppStrings.get(AppStringKey.AllTracks, activeLanguage)),
                                CenterOneDropdownOption("ARABIC", AppStrings.get(AppStringKey.ArabicTrack, activeLanguage)),
                                CenterOneDropdownOption("LANGUAGES", AppStrings.get(AppStringKey.LanguagesTrack, activeLanguage)),
                            ),
                        expanded = trackMenu.value,
                        onExpandedChange = { trackMenu.value = it },
                        onOptionSelected = {
                            selectedTrack.value = TimetableTrack.valueOf(it)
                            trackMenu.value = false
                        },
                        modifier = mod,
                    )
                }
                val langDropdown: @Composable (Modifier) -> Unit = { mod ->
                    CenterOneDropdown(
                        value =
                            AppStrings.get(
                                if (outputLanguage.value == AppLanguage.Arabic) AppStringKey.ArabicRtl else AppStringKey.EnglishLtr,
                                activeLanguage,
                            ),
                        label = AppStrings.get(AppStringKey.TimetableLanguage, activeLanguage),
                        options =
                            listOf(
                                CenterOneDropdownOption("Arabic", AppStrings.get(AppStringKey.ArabicRtl, activeLanguage)),
                                CenterOneDropdownOption("English", AppStrings.get(AppStringKey.EnglishLtr, activeLanguage)),
                            ),
                        expanded = languageMenu.value,
                        onExpandedChange = { languageMenu.value = it },
                        onOptionSelected = {
                            outputLanguage.value = AppLanguage.valueOf(it)
                            languageMenu.value = false
                        },
                        modifier = mod,
                    )
                }
                if (maxWidth >= 720.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        gradeDropdown(Modifier.weight(1f))
                        trackDropdown(Modifier.weight(1f))
                        langDropdown(Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        gradeDropdown(Modifier.fillMaxWidth())
                        trackDropdown(Modifier.fillMaxWidth())
                        langDropdown(Modifier.fillMaxWidth())
                    }
                }
            }
            CompositionLocalProvider(LocalLayoutDirection provides outputLanguage.value.layoutDirection) {
                if (timetable.isEmpty) {
                    CenterOneCard(Modifier.fillMaxWidth()) {
                        Text(
                            AppStrings.get(AppStringKey.TimetableEmpty, outputLanguage.value),
                            Modifier.padding(CenterOneSpacing.Large),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                } else {
                    TimetableGrid(timetable, selectedTrack.value, outputLanguage.value, gradeLabel, trackLabel)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CenterOnePrimaryButton(
                    onClick = { onEvent(CoursesEvent.ExportTimetable(selectedGrade.value, selectedTrack.value, outputLanguage.value)) },
                    modifier = Modifier.weight(1f),
                ) { Text(AppStrings.get(AppStringKey.ExportPdf, activeLanguage)) }
                CenterOnePrimaryButton(
                    onClick = { onEvent(CoursesEvent.PrintTimetable(selectedGrade.value, selectedTrack.value, outputLanguage.value)) },
                    modifier = Modifier.weight(1f),
                ) { Text(AppStrings.get(AppStringKey.Print, activeLanguage)) }
            }
            CenterOneTextButton(onClick = onClose) { Text(AppStrings.get(AppStringKey.Close, activeLanguage)) }
        }
    }
}

@Composable
private fun TimetableGrid(
    timetable: WeeklyTimetable,
    track: TimetableTrack,
    language: AppLanguage,
    gradeLabel: String,
    trackLabel: String,
) {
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
    val fontFamily =
        if (language == AppLanguage.Arabic) {
            MaterialTheme.typography.bodyMedium.fontFamily
        } else {
            FontFamily.SansSerif
        }
    val logo = LocalCenterOneLogo.current
    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = fontFamily),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val minTotalWidth = 1170.dp
            val totalWidth = maxOf(maxWidth, minTotalWidth)
            val timeColumnWidth = 156.dp
            val dayColumnWidth = (totalWidth - timeColumnWidth) / 7f
            Surface(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                shape = RoundedCornerShape(8.dp),
                color = Color.White,
                border = BorderStroke(1.5.dp, TimetableNavy),
            ) {
                Column(Modifier.width(totalWidth)) {
                    // Formal schedule banner
                    Row(
                        Modifier.fillMaxWidth().background(TimetableNavy).padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (logo != null) {
                            Image(
                                painter = logo,
                                contentDescription = null,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Fit,
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                AppStrings.get(AppStringKey.WeeklyTimetable, language),
                                style =
                                    MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = fontFamily,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                color = Color.White,
                            )
                            Text(
                                if (language == AppLanguage.Arabic) "مركز سنتر ون التعليمي" else "Center One Educational Center",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = fontFamily, fontSize = 12.sp),
                                color = Color(0xFFDCE4F0),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF244370),
                            border = BorderStroke(1.dp, TimetableGold.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                "$gradeLabel · $trackLabel",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style =
                                    MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = fontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                color = Color.White,
                            )
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(3.dp).background(TimetableGold))
                    // Header Row
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(TimetableNavy),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .width(timeColumnWidth)
                                .fillMaxHeight()
                                .border(0.5.dp, Color(0xFF33527F))
                                .padding(horizontal = 10.dp, vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                AppStrings.get(AppStringKey.TimeLabel, language),
                                style =
                                    MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = fontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                color = Color.White,
                                textAlign = TextAlign.Center,
                            )
                        }
                        timetable.days.forEach { day ->
                            Box(
                                Modifier
                                    .width(dayColumnWidth)
                                    .fillMaxHeight()
                                    .border(0.5.dp, Color(0xFF33527F))
                                    .padding(horizontal = 8.dp, vertical = 11.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    AppStrings.get(dayKeys.getValue(day), language),
                                    style =
                                        MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = fontFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    // Period Rows
                    timetable.periods.forEachIndexed { index, period ->
                        val rowBg = if (index % 2 == 0) Color.White else TimetableAltRow
                        Row(
                            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                Modifier
                                    .width(timeColumnWidth)
                                    .fillMaxHeight()
                                    .background(TimetablePeriodBg)
                                    .border(0.5.dp, TimetableBorder)
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    AppStrings.get(AppStringKey.PeriodNumber, language, period.number.toString()),
                                    style =
                                        MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = fontFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    color = TimetableNavy,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    "${formatTime(period.startMinute, language)} – ${formatTime(period.endMinute, language)}".isolateLtr(),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = fontFamily, fontSize = 12.sp),
                                    color = TimetableInk,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            timetable.days.forEach { day ->
                                val cellLessons = period.lessonsByDay[day].orEmpty()
                                Column(
                                    Modifier
                                        .width(dayColumnWidth)
                                        .fillMaxHeight()
                                        .background(rowBg)
                                        .border(0.5.dp, TimetableBorder)
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    cellLessons.forEachIndexed { lessonIndex, lesson ->
                                        if (lessonIndex > 0) {
                                            HorizontalDivider(color = TimetableBorder.copy(alpha = 0.8f))
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                lesson.subject,
                                                style =
                                                    MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = fontFamily,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                color = TimetableInk,
                                            )
                                            Text(
                                                lesson.teacher,
                                                style =
                                                    MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = fontFamily,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Normal,
                                                    ),
                                                color = TimetableSubInk,
                                            )
                                            if (track == TimetableTrack.ALL) {
                                                val (badgeBg, badgeInk) = trackBadgeColors(lesson.lessonType)
                                                Box(
                                                    Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(badgeBg)
                                                        .border(0.5.dp, badgeInk.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                                ) {
                                                    Text(
                                                        lessonTrackLabel(lesson.lessonType, language),
                                                        style =
                                                            MaterialTheme.typography.labelSmall.copy(
                                                                fontFamily = fontFamily,
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                            ),
                                                        color = badgeInk,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun trackBadgeColors(type: CourseLessonType): Pair<Color, Color> =
    when (type) {
        CourseLessonType.Arabic -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        CourseLessonType.Languages -> Color(0xFFE0E7FF) to Color(0xFF3730A3)
        CourseLessonType.Mixed -> Color(0xFFCCFBF1) to Color(0xFF115E59)
        CourseLessonType.Private -> Color(0xFFFCE7F3) to Color(0xFF9D174D)
    }

private fun formatTime(
    minutes: Int,
    language: AppLanguage,
): String {
    val hour = minutes / 60
    val minute = minutes % 60
    val hour12 = (hour % 12).let { if (it == 0) 12 else it }
    val suffix =
        if (language == AppLanguage.Arabic) {
            if (hour < 12) {
                "ص"
            } else {
                "م"
            }
        } else if (hour < 12) {
            "AM"
        } else {
            "PM"
        }
    return "$hour12:${minute.toString().padStart(2, '0')} $suffix"
}

fun trackLabel(
    track: TimetableTrack,
    language: AppLanguage,
): String =
    when (track) {
        TimetableTrack.ALL -> AppStrings.get(AppStringKey.AllTracks, language)
        TimetableTrack.ARABIC -> AppStrings.get(AppStringKey.ArabicTrack, language)
        TimetableTrack.LANGUAGES -> AppStrings.get(AppStringKey.LanguagesTrack, language)
    }

fun lessonTrackLabel(
    type: CourseLessonType,
    language: AppLanguage,
): String =
    when (type) {
        CourseLessonType.Arabic -> AppStrings.get(AppStringKey.Arabic, language)
        CourseLessonType.Languages -> AppStrings.get(AppStringKey.Languages, language)
        CourseLessonType.Mixed -> AppStrings.get(AppStringKey.Mixed, language)
        CourseLessonType.Private -> AppStrings.get(AppStringKey.Private, language)
    }
