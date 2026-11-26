package com.example

import com.example.ai.AiEventParser
import com.example.domain.SmartEventParser
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventAlertRule
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartEventParserTest {

    private val today = AppDate(2026, 11, 18) // Wednesday
    private val selected = AppDate(2026, 11, 20)
    private val fixedNow = AppTime(10, 15)

    @Test
    fun birthdayAutomaticallyBecomesAllDayEvent() {
        val draft = SmartEventParser.parse("Compleanno di Marco 24 novembre", selected, today, fixedNow)
        assertNotNull(draft)
        assertEquals(EventCategory.BIRTHDAY, draft!!.category)
        assertTrue(draft.allDay)
        assertNull(draft.startTime)
        assertNull(draft.endTime)
        assertEquals(AppDate(2026, 11, 24), draft.startDate)
        assertEquals(AppDate(2026, 11, 24), draft.endDate)
    }

    @Test
    fun birthdayTypoColpeannoStillBecomesAllDayBirthday() {
        val draft = SmartEventParser.parse("colpeanno di Giulia alle 16", selected, today, fixedNow)
        assertNotNull(draft)
        assertEquals(EventCategory.BIRTHDAY, draft!!.category)
        assertTrue(draft.allDay)
        assertNull(draft.startTime)
    }

    @Test
    fun timedRangeDalleAlleStretchesDuration() {
        val draft = SmartEventParser.parse(
            "Verifica di matematica dalle 9:00 alle 11:30",
            selected,
            today,
            fixedNow
        )
        assertNotNull(draft)
        assertEquals(EventCategory.EXAM, draft!!.category)
        assertFalse(draft.allDay)
        assertEquals("09:00", draft.startTime?.formatHHmm())
        assertEquals("11:30", draft.endTime?.formatHHmm())
    }

    @Test
    fun multiDayRangeDalAlSpansMultipleDays() {
        val draft = SmartEventParser.parse(
            "Gita scolastica dal 20 al 24 novembre",
            selected,
            today,
            fixedNow
        )
        assertNotNull(draft)
        assertTrue(draft!!.isMultiDay)
        assertTrue(draft.allDay)
        assertEquals(AppDate(2026, 11, 20), draft.startDate)
        assertEquals(AppDate(2026, 11, 24), draft.endDate)
    }

    @Test
    fun recurringEveryWednesdayThreeTimesGeneratesThreeOccurrences() {
        val drafts = SmartEventParser.parseMany(
            "Palestra ogni mercoledì alle 18 per 3 volte",
            selected,
            today,
            fixedNow
        )
        assertEquals(3, drafts.size)
        assertEquals(AppDate(2026, 11, 18), drafts[0].startDate)
        assertEquals(AppDate(2026, 11, 25), drafts[1].startDate)
        assertEquals(AppDate(2026, 12, 2), drafts[2].startDate)
        assertEquals("18:00", drafts[0].startTime?.formatHHmm())
        assertTrue(drafts[0].recurrenceLabel?.contains("1/3") == true)
    }

    @Test
    fun recurringEveryDayAndEveryMonthWorkCorrectly() {
        val daily = SmartEventParser.parseMany("Ripasso inglese ogni giorno per 3 volte", selected, today, fixedNow)
        assertEquals(3, daily.size)
        assertEquals(selected, daily[0].startDate)
        assertEquals(selected.plusDays(1), daily[1].startDate)
        assertEquals(selected.plusDays(2), daily[2].startDate)

        val monthly = SmartEventParser.parseMany("Pagamento mensa ogni mese per 3 volte", selected, today, fixedNow)
        assertEquals(3, monthly.size)
        assertEquals(AppDate(2026, 11, 20), monthly[0].startDate)
        assertEquals(AppDate(2026, 12, 20), monthly[1].startDate)
        assertEquals(AppDate(2027, 1, 20), monthly[2].startDate)
    }

    @Test
    fun multipleEventsInOneLineAreParsedTogether() {
        val drafts = SmartEventParser.parseMany(
            "Verifica di fisica domani dalle 9 alle 11; Compito di storia sabato; Compleanno di Luca 25/11",
            selected,
            today,
            fixedNow
        )
        assertEquals(3, drafts.size)
        assertEquals(EventCategory.EXAM, drafts[0].category)
        assertEquals(EventCategory.HOMEWORK, drafts[1].category)
        assertEquals(EventCategory.BIRTHDAY, drafts[2].category)
        assertTrue(drafts[2].allDay)
    }

    @Test
    fun naturalItalianDurationAndPartOfDaySupported() {
        val draft = SmartEventParser.parse(
            "Ripetizioni alle 4 di pomeriggio per 2 ore",
            selected,
            today,
            fixedNow
        )
        assertNotNull(draft)
        assertEquals("16:00", draft!!.startTime?.formatHHmm())
        assertEquals("18:00", draft.endTime?.formatHHmm())
    }

    @Test
    fun relativeTimePhrasesResolveAccuratelyAndCleanTitle() {
        val oneMinWord = SmartEventParser.parse("tra un minuto acqua", selected, today, fixedNow)
        assertNotNull(oneMinWord)
        assertEquals(today, oneMinWord!!.startDate)
        assertEquals("10:16", oneMinWord.startTime?.formatHHmm())
        assertEquals("Acqua", oneMinWord.title)

        val oneMinNum = SmartEventParser.parse("tra 1 minuti prendere pillola", selected, today, fixedNow)
        assertNotNull(oneMinNum)
        assertEquals("10:16", oneMinNum!!.startTime?.formatHHmm())
        assertEquals("Prendere pillola", oneMinNum.title)

        val halfHour = SmartEventParser.parse("tra mezz'ora uscita", selected, today, fixedNow)
        assertNotNull(halfHour)
        assertEquals("10:45", halfHour!!.startTime?.formatHHmm())
        assertEquals("Uscita", halfHour.title)

        val oneHour = SmartEventParser.parse("tra un'ora dentista", selected, today, fixedNow)
        assertNotNull(oneHour)
        assertEquals("11:15", oneHour!!.startTime?.formatHHmm())
        assertEquals("Dentista", oneHour.title)

        val thirtyMins = SmartEventParser.parse("pausa caffè tra 30 minuti", selected, today, fixedNow)
        assertNotNull(thirtyMins)
        assertEquals("10:45", thirtyMins!!.startTime?.formatHHmm())
        assertEquals("Pausa caffè", thirtyMins.title)

        // Midnight carryover when adding 30 minutes at 23:45
        val midnightRoll = SmartEventParser.parse("tra 30 minuti chiamare casa", selected, today, AppTime(23, 45))
        assertNotNull(midnightRoll)
        assertEquals(today.plusDays(1), midnightRoll!!.startDate)
        assertEquals("00:15", midnightRoll.startTime?.formatHHmm())
        assertEquals("Chiamare casa", midnightRoll.title)
    }

    @Test
    fun relativeDaysWithItalianNumberWordsStripTimeFromTitle() {
        val draft = SmartEventParser.parse("tra tre giorni bere nonna", selected, today, fixedNow)
        assertNotNull(draft)
        assertEquals(today.plusDays(3), draft!!.startDate)
        assertEquals(today.plusDays(3), draft.endDate)
        assertEquals("Bere nonna", draft.title)

        val timedIn5Days = SmartEventParser.parse("tra 5 giorni alle 18 cena", selected, today, fixedNow)
        assertNotNull(timedIn5Days)
        assertEquals(today.plusDays(5), timedIn5Days!!.startDate)
        assertEquals("18:00", timedIn5Days.startTime?.formatHHmm())
        assertFalse(timedIn5Days.allDay)
        assertEquals("Cena", timedIn5Days.title)
    }

    @Test
    fun customAlertRulesEncodeDecodeAndSummarizeCorrectly() {
        val rules = listOf(
            EventAlertRule.DaysBefore(days = 2, time = AppTime(17, 45)),
            EventAlertRule.MinutesBefore(minutes = 15),
            EventAlertRule.ExactDateTime(date = AppDate(2026, 11, 22), time = AppTime(9, 10))
        )
        val encoded = EventAlertRule.encodeList(rules)
        assertNotNull(encoded)
        val decoded = EventAlertRule.decodeList(encoded)
        assertEquals(rules, decoded)

        assertEquals("NONE", EventAlertRule.encodeList(emptyList()))
        assertEquals(emptyList<EventAlertRule>(), EventAlertRule.decodeList("NONE"))
        assertNull(EventAlertRule.decodeList(null))

        val eventWithCustom = CalendarEvent(
            id = "e1",
            title = "Test",
            category = EventCategory.GENERAL.name,
            customAlerts = encoded
        )
        val summary = eventWithCustom.effectiveAlertSummary(SchoolScheduleSettings.defaultForUser("u1"))
        assertTrue(summary.contains("17:45"))
        assertTrue(summary.contains("15 min"))
        assertTrue(summary.contains("09:10"))
    }

    @Test
    fun defaultSchoolScheduleMatchesExactRequirements() {
        val schedule = SchoolScheduleSettings.defaultForUser("test_uid")
        assertTrue(schedule.monEnabled)
        assertEquals("08:15", schedule.monStart)
        assertEquals("13:20", schedule.monEnd)

        assertTrue(schedule.tueEnabled)
        assertEquals("08:15", schedule.tueStart)
        assertEquals("14:15", schedule.tueEnd)

        assertTrue(schedule.wedEnabled)
        assertEquals("08:15", schedule.wedStart)
        assertEquals("14:15", schedule.wedEnd)

        assertTrue(schedule.thuEnabled)
        assertEquals("08:15", schedule.thuStart)
        assertEquals("13:20", schedule.thuEnd)

        assertTrue(schedule.friEnabled)
        assertEquals("08:15", schedule.friStart)
        assertEquals("12:15", schedule.friEnd)

        assertFalse(schedule.satEnabled)
        assertFalse(schedule.sunEnabled)
    }

    @Test
    fun notificationDefaultsCanBeCustomizedPerCategoryAndReset() {
        var settings = SchoolScheduleSettings.defaultForUser("test_uid")
        assertEquals(listOf(7, 3, 1), settings.examNotifyDaysList())
        assertEquals(listOf(1), settings.homeworkNotifyDaysList())
        assertEquals(listOf(0), settings.birthdayNotifyDaysList())
        assertEquals(listOf(0), settings.generalNotifyDaysList())
        assertEquals(30L, settings.generalTimedMinutesBefore)

        // Toggle birthday 1 day before and change birthday notification time to 09:00
        settings = settings
            .toggleCategoryDay(EventCategory.BIRTHDAY, 1)
            .withCategoryTime(EventCategory.BIRTHDAY, 9, 0)
            .toggleCategoryDay(EventCategory.EXAM, 14)
            .copy(generalTimedMinutesBefore = 60L)

        assertEquals(listOf(1, 0), settings.birthdayNotifyDaysList())
        assertEquals("09:00", settings.notifyTimeFor(EventCategory.BIRTHDAY).formatHHmm())
        assertEquals(listOf(14, 7, 3, 1), settings.examNotifyDaysList())
        assertEquals(60L, settings.generalTimedMinutesBefore)
        assertTrue(settings.reminderSummaryFor(EventCategory.BIRTHDAY).contains("09:00"))
        assertTrue(settings.reminderSummaryFor(EventCategory.GENERAL, allDay = false).contains("-1 ora"))

        // Reset only notification defaults preserves school schedule edits
        val customMon = settings.copy(monEnd = "14:00").resetNotificationDefaults()
        assertEquals("14:00", customMon.monEnd)
        assertEquals(listOf(7, 3, 1), customMon.examNotifyDaysList())
        assertEquals(listOf(0), customMon.birthdayNotifyDaysList())
        assertEquals(30L, customMon.generalTimedMinutesBefore)
    }

    @Test
    fun examKeywordsRecognizeVerifiInterrogazioneAndInterro() {
        val verifi = SmartEventParser.parse("Verifi di chimica lunedì", selected, today, fixedNow)
        assertNotNull(verifi)
        assertEquals(EventCategory.EXAM, verifi!!.category)

        val interrogazione = SmartEventParser.parse("Interrogazione di storia giovedì alle 10", selected, today, fixedNow)
        assertNotNull(interrogazione)
        assertEquals(EventCategory.EXAM, interrogazione!!.category)
        assertEquals("10:00", interrogazione.startTime?.formatHHmm())
        assertNull(interrogazione.endTime)

        val interro = SmartEventParser.parse("Interro inglese venerdì", selected, today, fixedNow)
        assertNotNull(interro)
        assertEquals(EventCategory.EXAM, interro!!.category)
        assertEquals(AppDate(2026, 11, 20), interro.startDate)
    }

    @Test
    fun fuzzyMonthsAndWeekdaysHandleGrammarMistakesWithoutDateErrors() {
        val typoMonth = SmartEventParser.parse("Dentista 24 novembbre alle 17", selected, today, fixedNow)
        assertNotNull(typoMonth)
        assertEquals(AppDate(2026, 11, 24), typoMonth!!.startDate)
        assertEquals("17:00", typoMonth.startTime?.formatHHmm())
        assertNull(typoMonth.endTime)

        val typoMonthRange = SmartEventParser.parse("Viaggio dal 20 al 24 novembbre", selected, today, fixedNow)
        assertNotNull(typoMonthRange)
        assertEquals(AppDate(2026, 11, 20), typoMonthRange!!.startDate)
        assertEquals(AppDate(2026, 11, 24), typoMonthRange.endDate)

        val typoWeekday = SmartEventParser.parse("Palestra venedri alle 18", selected, today, fixedNow)
        assertNotNull(typoWeekday)
        assertEquals(AppDate(2026, 11, 20), typoWeekday!!.startDate)
        assertEquals("18:00", typoWeekday.startTime?.formatHHmm())
        assertNull(typoWeekday.endTime)

        val recurringTypo = SmartEventParser.parseMany("Basket ogni mercoeldi alle 17 per 3 volte", selected, today, fixedNow)
        assertEquals(3, recurringTypo.size)
        assertEquals(AppDate(2026, 11, 18), recurringTypo[0].startDate)
        assertEquals(AppDate(2026, 11, 25), recurringTypo[1].startDate)

        // Person names near month/weekday spellings (Marco ~ marzo, Domenico ~ domenica) must not corrupt dates or titles
        val marcoBirthday = SmartEventParser.parse("Compleanno di Marco 24 novembbre", selected, today, fixedNow)
        assertNotNull(marcoBirthday)
        assertEquals(EventCategory.BIRTHDAY, marcoBirthday!!.category)
        assertEquals(AppDate(2026, 11, 24), marcoBirthday.startDate)
        assertTrue(marcoBirthday.title.contains("Marco", ignoreCase = true))

        val domenicoBirthday = SmartEventParser.parse("Compleanno di Domenico venedri", selected, today, fixedNow)
        assertNotNull(domenicoBirthday)
        assertEquals(EventCategory.BIRTHDAY, domenicoBirthday!!.category)
        assertEquals(AppDate(2026, 11, 20), domenicoBirthday.startDate)
        assertTrue(domenicoBirthday.title.contains("Domenico", ignoreCase = true))
    }

    @Test
    fun singleTimeStaysFixedWithoutDefaultOneHourEndTime() {
        val fixedAt17 = SmartEventParser.parse("Dentista alle 17", selected, today, fixedNow)
        assertNotNull(fixedAt17)
        assertFalse(fixedAt17!!.allDay)
        assertEquals("17:00", fixedAt17.startTime?.formatHHmm())
        assertNull(fixedAt17.endTime)

        val relativeFixed = SmartEventParser.parse("tra mezz'ora pausa", selected, today, fixedNow)
        assertNotNull(relativeFixed)
        assertEquals("10:45", relativeFixed!!.startTime?.formatHHmm())
        assertNull(relativeFixed.endTime)

        val explicitRange = SmartEventParser.parse("Allenamento dalle 17 alle 18:30", selected, today, fixedNow)
        assertNotNull(explicitRange)
        assertEquals("17:00", explicitRange!!.startTime?.formatHHmm())
        assertEquals("18:30", explicitRange.endTime?.formatHHmm())

        val explicitDuration = SmartEventParser.parse("Studio alle 17 per 2 ore", selected, today, fixedNow)
        assertNotNull(explicitDuration)
        assertEquals("17:00", explicitDuration!!.startTime?.formatHHmm())
        assertEquals("19:00", explicitDuration.endTime?.formatHHmm())
    }

    @Test
    fun skipSchoolPhrasesTurnOffSchoolAndCheckInOnlyForMatchingDates() {
        val tomorrowSkip = SmartEventParser.parse("domani a casa da scuola", selected, today, fixedNow)
        assertNotNull(tomorrowSkip)
        assertTrue(tomorrowSkip!!.turnsOffSchoolForDay)
        assertTrue(tomorrowSkip.allDay)
        assertNull(tomorrowSkip.startTime)
        assertEquals(today.plusDays(1), tomorrowSkip.startDate)
        assertEquals(today.plusDays(1), tomorrowSkip.endDate)

        val fridaySkip = SmartEventParser.parse("venerdì niente scuola", selected, today, fixedNow)
        assertNotNull(fridaySkip)
        assertTrue(fridaySkip!!.turnsOffSchoolForDay)
        assertEquals(AppDate(2026, 11, 20), fridaySkip.startDate)

        val rangeSkip = SmartEventParser.parse("dal 23 al 25 novembre non vado a scuola", selected, today, fixedNow)
        assertNotNull(rangeSkip)
        assertTrue(rangeSkip!!.turnsOffSchoolForDay)
        assertEquals(AppDate(2026, 11, 23), rangeSkip.startDate)
        assertEquals(AppDate(2026, 11, 25), rangeSkip.endDate)

        val afterSchoolExam = SmartEventParser.parse("verifica di matematica dopo scuola", selected, today, fixedNow)
        assertNotNull(afterSchoolExam)
        assertFalse(afterSchoolExam!!.turnsOffSchoolForDay)

        var schedule = SchoolScheduleSettings.defaultForUser("u1")
        val tomorrow = today.plusDays(1) // Thursday
        val nextThursday = tomorrow.plusDays(7)
        assertTrue(schedule.effectiveDaySchedule(tomorrow).enabled)
        assertTrue(schedule.shouldSendCheckInOn(tomorrow))

        schedule = schedule.addSkippedSchoolRange(tomorrow, tomorrow, today)
        assertTrue(schedule.isSchoolSkippedOn(tomorrow))
        assertFalse(schedule.effectiveDaySchedule(tomorrow).enabled)
        assertFalse(schedule.shouldSendCheckInOn(tomorrow))
        // Recurring weekday template remains active for next week
        assertTrue(schedule.daySchedule(tomorrow.dayOfWeek()).enabled)
        assertTrue(schedule.effectiveDaySchedule(nextThursday).enabled)
        assertTrue(schedule.shouldSendCheckInOn(nextThursday))

        schedule = schedule.removeSkippedSchoolDate(tomorrow, today)
        assertFalse(schedule.isSchoolSkippedOn(tomorrow))
        assertTrue(schedule.shouldSendCheckInOn(tomorrow))
    }

    @Test
    fun customTimedNotificationFormatsArbitraryMinutesAndHours() {
        assertEquals("-45 min", SchoolScheduleSettings.formatTimedMinutesShort(45L))
        assertEquals("-1h 30m", SchoolScheduleSettings.formatTimedMinutesShort(90L))
        assertEquals("-3 ore", SchoolScheduleSettings.formatTimedMinutesShort(180L))
        assertEquals("-1 giorno", SchoolScheduleSettings.formatTimedMinutesShort(1440L))
        assertEquals("all'ora esatta", SchoolScheduleSettings.formatTimedMinutesShort(0L))
        assertEquals("disattivato", SchoolScheduleSettings.formatTimedMinutesShort(-1L))
    }

    @Test
    fun unlimitedDateAlertRulesSupportMultipleTimesSameDayEditDeleteAndReset() {
        var schedule = SchoolScheduleSettings.defaultForUser("test_uid")
        // Initially falls back to legacy exam defaults: 7, 3, 1 days at 15:30
        val initialExamRules = schedule.effectiveDateAlertRules(EventCategory.EXAM)
        assertEquals(3, initialExamRules.size)
        assertEquals(listOf(7, 3, 1), initialExamRules.map { it.days })

        // Add multiple alerts on the same day (-1g) with different times, plus >30 days (45 days)
        schedule = schedule
            .addDateAlertRule(EventCategory.EXAM, days = 1, time = AppTime(8, 0))
            .addDateAlertRule(EventCategory.EXAM, days = 1, time = AppTime(21, 15))
            .addDateAlertRule(EventCategory.EXAM, days = 45, time = AppTime(9, 30))

        val afterAdd = schedule.effectiveDateAlertRules(EventCategory.EXAM)
        assertEquals(6, afterAdd.size)
        assertTrue(afterAdd.any { it.days == 45 && it.time == AppTime(9, 30) })
        assertEquals(3, afterAdd.count { it.days == 1 }) // 08:00, 15:30, 21:15 on same day -1g!

        // Edit one rule individually without overwriting the others
        val idxToEdit = afterAdd.indexOfFirst { it.days == 1 && it.time == AppTime(21, 15) }
        assertTrue(idxToEdit >= 0)
        schedule = schedule.updateDateAlertRuleAt(EventCategory.EXAM, idxToEdit, days = 2, time = AppTime(19, 45))
        val afterEdit = schedule.effectiveDateAlertRules(EventCategory.EXAM)
        assertTrue(afterEdit.any { it.days == 2 && it.time == AppTime(19, 45) })
        assertFalse(afterEdit.any { it.days == 1 && it.time == AppTime(21, 15) })
        assertEquals(6, afterEdit.size)

        // Delete a rule individually
        val idxToRemove = afterEdit.indexOfFirst { it.days == 45 }
        schedule = schedule.removeDateAlertRuleAt(EventCategory.EXAM, idxToRemove)
        assertEquals(5, schedule.effectiveDateAlertRules(EventCategory.EXAM).size)

        // Clearing all alerts produces explicit "NONE" (0 effective rules, does NOT fall back to legacy!)
        val cleared = schedule.clearCategoryDays(EventCategory.EXAM)
        assertEquals("NONE", cleared.examAlertRules)
        assertTrue(cleared.effectiveDateAlertRules(EventCategory.EXAM).isEmpty())
        assertTrue(cleared.effectiveAlertRulesFor(EventCategory.EXAM, allDay = true).isEmpty())

        // Reset restores defaults cleanly
        val reset = cleared.resetNotificationDefaults()
        assertEquals("", reset.examAlertRules)
        assertEquals(listOf(7, 3, 1), reset.effectiveDateAlertRules(EventCategory.EXAM).map { it.days })
    }

    @Test
    fun unlimitedTimedAlertRulesSupportManyOffsetsEditDeleteAndSchedulerSpecs() {
        var schedule = SchoolScheduleSettings.defaultForUser("test_uid")
        assertEquals(listOf(30), schedule.effectiveTimedAlertRules().map { it.minutes })

        // Add many timed pre-alerts (including >1 day before, e.g. 2 days = 2880m, 2h = 120m, exact = 0m)
        schedule = schedule
            .addTimedAlertRule(2880)
            .addTimedAlertRule(120)
            .addTimedAlertRule(10)
            .addTimedAlertRule(0)

        val rules = schedule.effectiveTimedAlertRules()
        assertEquals(listOf(2880, 120, 30, 10, 0), rules.map { it.minutes })
        assertEquals("5 avvisi", schedule.timedSummaryShortForPill())

        // Edit and remove single timed rule
        schedule = schedule.updateTimedAlertRuleAt(1, 90) // 120m -> 90m
        assertEquals(listOf(2880, 90, 30, 10, 0), schedule.effectiveTimedAlertRules().map { it.minutes })
        schedule = schedule.removeTimedAlertRuleAt(0) // remove 2880m
        assertEquals(listOf(90, 30, 10, 0), schedule.effectiveTimedAlertRules().map { it.minutes })

        // Verify SchoolReminderScheduler generates distinct specs for multi-rule timed & same-day exam alerts
        schedule = schedule
            .addDateAlertRule(EventCategory.EXAM, days = 1, time = AppTime(20, 0))
            .withTimedAlertRules(
                listOf(
                    EventAlertRule.MinutesBefore(90),
                    EventAlertRule.MinutesBefore(30),
                    EventAlertRule.MinutesBefore(0)
                )
            )

        val examDate = AppDate(2026, 11, 25)
        val timedDate = AppDate(2026, 11, 24)
        val events = listOf(
            CalendarEvent(
                id = "exam1",
                title = "Verifica Latino",
                category = EventCategory.EXAM.name,
                startDate = examDate.toIsoString(),
                endDate = examDate.toIsoString(),
                allDay = true
            ),
            CalendarEvent(
                id = "dentist1",
                title = "Dentista",
                category = EventCategory.GENERAL.name,
                startDate = timedDate.toIsoString(),
                endDate = timedDate.toIsoString(),
                allDay = false,
                startTime = "16:00"
            )
        )
        val nowMillis = today.toCalendar(8, 0).timeInMillis
        val specs = com.example.notifications.SchoolReminderScheduler.buildAlarmSpecs(
            events = events,
            schedule = schedule,
            now = nowMillis,
            today = today
        )
        val examSpecs = specs.filter {
            it.targetDate == examDate.toIsoString() &&
                it.channelId == com.example.notifications.NotificationHelper.CHANNEL_EXAM
        }
        val timedSpecs = specs.filter {
            it.targetDate == timedDate.toIsoString() &&
                it.channelId == com.example.notifications.NotificationHelper.CHANNEL_EVENTS
        }
        assertEquals(4, examSpecs.size)
        assertEquals(3, timedSpecs.size) // -90m, -30m, 0m
        assertEquals(specs.size, specs.map { it.requestCode }.distinct().size)
    }

    @Test
    fun alarmSchedulerEnforcesMaxScheduledAlarmsCapSafely() {
        var schedule = SchoolScheduleSettings.defaultForUser("test_uid")
        // Configure 15 pre-alert rules for exams
        val manyRules = (0..14).map { EventAlertRule.DaysBefore(it + 1, AppTime(10, it)) }
        schedule = schedule.withDateAlertRules(EventCategory.EXAM, manyRules)

        // Create 25 future exam events => 25 * 15 = 375 + check-ins > MAX_SCHEDULED_ALARMS (250)
        val events = (1..25).map { idx ->
            val d = today.plusDays(20 + idx)
            CalendarEvent(
                id = "e_$idx",
                title = "Verifica $idx",
                category = EventCategory.EXAM.name,
                startDate = d.toIsoString(),
                endDate = d.toIsoString(),
                allDay = true
            )
        }
        val nowMillis = today.toCalendar(8, 0).timeInMillis
        val specs = com.example.notifications.SchoolReminderScheduler.buildAlarmSpecs(
            events = events,
            schedule = schedule,
            now = nowMillis,
            today = today
        )
        assertEquals(com.example.notifications.SchoolReminderScheduler.MAX_SCHEDULED_ALARMS, specs.size)
        assertTrue(specs.zipWithNext().all { (a, b) -> a.triggerAtMillis <= b.triggerAtMillis })
    }

    @Test
    fun offlineEngineResolvesAfterSchoolAndBeforeSchoolUsingRealSchedule() {
        val schedule = SchoolScheduleSettings.defaultForUser("test_uid")
        // today = Wed 2026-11-18 -> wedEnd = 14:15; Friday 2026-11-20 -> friEnd = 12:15, friStart = 08:15
        val wedDentist = SmartEventParser.parse("Dentista oggi dopo scuola", selected, today, fixedNow, schedule)
        assertNotNull(wedDentist)
        assertFalse(wedDentist!!.allDay)
        assertEquals(today, wedDentist.startDate)
        assertEquals("14:15", wedDentist.startTime?.formatHHmm())
        assertEquals("Dentista", wedDentist.title)

        val friDentist = SmartEventParser.parse("Allenamento venerdì all'uscita", selected, today, fixedNow, schedule)
        assertNotNull(friDentist)
        assertEquals(AppDate(2026, 11, 20), friDentist!!.startDate)
        assertEquals("12:15", friDentist.startTime?.formatHHmm())
        assertEquals("Allenamento", friDentist.title)

        val thuBefore = SmartEventParser.parse("Ripasso prima di scuola giovedì", selected, today, fixedNow, schedule)
        assertNotNull(thuBefore)
        assertEquals(AppDate(2026, 11, 19), thuBefore!!.startDate)
        assertEquals("08:15", thuBefore.startTime?.formatHHmm())
        assertEquals(EventCategory.HOMEWORK, thuBefore.category)
        assertEquals("Ripasso", thuBefore.title)
    }

    @Test
    fun offlineEngineHandlesExpandedItalianPhrasesAndTypos() {
        val stamattina = SmartEventParser.parse("Stamattina studio fisica", selected, today, fixedNow)
        assertNotNull(stamattina)
        assertEquals(today, stamattina!!.startDate)
        assertEquals("09:00", stamattina.startTime?.formatHHmm())

        val stasera = SmartEventParser.parse("Stasera compleanno di Sara", selected, today, fixedNow)
        assertNotNull(stasera)
        assertEquals(EventCategory.BIRTHDAY, stasera!!.category)
        assertEquals(today, stasera.startDate)
        assertTrue(stasera.allDay)

        val quarter = SmartEventParser.parse("Tra un quarto d'ora pausa", selected, today, fixedNow)
        assertNotNull(quarter)
        assertEquals("10:30", quarter!!.startTime?.formatHHmm())
        assertEquals("Pausa", quarter.title)

        val compactHm = SmartEventParser.parse("Tra 1h30 rientro", selected, today, fixedNow)
        assertNotNull(compactHm)
        assertEquals("11:45", compactHm!!.startTime?.formatHHmm())

        val typoCommand = SmartEventParser.parse("Ricordami di compitto fisica domni alle 16", selected, today, fixedNow)
        assertNotNull(typoCommand)
        assertEquals(today.plusDays(1), typoCommand!!.startDate)
        assertEquals("16:00", typoCommand.startTime?.formatHHmm())
        assertEquals(EventCategory.HOMEWORK, typoCommand.category)
        assertTrue(typoCommand.title.startsWith("Compito"))
    }

    @Test
    fun hybridRouterFastPathsClearInputAndDetectsComplexProse() {
        val clearDrafts = SmartEventParser.parseMany("Verifica matematica lunedì alle 9", selected, today, fixedNow)
        assertFalse(SmartEventParser.needsCloudAiRefinement("Verifica matematica lunedì alle 9", clearDrafts))

        val complexText = "Devo studiare filosofia forse verso fine mese oppure quando finisco il progetto di scienze"
        val complexDrafts = SmartEventParser.parseMany(complexText, selected, today, fixedNow)
        assertTrue(SmartEventParser.needsCloudAiRefinement(complexText, complexDrafts))
    }

    @Test
    fun aiEventParserWorksImmediatelyOfflineWithoutNetwork() = runBlocking {
        val schedule = SchoolScheduleSettings.defaultForUser("test_uid")
        val result = AiEventParser.parseWithAi(
            rawInput = "Dentista venerdì dopo scuola",
            selectedDate = selected,
            today = today,
            nowTime = fixedNow,
            schedule = schedule,
            isOnline = false
        )
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertTrue(parsed.isOffline)
        assertEquals(1, parsed.drafts.size)
        assertEquals("12:15", parsed.drafts.first().startTime?.formatHHmm())

        val prompt = AiEventParser.buildPrompt("Verifica domani", selected, today, fixedNow, schedule)
        assertTrue(prompt.length < 300)
    }

    @Test
    fun appDateFastMathMatchesGregorianCalendarRules() {
        // Leap year checks: 2024 leap (29), 2026 common (28), 2000 leap (29), 1900 common (28)
        assertEquals(29, AppDate.daysInMonth(2024, 2))
        assertEquals(28, AppDate.daysInMonth(2026, 2))
        assertEquals(29, AppDate.daysInMonth(2000, 2))
        assertEquals(28, AppDate.daysInMonth(1900, 2))
        assertEquals(30, AppDate.daysInMonth(2026, 11))

        // Day of week checks (1=Mon..7=Sun)
        assertEquals(3, AppDate(2026, 11, 18).dayOfWeek()) // Wed
        assertEquals(4, AppDate(2024, 2, 29).dayOfWeek())  // Thu
        assertEquals(4, AppDate(2026, 12, 31).dayOfWeek()) // Thu
        assertEquals(5, AppDate(2027, 1, 1).dayOfWeek())   // Fri

        // Plus/minus across leap day and year boundaries
        assertEquals(AppDate(2024, 3, 1), AppDate(2024, 2, 28).plusDays(2))
        assertEquals(AppDate(2026, 3, 1), AppDate(2026, 2, 28).plusDays(1))
        assertEquals(AppDate(2027, 1, 2), AppDate(2026, 12, 31).plusDays(2))
        assertEquals(AppDate(2026, 12, 30), AppDate(2027, 1, 2).minusDays(3))
        assertEquals(AppDate(2024, 2, 29), AppDate(2024, 1, 31).plusMonths(1))
        assertEquals(AppDate(2025, 2, 28), AppDate(2024, 2, 29).plusYears(1))

        // daysBetween & parsing round-trip
        assertEquals(366, AppDate.daysBetween(AppDate(2024, 1, 1), AppDate(2025, 1, 1)))
        assertEquals(-2, AppDate.daysBetween(AppDate(2026, 12, 31), AppDate(2026, 12, 29)))
        assertEquals(AppDate(2026, 11, 25), AppDate.parseIso("2026-11-25"))
        assertEquals("2026-02-09", AppDate(2026, 2, 9).toIsoString())
        assertEquals(AppTime(8, 5), AppTime.parse("8:05"))
        assertEquals("08:05", AppTime(8, 5).formatHHmm())
    }

    @Test
    fun threeYearDailyRecurrenceGeneratesFullSpanInsteadOfThreeEvents() {
        val baseToday = AppDate(2026, 11, 26)
        val drafts = SmartEventParser.parseMany(
            rawInput = "Evento per 3 anni ogni giorno",
            selectedDate = baseToday,
            today = baseToday,
            nowTime = fixedNow
        )
        // 2026-11-26 .. 2029-11-25 includes leap day 2028-02-29 => 1096 days
        assertEquals(1096, drafts.size)
        assertEquals("Evento", drafts.first().title)
        assertEquals(AppDate(2026, 11, 26), drafts.first().startDate)
        assertEquals(AppDate(2029, 11, 25), drafts.last().startDate)
        assertTrue(drafts.first().recurrenceLabel?.contains("1/1096") == true)
    }

    @Test
    fun multiWeekdayRecurrenceOverTwoMonthsGeneratesAllOccurrences() {
        val drafts = SmartEventParser.parseMany(
            rawInput = "Palestra ogni lunedì e mercoledì per 2 mesi",
            selectedDate = selected,
            today = today,
            nowTime = fixedNow
        )
        assertTrue(drafts.size >= 16)
        assertTrue(drafts.all { it.startDate.dayOfWeek() == 1 || it.startDate.dayOfWeek() == 3 })
        assertTrue(drafts.last().startDate < today.plusMonths(2))
    }

    @Test
    fun multiDaySpanWithoutFrequencyCreatesSingleMultiDayEvent() {
        val drafts = SmartEventParser.parseMany(
            rawInput = "Vacanza per 4 giorni",
            selectedDate = selected,
            today = today,
            nowTime = fixedNow
        )
        assertEquals(1, drafts.size)
        assertEquals("Vacanza", drafts.first().title)
        assertEquals(selected, drafts.first().startDate)
        assertEquals(selected.plusDays(3), drafts.first().endDate)
        assertTrue(drafts.first().isMultiDay)
    }

    @Test
    fun nonCreateCommandsAndQuestionsRouteToCloudAssistant() {
        val prompts = listOf(
            "elimina tutti gli eventi Evento",
            "sposta verifica diritto a venerdì",
            "spostami verifica a lunedì",
            "cosa ho questa settimana?",
            "che media ho in matematica?",
            "ho preso 8.5 nella verifica di storia",
            "com'è la mia giornata domani",
            "spiegami il teorema di Pitagora",
            "quanto manca alla verifica di diritto",
            "riattiva la scuola per venerdì",
            "segna completato compito storia"
        )
        prompts.forEach { text ->
            assertTrue("Expected non-create detection for: $text", SmartEventParser.looksLikeNonCreateCommandOrQuestion(text))
            val parsed = SmartEventParser.parseMany(text, selected, today, fixedNow)
            assertTrue("Expected cloud AI refinement for: $text", SmartEventParser.needsCloudAiRefinement(text, parsed))
        }
        assertFalse(SmartEventParser.looksLikeNonCreateCommandOrQuestion("Verifica di matematica domani alle 9"))
    }

    @Test
    fun extractCleanJsonHandlesRawAndFencedPayloads() {
        val raw = """{"action":"ANSWER_QUESTION","answerText":"Ciao"}"""
        assertEquals(raw, AiEventParser.extractCleanJson(raw))

        val fenced = "Ecco il risultato:\n```json\n$raw\n```"
        assertEquals(raw, AiEventParser.extractCleanJson(fenced))
    }

    @Test
    fun resolveMatchingEventIdsCombinesExplicitIdsAndSeriesFilter() {
        val events = listOf(
            CalendarEvent(id = "ev1", title = "Evento", startDate = "2026-11-26", endDate = "2026-11-26"),
            CalendarEvent(id = "ev2", title = "Evento", startDate = "2026-11-27", endDate = "2026-11-27"),
            CalendarEvent(id = "ev3", title = "Verifica Matematica", category = EventCategory.EXAM.name, startDate = "2026-11-28", endDate = "2026-11-28")
        )
        val result = com.example.ai.AiAssistantResult(
            action = com.example.ai.AiCommandAction.DELETE_EVENTS,
            targetEventIds = listOf("ev1", "missing_id"),
            seriesFilter = com.example.ai.AiSeriesFilter(titleContains = "evento")
        )
        val matched = AiEventParser.resolveMatchingEventIds(result, events)
        assertEquals(listOf("ev1", "ev2"), matched)
    }
}
