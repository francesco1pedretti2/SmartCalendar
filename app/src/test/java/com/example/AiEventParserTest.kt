package com.example

import com.example.ai.AiEventParser
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiEventParserTest {

    @Test
    fun decodeAiJsonResponse_parsesSingleTimedExamWithoutForcedEndTime() {
        val json = """
            {
              "events": [
                {
                  "title": "Verifica di Matematica",
                  "category": "EXAM",
                  "startDate": "2026-11-20",
                  "endDate": "2026-11-20",
                  "allDay": false,
                  "startTime": "09:15",
                  "endTime": null,
                  "notes": "Capitolo derivate",
                  "recurrenceLabel": null
                }
              ],
              "aiNote": "Corretto 'verifi' in Verifica di Matematica"
            }
        """.trimIndent()

        val result = AiEventParser.decodeAiJsonResponse(json, AppDate(2026, 11, 19))
        assertEquals("Corretto 'verifi' in Verifica di Matematica", result.note)
        assertEquals(1, result.drafts.size)

        val draft = result.drafts.first()
        assertEquals("Verifica di Matematica", draft.title)
        assertEquals(EventCategory.EXAM, draft.category)
        assertEquals(AppDate(2026, 11, 20), draft.startDate)
        assertEquals(AppDate(2026, 11, 20), draft.endDate)
        assertFalse(draft.allDay)
        assertEquals(AppTime(9, 15), draft.startTime)
        assertNull(draft.endTime)
        assertEquals("Capitolo derivate", draft.notes)
        assertNull(draft.recurrenceLabel)
    }

    @Test
    fun decodeAiJsonResponse_forcesBirthdaysAllDayAndSupportsIntervalsAndMultiEvents() {
        val json = """
            {
              "events": [
                {
                  "title": "Compleanno di Sara",
                  "category": "BIRTHDAY",
                  "startDate": "2026-11-24",
                  "endDate": "2026-11-24",
                  "allDay": false,
                  "startTime": "18:00",
                  "endTime": "20:00"
                },
                {
                  "title": "Allenamento basket",
                  "category": "GENERAL",
                  "startDate": "2026-11-25",
                  "endDate": "2026-11-25",
                  "allDay": false,
                  "startTime": "16:30",
                  "endTime": "18:00",
                  "recurrenceLabel": "Ogni mercoledì · 1/3"
                }
              ],
              "aiNote": null
            }
        """.trimIndent()

        val result = AiEventParser.decodeAiJsonResponse(json, AppDate(2026, 11, 19))
        assertNull(result.note)
        assertEquals(2, result.drafts.size)

        val bday = result.drafts[0]
        assertEquals(EventCategory.BIRTHDAY, bday.category)
        assertTrue(bday.allDay)
        assertNull(bday.startTime)
        assertNull(bday.endTime)

        val workout = result.drafts[1]
        assertEquals(EventCategory.GENERAL, workout.category)
        assertFalse(workout.allDay)
        assertEquals(AppTime(16, 30), workout.startTime)
        assertEquals(AppTime(18, 0), workout.endTime)
        assertEquals("Ogni mercoledì · 1/3", workout.recurrenceLabel)
    }

    @Test
    fun buildPrompt_includesSchoolScheduleAndCurrentContext() {
        val schedule = SchoolScheduleSettings.defaultForUser("u1")
        val prompt = AiEventParser.buildPrompt(
            rawInput = "domani dopo scuola studio fisica",
            selectedDate = AppDate(2026, 11, 19),
            today = AppDate(2026, 11, 19),
            nowTime = AppTime(15, 10),
            schedule = schedule
        )
        assertTrue(prompt.contains("2026-11-19"))
        assertTrue(prompt.contains("15:10"))
        assertTrue(prompt.contains("13:20"))
        assertTrue(prompt.contains("14:15"))
        assertTrue(prompt.contains("12:15"))
        assertTrue(prompt.contains("domani dopo scuola studio fisica"))
        assertTrue(AiEventParser.SYSTEM_INSTRUCTION.contains("turnsOffSchoolForDay"))
    }

    @Test
    fun decodeAiJsonResponse_parsesSkipSchoolFlagAccurately() {
        val json = """
            {
              "events": [
                {
                  "title": "A casa da scuola",
                  "category": "GENERAL",
                  "startDate": "2026-11-20",
                  "endDate": "2026-11-20",
                  "allDay": true,
                  "startTime": null,
                  "endTime": null,
                  "turnsOffSchoolForDay": true
                }
              ],
              "aiNote": "Orario scuola disattivato per domani"
            }
        """.trimIndent()

        val result = AiEventParser.decodeAiJsonResponse(json, AppDate(2026, 11, 19))
        assertEquals(1, result.drafts.size)
        val draft = result.drafts.first()
        assertTrue(draft.turnsOffSchoolForDay)
        assertTrue(draft.allDay)
        assertEquals(AppDate(2026, 11, 20), draft.startDate)
    }

    @Test
    fun decodeAssistantJsonResponse_expandsDailyThreeYearRecurrenceAndChecklist() {
        val json = """
            {
              "action": "CREATE_EVENTS",
              "events": [
                {
                  "title": "Evento",
                  "category": "GENERAL",
                  "startDate": "2026-11-26",
                  "endDate": "2026-11-26",
                  "allDay": true,
                  "checklistItems": ["Preparare materiale"],
                  "recurrence": {
                    "type": "DAILY",
                    "durationValue": 3,
                    "durationUnit": "YEARS"
                  }
                }
              ],
              "aiNote": "Creati 1096 eventi giornalieri per 3 anni"
            }
        """.trimIndent()

        val result = AiEventParser.decodeAssistantJsonResponse(json, AppDate(2026, 11, 26))
        assertEquals(com.example.ai.AiCommandAction.CREATE_EVENTS, result.action)
        assertEquals(1096, result.drafts.size)
        assertEquals(AppDate(2026, 11, 26), result.drafts.first().startDate)
        assertEquals(AppDate(2029, 11, 25), result.drafts.last().startDate)
        assertFalse(result.drafts.first().checklist.isNullOrBlank())
    }

    @Test
    fun decodeAssistantJsonResponse_parsesAnswerQuestionUpdateAndDeleteSeries() {
        val answerJson = """
            {
              "action": "ANSWER_QUESTION",
              "answerText": "Domani hai Verifica di Matematica alle 09:00.",
              "aiNote": "Riepilogo impegni"
            }
        """.trimIndent()
        val answer = AiEventParser.decodeAssistantJsonResponse(answerJson, AppDate(2026, 11, 26))
        assertEquals(com.example.ai.AiCommandAction.ANSWER_QUESTION, answer.action)
        assertTrue(answer.drafts.isEmpty())
        assertEquals("Domani hai Verifica di Matematica alle 09:00.", answer.answerText)

        val updateJson = """
            {
              "action": "UPDATE_EVENTS",
              "mutations": [
                {
                  "targetEventId": "ev_math",
                  "targetTitlePreview": "Verifica Matematica",
                  "newStartDate": "2026-11-30",
                  "newStartTime": "10:15"
                }
              ],
              "aiNote": "Spostata verifica a lunedì"
            }
        """.trimIndent()
        val update = AiEventParser.decodeAssistantJsonResponse(updateJson, AppDate(2026, 11, 26))
        assertEquals(com.example.ai.AiCommandAction.UPDATE_EVENTS, update.action)
        assertEquals(1, update.mutations.size)
        assertEquals(AppDate(2026, 11, 30), update.mutations.first().newStartDate)
        assertEquals(AppTime(10, 15), update.mutations.first().newStartTime)
    }
}
