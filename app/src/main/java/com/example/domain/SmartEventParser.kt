package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import java.util.Locale

enum class RecurrenceType(val labelItalian: String) {
    NONE("Nessuna"),
    DAILY("Ogni giorno"),
    WEEKLY("Ogni settimana"),
    MONTHLY("Ogni mese"),
    YEARLY("Ogni anno")
}

enum class RecurrenceSpanUnit {
    DAYS,
    WEEKS,
    MONTHS,
    YEARS
}

data class PeriodSpan(
    val value: Int,
    val unit: RecurrenceSpanUnit
)

@Immutable
data class ParsedEventDraft(
    val title: String,
    val category: EventCategory,
    val startDate: AppDate,
    val endDate: AppDate,
    val allDay: Boolean,
    val startTime: AppTime?,
    val endTime: AppTime?,
    val notes: String = "",
    val recurrenceLabel: String? = null,
    val turnsOffSchoolForDay: Boolean = false,
    val subject: String? = null,
    val checklist: String? = null,
    val attachments: String? = null
) {
    val isMultiDay: Boolean get() = endDate > startDate
}

object SmartEventParser {

    const val MAX_RECURRENCE_OCCURRENCES = 1100

    private const val WB_START = "(?<![\\p{L}\\p{N}_])"
    private const val WB_END = "(?![\\p{L}\\p{N}_])"

    private val monthMap = mapOf(
        "gennaio" to 1, "gen" to 1,
        "febbraio" to 2, "feb" to 2,
        "marzo" to 3, "mar" to 3,
        "aprile" to 4, "apr" to 4,
        "maggio" to 5, "mag" to 5,
        "giugno" to 6, "giu" to 6,
        "luglio" to 7, "lug" to 7,
        "agosto" to 8, "ago" to 8,
        "settembre" to 9, "set" to 9, "sett" to 9,
        "ottobre" to 10, "ott" to 10,
        "novembre" to 11, "nov" to 11,
        "dicembre" to 12, "dic" to 12
    )

    private val weekdayMap = mapOf(
        "lunedi" to 1, "lunedì" to 1,
        "martedi" to 2, "martedì" to 2,
        "mercoledi" to 3, "mercoledì" to 3,
        "giovedi" to 4, "giovedì" to 4,
        "venerdi" to 5, "venerdì" to 5,
        "sabato" to 6,
        "domenica" to 7
    )

    private val italianNumbers = mapOf(
        "zero" to 0,
        "un" to 1, "uno" to 1, "una" to 1, "un'" to 1, "un’" to 1,
        "due" to 2, "tre" to 3, "quattro" to 4, "cinque" to 5,
        "sei" to 6, "sette" to 7, "otto" to 8, "nove" to 9, "dieci" to 10,
        "undici" to 11, "dodici" to 12, "tredici" to 13, "quattordici" to 14,
        "quindici" to 15, "sedici" to 16, "diciassette" to 17, "diciotto" to 18,
        "diciannove" to 19, "venti" to 20, "venticinque" to 25,
        "trenta" to 30, "quaranta" to 40, "quarantacinque" to 45, "cinquanta" to 50,
        "sessanta" to 60, "settanta" to 70, "ottanta" to 80, "novanta" to 90, "cento" to 100,
        "paio" to 2, "qualche" to 2
    )

    private val numberWordKeys = italianNumbers.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    private val numberTokenPattern = "(?:\\d{1,3}|$numberWordKeys)"
    private const val TIME_TOKEN_PATTERN = "([01]?\\d|2[0-3])(?:(?:[:.]|\\s+e\\s+)([0-5]\\d|mezza|mezzo))?"

    // Precompiled regexes (zero per-keystroke Pattern.compile overhead on Snapdragon 6 Gen 3)
    private val birthdayCategoryRegex = Regex(
        "$WB_START(compleann[oi]|colpeann[oi]|complean[oi]|onomastic[oi]|anniversari[oi]|bday)$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val examCategoryRegex = Regex(
        "$WB_START(verific[ae]?|verifca|veirfica|verifi|verif|inter+ogazion[ei]?|interrog|interro|esam[ei]|test|compito in classe|prov[ae] scritt[ae]|simulazion[ei]|invalsi|quiz)$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val homeworkCategoryRegex = Regex(
        "$WB_START(compit+[oi]+|es[ae]?rciz+[io]+|studiare|studio|ripass+[oi]+|ripass+are|tema|ricerca|relazione|scheda|version[ei]|problem[ai]|riassunto|mappa|leggere|progetto)$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val hardSplitRegex = Regex("\\s*(?:;|\\n|\\s\\+\\s)\\s*")
    private val softSplitRegex = Regex("\\s*(?:,\\s+|\\s+e\\s+poi\\s+|\\s+poi\\s+)\\s*", RegexOption.IGNORE_CASE)
    private val clauseStarterCueRegex = Regex(
        "$WB_START(verifica|verifiche|verifi|interrogazione|interrogazioni|interro|esame|esami|compito|compiti|compleanno|colpeanno|allenamento|lezione|dentista|visita|gita|ripetizioni|palestra|nuoto|calcio|cena|pranzo|cinema|oggi|domani|dopodomani|tra|fra|ogni|tutti|alle|dalle|dal)$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val repeatCountRegex = Regex(
        "(?:per\\s+)?($numberTokenPattern)\\s*(?:volte|volta|ripetizioni)|\\bx\\s*(\\d{1,3})\\b",
        RegexOption.IGNORE_CASE
    )
    private val periodCountRegex = Regex(
        "$WB_START(?:per|durante)\\s+($numberTokenPattern)\\s+(giorn[oi]|settiman[ae]|mes[ei]|ann[oi])$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val everyWeekdaysRegex = Regex(
        "$WB_START(?:ogni|tutti\\s+i|tutte\\s+le)\\s+([\\p{L}’']{4,15}(?:\\s*(?:,|e)\\s*[\\p{L}’']{4,15})*)$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val weekdayListSplitRegex = Regex("\\s*(?:,|\\be\\b)\\s*", RegexOption.IGNORE_CASE)
    private val everyDayRegex = Regex("$WB_START(?:ogni\\s+giorn[oi]|tutti\\s+i\\s+giorni|giornalier[oa])$WB_END", RegexOption.IGNORE_CASE)
    private val everyWeekRegex = Regex("$WB_START(?:ogni\\s+settiman[ae]|tutte\\s+le\\s+settimane|settimanal[ei])$WB_END", RegexOption.IGNORE_CASE)
    private val everyMonthRegex = Regex("$WB_START(?:ogni\\s+mes[ei]|tutti\\s+i\\s+mesi|mensil[ei])$WB_END", RegexOption.IGNORE_CASE)
    private val everyYearRegex = Regex("$WB_START(?:ogni\\s+ann[oi]|tutti\\s+gli\\s+anni|annual[ei])$WB_END", RegexOption.IGNORE_CASE)
    private val durationHoursRegex = Regex(
        "\\bper\\s+(\\d{1,2})\\s*(?:or[ae]|h)(?:\\s+e\\s+(mezza|mezzo|\\d{1,2}))?\\b",
        RegexOption.IGNORE_CASE
    )
    private val durationMinsRegex = Regex(
        "\\bper\\s+(\\d{1,3})\\s*(?:minuti|minuto|min)\\b",
        RegexOption.IGNORE_CASE
    )
    private val quarterHourRelativeRegex = Regex(
        "$WB_START(?:tra|fra)\\s+(?:un|1)\\s+quarto\\s+d['’]?ora$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val threeQuarterHourRelativeRegex = Regex(
        "$WB_START(?:tra|fra)\\s+(?:tre|3)\\s+quarti\\s+d['’]?ora$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val halfHourRelativeRegex = Regex(
        "$WB_START(?:tra|fra)\\s+(?:mezz['’]?\\s*ora|mezza\\s+ora)$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val hourAndHalfRelativeRegex = Regex(
        "$WB_START(?:tra|fra)\\s+(?:un['’]?\\s*ora|1\\s*ora)\\s+e\\s+(?:mezza|mezzo)$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val compactHourMinRelativeRegex = Regex(
        "$WB_START(?:tra|fra)\\s+(\\d{1,2})\\s*h\\s*(\\d{1,2})$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val coupleHoursRelativeRegex = Regex(
        "$WB_START(?:tra|fra)\\s+un\\s+paio\\s+d['’]?(ore|minuti)$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val relativeTimeRegex = Regex(
        "$WB_START(?:tra|fra)\\s+($numberTokenPattern)\\s*(minuti|minuto|min|m|ore|ora|h)(?:\\s+e\\s+(mezza|mezzo|\\d{1,2}))?$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val timeRangeRegex = Regex(
        "(?:dalle|da)\\s+(?:ore\\s+)?$TIME_TOKEN_PATTERN\\s+(?:alle|a|fino alle)\\s+(?:ore\\s+)?$TIME_TOKEN_PATTERN",
        RegexOption.IGNORE_CASE
    )
    private val dashTimeRangeRegex = Regex(
        "\\b([01]?\\d|2[0-3])[:.]([0-5]\\d)\\s*[-–]\\s*([01]?\\d|2[0-3])[:.]([0-5]\\d)\\b"
    )
    private val singleTimeRegex = Regex(
        "(?:(?:alle|verso\\s+le|intorno\\s+alle)\\s+(?:ore\\s+)?|ore\\s+)$TIME_TOKEN_PATTERN\\b",
        RegexOption.IGNORE_CASE
    )
    private val colonTimeRegex = Regex("\\b([01]?\\d|2[0-3])[:.]([0-5]\\d)\\b")
    private val noonMidnightRegex = Regex("\\b(?:a\\s+)?(mezzogiorno|mezzanotte)\\b", RegexOption.IGNORE_CASE)
    private val todayWordPodRegex = Regex("\\b(stamattina|stamane|stasera|stanotte)\\b", RegexOption.IGNORE_CASE)
    private val mealPodRegex = Regex("\\b(dopo\\s+pranzo|dopo\\s+cena)\\b", RegexOption.IGNORE_CASE)
    private val partOfDayRegex = Regex("\\b(?:(?:di|al|la|nel|in)\\s+)?(mattina|pomeriggio|sera)\\b", RegexOption.IGNORE_CASE)
    private val afterSchoolRegex = Regex(
        "$WB_START(?:dopo\\s+(?:la\\s+)?scuol[ae]|all['’]?uscita(?:\\s+(?:da|dalla)\\s+scuol[ae])?|a\\s+fine\\s+(?:lezioni|scuol[ae])|fine\\s+(?:lezioni|scuol[ae]))$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val beforeSchoolRegex = Regex(
        "$WB_START(?:prima\\s+(?:di|della)\\s+scuol[ae]|all['’]?entrata(?:\\s+(?:a|in)\\s+scuol[ae])?|inizio\\s+(?:lezioni|scuol[ae]))$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val dalAlNumericRegex = Regex(
        "\\bdal\\s+(\\d{1,2})[/\\-](\\d{1,2})(?:[/\\-](\\d{2,4}))?\\s+al\\s+(\\d{1,2})[/\\-](\\d{1,2})(?:[/\\-](\\d{2,4}))?\\b",
        RegexOption.IGNORE_CASE
    )
    private val dalAlMonthRegex = Regex(
        "\\bdal\\s+(\\d{1,2})(?:\\s+([\\p{L}’']{3,16}))?\\s+al\\s+(\\d{1,2})\\s+([\\p{L}’']{3,16})(?:\\s+(\\d{4}))?$WB_END",
        RegexOption.IGNORE_CASE
    )
    private val dalAlSameMonthRegex = Regex("\\bdal\\s+(\\d{1,2})\\s+al\\s+(\\d{1,2})\\b", RegexOption.IGNORE_CASE)
    private val daWeekdayAWeekdayRegex = Regex("${WB_START}da\\s+([\\p{L}’']{4,15})\\s+a\\s+([\\p{L}’']{4,15})$WB_END", RegexOption.IGNORE_CASE)
    private val weekendRegex = Regex("\\b(?:questo\\s+|prossimo\\s+)?(fine\\s+settimana|weekend)\\b", RegexOption.IGNORE_CASE)
    private val pairDaysRegex = Regex("$WB_START(?:tra|fra)\\s+un\\s+paio\\s+di\\s+giorni$WB_END", RegexOption.IGNORE_CASE)
    private val inDaysRegex = Regex("$WB_START(?:tra|fra)\\s+($numberTokenPattern)\\s+(giorn[oi]|settiman[ae]|mes[ei])$WB_END", RegexOption.IGNORE_CASE)
    private val nextWeekRegex = Regex("$WB_START(?:(?:la\\s+)?prossim[ae]\\s+settiman[ae]|settiman[ae]\\s+prossim[ae])$WB_END", RegexOption.IGNORE_CASE)
    private val nextMonthRegex = Regex("$WB_START(?:(?:il\\s+)?prossimo\\s+mes[ei]|mes[ei]\\s+prossimo)$WB_END", RegexOption.IGNORE_CASE)
    private val singleSlashRegex = Regex("(?:(?:per|il|del|al)\\s+)?\\b(\\d{1,2})[/\\-](\\d{1,2})(?:[/\\-](\\d{2,4}))?\\b", RegexOption.IGNORE_CASE)
    private val singleNamedMonthRegex = Regex("(?:(?:per|il|del)\\s+)?\\b(\\d{1,2})\\s+(?:di\\s+)?([\\p{L}’']{3,16})(?:\\s+(\\d{4}))?$WB_END", RegexOption.IGNORE_CASE)
    private val monthFirstNamedRegex = Regex("(?:(?:per|il|del)\\s+)?$WB_START([\\p{L}’']{4,16})\\s+(\\d{1,2})(?:\\s+(\\d{4}))?$WB_END", RegexOption.IGNORE_CASE)
    private val relativeDayRegex = Regex("(?:(?:per|di)\\s+)?\\b(dopodoman[ni]+|dopdoman[ni]+|posdoman[ni]+|doman[ni]+|domnani|domni|ogg[ii]+|ogi)\\b", RegexOption.IGNORE_CASE)
    private val weekdayRegex = Regex("(?:(?:per|di|il|del|quest[oa]|prossim[oa])\\s+)?$WB_START([\\p{L}’']{4,15})(?:\\s+(?:prossim[oa]|scors[oa]))?$WB_END", RegexOption.IGNORE_CASE)

    private val cleanBirthdayTypoRegex = Regex("\\b(colpeanno|compleano|compleanoo)\\b", RegexOption.IGNORE_CASE)
    private val cleanExamTypoRegex = Regex("\\b(verifi|verifca|veirfica)\\b", RegexOption.IGNORE_CASE)
    private val cleanInterroTypoRegex = Regex("\\b(interro|interogazione)\\b", RegexOption.IGNORE_CASE)
    private val cleanHomeworkTypoRegex = Regex("\\b(compitto|compitii)\\b", RegexOption.IGNORE_CASE)
    private val cleanExercisesTypoRegex = Regex("\\b(esrcizi|esercizzi)\\b", RegexOption.IGNORE_CASE)
    private val cleanReviewTypoRegex = Regex("\\b(ripassso)\\b", RegexOption.IGNORE_CASE)
    private val cleanCommandPrefixRegex = Regex(
        "^(?:ricordami\\s+di|ricorda\\s+di|ricordami|segnami\\s+di|segnami|segna|aggiungi|metti|crea|devo|dobbiamo)\\s+",
        RegexOption.IGNORE_CASE
    )
    private val multiSpaceRegex = Regex("\\s{2,}")
    private val trailingPunctRegex = Regex("[,;:\\-+]+$")
    private val leadingPunctRegex = Regex("^[,;:\\-+\\s]+")
    private val trailingPrepRegex = Regex("\\s+(?:per|il|del|di|a|alle|dalle|dal|tra|fra)\\s*$", RegexOption.IGNORE_CASE)
    private val leadingPrepRegex = Regex("^(?:tra|fra|alle|dalle|dal|il|del)\\s+", RegexOption.IGNORE_CASE)
    private val whitespaceSplitRegex = Regex("\\s+")
    private val nonLettersSplitRegex = Regex("[^\\p{L}]+")
    private val unresolvedTimeHintRegex = Regex(
        "$WB_START(?:genaio|febrio|novenbre|dicenbre|ottbre|settbre|mercoldi|gioved|venerd)$WB_END",
        RegexOption.IGNORE_CASE
    )

    fun parse(
        rawInput: String,
        selectedDate: AppDate,
        today: AppDate = AppDate.today(),
        nowTime: AppTime = AppTime.now(),
        schedule: SchoolScheduleSettings? = null
    ): ParsedEventDraft? = parseMany(rawInput, selectedDate, today, nowTime, schedule).firstOrNull()

    fun parseMany(
        rawInput: String,
        selectedDate: AppDate,
        today: AppDate = AppDate.today(),
        nowTime: AppTime = AppTime.now(),
        schedule: SchoolScheduleSettings? = null
    ): List<ParsedEventDraft> {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return emptyList()

        val clauses = splitMultiEventClauses(trimmed)
        return clauses.flatMap { clause ->
            parseSingleClauseWithRecurrence(clause, selectedDate, today, nowTime, schedule)
        }
    }

    fun detectCategory(rawText: String): EventCategory {
        val lower = rawText.lowercase(Locale.ITALIAN)
        val isBirthday = birthdayCategoryRegex.containsMatchIn(lower)
        val isExam = !isBirthday && (examCategoryRegex.containsMatchIn(lower) || containsFuzzyExamKeyword(lower))
        val isHomework = !isBirthday && !isExam && homeworkCategoryRegex.containsMatchIn(lower)

        return when {
            isBirthday -> EventCategory.BIRTHDAY
            isExam -> EventCategory.EXAM
            isHomework -> EventCategory.HOMEWORK
            else -> EventCategory.GENERAL
        }
    }

    private val skipSchoolRegex = Regex(
        "$WB_START(?:" +
            "(?:sono\\s+|sto\\s+|resto\\s+|rimango\\s+|stiamo\\s+|restiamo\\s+)?a\\s+casa\\s+(?:da|dalla)\\s+scuol[ae]" +
            "|(?:niente|senza|no)\\s+scuol[ae]" +
            "|scuol[ae]\\s+chius[ae]" +
            "|non\\s+(?:vado|andr[oò]|andiamo|vanno)\\s+a\\s+scuol[ae]" +
            "|non\\s+(?:ho|abbiamo)\\s+scuol[ae]" +
            "|(?:vacanz[ae]|assenz[ae]|ponte|giorno\\s+libero)\\s+(?:da|di|a)\\s+scuol[ae]" +
            "|ponte\\s+scolastic[oi]" +
            "|salto\\s+(?:la\\s+)?scuol[ae]" +
        ")$WB_END",
        RegexOption.IGNORE_CASE
    )

    fun detectTurnsOffSchool(rawText: String): Boolean =
        skipSchoolRegex.containsMatchIn(normalizeAccentFree(rawText))

    private val knownSubjectKeywords = listOf(
        "educazione fisica" to "Educazione Fisica",
        "scienze motorie" to "Scienze Motorie",
        "storia dell'arte" to "Storia dell'Arte",
        "matematica" to "Matematica",
        "italiano" to "Italiano",
        "letteratura" to "Letteratura",
        "storia" to "Storia",
        "geografia" to "Geografia",
        "inglese" to "Inglese",
        "francese" to "Francese",
        "spagnolo" to "Spagnolo",
        "tedesco" to "Tedesco",
        "biologia" to "Biologia",
        "chimica" to "Chimica",
        "scienze" to "Scienze",
        "fisica" to "Fisica",
        "informatica" to "Informatica",
        "filosofia" to "Filosofia",
        "latino" to "Latino",
        "greco" to "Greco",
        "arte" to "Arte",
        "disegno" to "Disegno",
        "musica" to "Musica",
        "diritto" to "Diritto",
        "economia" to "Economia",
        "tecnologia" to "Tecnologia",
        "religione" to "Religione",
        "grammatica" to "Italiano",
        "geometria" to "Geometria",
        "algebra" to "Algebra"
    )

    private val subjectAfterPrepositionRegex = Regex(
        "$WB_START(?:verifica|interrogazione|esame|test|compito|compiti|ripasso|lezione|studio)\\s+(?:di|d['’])\\s*([\\p{L}][\\p{L}'’\\s]{2,28})$WB_END",
        RegexOption.IGNORE_CASE
    )

    fun detectSubject(rawTitle: String, category: EventCategory): String? {
        if (category == EventCategory.BIRTHDAY) return null
        val lower = rawTitle.trim().lowercase(Locale.ITALIAN)
        if (lower.isBlank()) return null
        knownSubjectKeywords.firstOrNull { (key, _) ->
            Regex("$WB_START${Regex.escape(key)}$WB_END", RegexOption.IGNORE_CASE).containsMatchIn(lower)
        }?.let { return it.second }

        if (category == EventCategory.EXAM || category == EventCategory.HOMEWORK) {
            subjectAfterPrepositionRegex.find(rawTitle)?.let { match ->
                val rawSub = match.groupValues[1]
                    .split(Regex("\\s+(?:su|pag|pagine|capitolo|per|con)\\b", RegexOption.IGNORE_CASE))[0]
                    .trim()
                if (rawSub.length in 3..30) {
                    return rawSub.replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(Locale.ITALIAN) else it.toString()
                    }
                }
            }
        }
        return null
    }

    private fun splitMultiEventClauses(input: String): List<String> {
        val hardChunks = input.split(hardSplitRegex)
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val result = mutableListOf<String>()
        for (chunk in hardChunks) {
            val softParts = chunk.split(softSplitRegex)
            if (softParts.size > 1 && softParts.all { clauseStarterCueRegex.containsMatchIn(it) }) {
                result.addAll(softParts.map { it.trim() }.filter { it.isNotBlank() })
            } else {
                result.add(chunk)
            }
        }
        return result
    }

    private enum class SchoolTimeCue {
        NONE, AFTER_SCHOOL, BEFORE_SCHOOL
    }

    private fun parseSingleClauseWithRecurrence(
        rawClause: String,
        selectedDate: AppDate,
        today: AppDate,
        nowTime: AppTime,
        schedule: SchoolScheduleSettings? = null
    ): List<ParsedEventDraft> {
        val trimmed = rawClause.trim()
        if (trimmed.isBlank()) return emptyList()

        val lower = trimmed.lowercase(Locale.ITALIAN)

        val category = detectCategory(trimmed)
        val isBirthday = category == EventCategory.BIRTHDAY
        val turnsOffSchool = detectTurnsOffSchool(trimmed)

        var workingTitle = trimmed

        // 2. Detect explicit repetition count ("per 3 volte", "3 volte", "x3") or period duration ("per 3 anni", "per 2 mesi", "per 4 settimane")
        var explicitRepeatCount: Int? = null
        var explicitPeriodSpan: PeriodSpan? = null
        repeatCountRegex.find(workingTitle)?.let { m ->
            val rawNum = m.groupValues[1].ifBlank { m.groupValues[2] }
            val n = parseNumberToken(rawNum)
            if (n != null && n in 1..MAX_RECURRENCE_OCCURRENCES) {
                explicitRepeatCount = n
                workingTitle = workingTitle.removeRange(m.range).trim()
            }
        }
        periodCountRegex.find(workingTitle)?.let { m ->
            val n = parseNumberToken(m.groupValues[1])
            val unitToken = m.groupValues[2].lowercase(Locale.ITALIAN)
            val unit = when {
                unitToken.startsWith("giorn") -> RecurrenceSpanUnit.DAYS
                unitToken.startsWith("settiman") -> RecurrenceSpanUnit.WEEKS
                unitToken.startsWith("mes") -> RecurrenceSpanUnit.MONTHS
                unitToken.startsWith("ann") -> RecurrenceSpanUnit.YEARS
                else -> null
            }
            if (n != null && unit != null && n in 1..365) {
                explicitPeriodSpan = PeriodSpan(n, unit)
                workingTitle = workingTitle.removeRange(m.range).trim()
            }
        }

        // 3. Detect recurrence pattern ("ogni giorno", "ogni mercoledì", "ogni mercoleddi", "ogni lunedì e giovedì", "ogni mese", "ogni settimana", "ogni anno")
        var recurrenceType = RecurrenceType.NONE
        val recurrenceWeekdays = mutableListOf<Int>()
        var recurrenceLabelPrefix: String? = null

        val everyWdCandidate = everyWeekdaysRegex.findAll(workingTitle).firstNotNullOfOrNull { match ->
            val rawGroup = match.groupValues[1]
            val tokens = rawGroup.split(weekdayListSplitRegex)
                .map { it.trim() }
                .filter { it.isNotBlank() }
            val resolved = tokens.map { resolveWeekdayFuzzy(it) }
            if (tokens.isNotEmpty() && resolved.all { it != null }) {
                match to resolved.filterNotNull().distinct()
            } else {
                null
            }
        }
        val everyDayMatch = if (everyWdCandidate == null) everyDayRegex.find(workingTitle) else null
        val everyWeekMatch = if (everyWdCandidate == null && everyDayMatch == null) everyWeekRegex.find(workingTitle) else null
        val everyMonthMatch = if (everyWdCandidate == null && everyDayMatch == null && everyWeekMatch == null) everyMonthRegex.find(workingTitle) else null
        val everyYearMatch = if (everyWdCandidate == null && everyDayMatch == null && everyWeekMatch == null && everyMonthMatch == null) everyYearRegex.find(workingTitle) else null

        when {
            everyWdCandidate != null -> {
                val (everyWdMatch, days) = everyWdCandidate
                recurrenceType = RecurrenceType.WEEKLY
                recurrenceWeekdays.addAll(days)
                val labelDays = recurrenceWeekdays.joinToString(", ") { AppDate.italianDayShort(it) }
                recurrenceLabelPrefix = "Ogni $labelDays"
                workingTitle = workingTitle.removeRange(everyWdMatch.range).trim()
            }
            everyDayMatch != null -> {
                recurrenceType = RecurrenceType.DAILY
                recurrenceLabelPrefix = "Ogni giorno"
                workingTitle = workingTitle.removeRange(everyDayMatch.range).trim()
            }
            everyWeekMatch != null -> {
                recurrenceType = RecurrenceType.WEEKLY
                recurrenceLabelPrefix = "Ogni settimana"
                workingTitle = workingTitle.removeRange(everyWeekMatch.range).trim()
            }
            everyMonthMatch != null -> {
                recurrenceType = RecurrenceType.MONTHLY
                recurrenceLabelPrefix = "Ogni mese"
                workingTitle = workingTitle.removeRange(everyMonthMatch.range).trim()
            }
            everyYearMatch != null -> {
                recurrenceType = RecurrenceType.YEARLY
                recurrenceLabelPrefix = "Ogni anno"
                workingTitle = workingTitle.removeRange(everyYearMatch.range).trim()
            }
        }

        // 4. Detect duration phrases ("per 2 ore", "per 1 ora e mezza", "per 45 minuti")
        var durationMinutesOverride: Int? = null
        durationHoursRegex.find(workingTitle)?.let { m ->
            val h = m.groupValues[1].toIntOrNull() ?: 1
            val extra = when (m.groupValues[2].lowercase(Locale.ITALIAN)) {
                "mezza", "mezzo" -> 30
                "" -> 0
                else -> m.groupValues[2].toIntOrNull() ?: 0
            }
            durationMinutesOverride = (h * 60 + extra).coerceIn(15, 12 * 60)
            workingTitle = workingTitle.removeRange(m.range).trim()
        }
        if (durationMinutesOverride == null) {
            durationMinsRegex.find(workingTitle)?.let { m ->
                val mins = m.groupValues[1].toIntOrNull()
                if (mins != null && mins >= 10) {
                    durationMinutesOverride = mins.coerceIn(15, 12 * 60)
                    workingTitle = workingTitle.removeRange(m.range).trim()
                }
            }
        }

        // 5. Detect relative time from now ("tra un minuto", "tra mezz'ora", "tra 1h30", "tra un quarto d'ora") or clock time
        var startTime: AppTime? = null
        var endTime: AppTime? = null
        var relativeTimeResolvedDate: AppDate? = null
        var schoolTimeCue = SchoolTimeCue.NONE

        var relativeOffsetMinutes: Int? = null
        val quarterMatch = quarterHourRelativeRegex.find(workingTitle)
        val threeQuarterMatch = if (quarterMatch == null) threeQuarterHourRelativeRegex.find(workingTitle) else null
        val hourHalfMatch = if (quarterMatch == null && threeQuarterMatch == null) hourAndHalfRelativeRegex.find(workingTitle) else null
        val halfHourMatch = if (quarterMatch == null && threeQuarterMatch == null && hourHalfMatch == null) halfHourRelativeRegex.find(workingTitle) else null
        val compactHmMatch = if (quarterMatch == null && threeQuarterMatch == null && hourHalfMatch == null && halfHourMatch == null) compactHourMinRelativeRegex.find(workingTitle) else null
        val coupleMatch = if (quarterMatch == null && threeQuarterMatch == null && hourHalfMatch == null && halfHourMatch == null && compactHmMatch == null) coupleHoursRelativeRegex.find(workingTitle) else null
        val relTimeMatch = if (quarterMatch == null && threeQuarterMatch == null && hourHalfMatch == null && halfHourMatch == null && compactHmMatch == null && coupleMatch == null) relativeTimeRegex.find(workingTitle) else null

        when {
            quarterMatch != null -> {
                relativeOffsetMinutes = 15
                workingTitle = workingTitle.removeRange(quarterMatch.range).trim()
            }
            threeQuarterMatch != null -> {
                relativeOffsetMinutes = 45
                workingTitle = workingTitle.removeRange(threeQuarterMatch.range).trim()
            }
            hourHalfMatch != null -> {
                relativeOffsetMinutes = 90
                workingTitle = workingTitle.removeRange(hourHalfMatch.range).trim()
            }
            halfHourMatch != null -> {
                relativeOffsetMinutes = 30
                workingTitle = workingTitle.removeRange(halfHourMatch.range).trim()
            }
            compactHmMatch != null -> {
                val h = compactHmMatch.groupValues[1].toIntOrNull() ?: 0
                val m = compactHmMatch.groupValues[2].toIntOrNull() ?: 0
                relativeOffsetMinutes = (h * 60 + m).coerceAtLeast(1)
                workingTitle = workingTitle.removeRange(compactHmMatch.range).trim()
            }
            coupleMatch != null -> {
                val isHours = coupleMatch.groupValues[1].startsWith("or", ignoreCase = true)
                relativeOffsetMinutes = if (isHours) 120 else 2
                workingTitle = workingTitle.removeRange(coupleMatch.range).trim()
            }
            relTimeMatch != null -> {
                val qty = parseNumberToken(relTimeMatch.groupValues[1]) ?: 1
                val unit = relTimeMatch.groupValues[2].lowercase(Locale.ITALIAN)
                val extraToken = relTimeMatch.groupValues[3].lowercase(Locale.ITALIAN)
                val extraMins = when (extraToken) {
                    "mezza", "mezzo" -> 30
                    "" -> 0
                    else -> extraToken.toIntOrNull() ?: 0
                }
                relativeOffsetMinutes = if (unit.startsWith("or") || unit == "h") {
                    qty * 60 + extraMins
                } else {
                    qty
                }
                workingTitle = workingTitle.removeRange(relTimeMatch.range).trim()
            }
        }

        if (relativeOffsetMinutes != null) {
            val totalMinutes = (nowTime.toTotalMinutes() + relativeOffsetMinutes.coerceAtLeast(1))
            val dayCarry = totalMinutes / (24 * 60)
            val remMinutes = totalMinutes % (24 * 60)
            relativeTimeResolvedDate = today.plusDays(dayCarry)
            val resolvedStart = AppTime(remMinutes / 60, remMinutes % 60)
            startTime = resolvedStart
            endTime = durationMinutesOverride?.let { resolvedStart.plusMinutes(it) }
        } else {
            val rangeMatch = timeRangeRegex.find(workingTitle) ?: dashTimeRangeRegex.find(workingTitle)
            if (rangeMatch != null) {
                val h1 = rangeMatch.groupValues[1].toInt()
                val m1 = parseMinuteToken(rangeMatch.groupValues[2])
                val h2 = rangeMatch.groupValues[3].toInt()
                val m2 = parseMinuteToken(rangeMatch.groupValues[4])
                val t1 = AppTime(h1, m1)
                var t2 = AppTime(h2, m2)
                if (t2 <= t1) t2 = t1.plusMinutes(60)
                startTime = t1
                endTime = t2
                workingTitle = workingTitle.removeRange(rangeMatch.range).trim()
            } else {
                val singleMatch = singleTimeRegex.find(workingTitle) ?: colonTimeRegex.find(workingTitle)
                if (singleMatch != null) {
                    val h = singleMatch.groupValues[1].toInt()
                    val m = parseMinuteToken(singleMatch.groupValues[2])
                    val parsedStart = AppTime(h, m)
                    startTime = parsedStart
                    endTime = durationMinutesOverride?.let { parsedStart.plusMinutes(it) }
                    workingTitle = workingTitle.removeRange(singleMatch.range).trim()

                    // Disambiguate "alle 4 di pomeriggio" -> 16:00
                    partOfDayRegex.find(workingTitle)?.let { pod ->
                        val period = pod.groupValues[1].lowercase(Locale.ITALIAN)
                        if ((period == "pomeriggio" || period == "sera") && parsedStart.hour in 1..11) {
                            val adjustedHour = (parsedStart.hour + 12).coerceAtMost(23)
                            val adjustedStart = AppTime(adjustedHour, parsedStart.minute)
                            startTime = adjustedStart
                            endTime = durationMinutesOverride?.let { adjustedStart.plusMinutes(it) }
                        }
                        workingTitle = workingTitle.removeRange(pod.range).trim()
                    }
                } else {
                    val afterMatch = if (!turnsOffSchool) afterSchoolRegex.find(workingTitle) else null
                    val beforeMatch = if (!turnsOffSchool && afterMatch == null) beforeSchoolRegex.find(workingTitle) else null

                    when {
                        afterMatch != null -> {
                            schoolTimeCue = SchoolTimeCue.AFTER_SCHOOL
                            workingTitle = workingTitle.removeRange(afterMatch.range).trim()
                        }
                        beforeMatch != null -> {
                            schoolTimeCue = SchoolTimeCue.BEFORE_SCHOOL
                            workingTitle = workingTitle.removeRange(beforeMatch.range).trim()
                        }
                        else -> {
                            val noonMatch = noonMidnightRegex.find(workingTitle)
                            val todayPodMatch = if (noonMatch == null) todayWordPodRegex.find(workingTitle) else null
                            val mealMatch = if (noonMatch == null && todayPodMatch == null) mealPodRegex.find(workingTitle) else null
                            if (noonMatch != null) {
                                val isNoon = noonMatch.groupValues[1].equals("mezzogiorno", ignoreCase = true)
                                startTime = if (isNoon) AppTime(12, 0) else AppTime(0, 0)
                                endTime = durationMinutesOverride?.let { startTime.plusMinutes(it) }
                                workingTitle = workingTitle.removeRange(noonMatch.range).trim()
                            } else if (todayPodMatch != null) {
                                val word = todayPodMatch.groupValues[1].lowercase(Locale.ITALIAN)
                                relativeTimeResolvedDate = today
                                startTime = when {
                                    word.startsWith("stamat") -> AppTime(9, 0)
                                    word == "stasera" -> AppTime(20, 30)
                                    else -> AppTime(22, 0)
                                }
                                endTime = durationMinutesOverride?.let { startTime.plusMinutes(it) }
                                workingTitle = workingTitle.removeRange(todayPodMatch.range).trim()
                            } else if (mealMatch != null) {
                                val meal = mealMatch.groupValues[1].lowercase(Locale.ITALIAN)
                                startTime = if (meal.contains("pranzo")) AppTime(14, 0) else AppTime(21, 0)
                                endTime = durationMinutesOverride?.let { startTime.plusMinutes(it) }
                                workingTitle = workingTitle.removeRange(mealMatch.range).trim()
                            } else {
                                val podMatch = partOfDayRegex.find(workingTitle)
                                if (podMatch != null) {
                                    startTime = when (podMatch.groupValues[1].lowercase(Locale.ITALIAN)) {
                                        "mattina" -> AppTime(9, 0)
                                        "pomeriggio" -> AppTime(15, 0)
                                        else -> AppTime(20, 0)
                                    }
                                    endTime = durationMinutesOverride?.let { startTime.plusMinutes(it) }
                                    workingTitle = workingTitle.removeRange(podMatch.range).trim()
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Detect multi-day date range or single date (with fuzzy month & weekday spelling tolerance)
        var startDate: AppDate? = null
        var endDate: AppDate? = null

        val numRangeMatch = dalAlNumericRegex.find(workingTitle)
        val monthRangeCandidate = if (numRangeMatch == null) {
            dalAlMonthRegex.findAll(workingTitle).firstNotNullOfOrNull { match ->
                val m2 = resolveMonthFuzzy(match.groupValues[4], afterDayNumber = true) ?: return@firstNotNullOfOrNull null
                val m1Raw = match.groupValues[2]
                val m1 = if (m1Raw.isNotBlank()) {
                    resolveMonthFuzzy(m1Raw, afterDayNumber = true) ?: return@firstNotNullOfOrNull null
                } else {
                    m2
                }
                Triple(match, m1, m2)
            }
        } else null
        val sameMonthRangeMatch = if (numRangeMatch == null && monthRangeCandidate == null) dalAlSameMonthRegex.find(workingTitle) else null
        val weekdayRangeCandidate = if (numRangeMatch == null && monthRangeCandidate == null && sameMonthRangeMatch == null) {
            daWeekdayAWeekdayRegex.findAll(workingTitle).firstNotNullOfOrNull { match ->
                val w1 = resolveWeekdayFuzzy(match.groupValues[1]) ?: return@firstNotNullOfOrNull null
                val w2 = resolveWeekdayFuzzy(match.groupValues[2]) ?: return@firstNotNullOfOrNull null
                Triple(match, w1, w2)
            }
        } else null
        val weekendMatch = if (numRangeMatch == null && monthRangeCandidate == null && sameMonthRangeMatch == null && weekdayRangeCandidate == null) weekendRegex.find(workingTitle) else null

        when {
            numRangeMatch != null -> {
                val d1 = numRangeMatch.groupValues[1].toInt()
                val m1 = numRangeMatch.groupValues[2].toInt()
                val y1 = normalizeYear(numRangeMatch.groupValues[3], selectedDate.year)
                val d2 = numRangeMatch.groupValues[4].toInt()
                val m2 = numRangeMatch.groupValues[5].toInt()
                val y2Raw = numRangeMatch.groupValues[6]
                var y2 = normalizeYear(y2Raw, y1)
                val s = buildSafeDate(y1, m1, d1)
                if (s != null) {
                    if (y2Raw.isBlank() && (m2 < m1 || (m2 == m1 && d2 < d1))) y2 = y1 + 1
                    val e = buildSafeDate(y2, m2, d2)
                    if (e != null && e >= s) {
                        startDate = s
                        endDate = e
                        workingTitle = workingTitle.removeRange(numRangeMatch.range).trim()
                    }
                }
            }
            monthRangeCandidate != null -> {
                val (monthRangeMatch, m1, m2) = monthRangeCandidate
                val d1 = monthRangeMatch.groupValues[1].toInt()
                val d2 = monthRangeMatch.groupValues[3].toInt()
                val yExplicit = monthRangeMatch.groupValues[5].toIntOrNull()
                val y1 = yExplicit ?: inferYearForMonth(m1, today)
                val y2 = yExplicit ?: if (m2 < m1 || (m2 == m1 && d2 < d1)) y1 + 1 else y1
                val s = buildSafeDate(y1, m1, d1)
                val e = buildSafeDate(y2, m2, d2)
                if (s != null && e != null && e >= s) {
                    startDate = s
                    endDate = e
                    workingTitle = workingTitle.removeRange(monthRangeMatch.range).trim()
                }
            }
            sameMonthRangeMatch != null -> {
                val d1 = sameMonthRangeMatch.groupValues[1].toInt()
                val d2 = sameMonthRangeMatch.groupValues[2].toInt()
                val s = buildSafeDate(selectedDate.year, selectedDate.month, d1)
                val nextM = AppDate.nextMonth(selectedDate.year, selectedDate.month)
                val e = if (d2 < d1) buildSafeDate(nextM.first, nextM.second, d2) else buildSafeDate(selectedDate.year, selectedDate.month, d2)
                if (s != null && e != null && e >= s) {
                    startDate = s
                    endDate = e
                    workingTitle = workingTitle.removeRange(sameMonthRangeMatch.range).trim()
                }
            }
            weekdayRangeCandidate != null -> {
                val (weekdayRangeMatch, w1, w2) = weekdayRangeCandidate
                val s = nextWeekday(today, w1, includeToday = false)
                val diff = ((w2 - w1) + 7) % 7
                val e = s.plusDays(if (diff == 0) 1 else diff)
                startDate = s
                endDate = e
                workingTitle = workingTitle.removeRange(weekdayRangeMatch.range).trim()
            }
            weekendMatch != null -> {
                val sat = nextWeekday(today, 6, includeToday = true)
                startDate = sat
                endDate = sat.plusDays(1)
                workingTitle = workingTitle.removeRange(weekendMatch.range).trim()
            }
        }

        // Single date expressions ("tra tre giorni", "24 novembbre", "novembbre 24", "18/11", "domani", "mercoeldì")
        if (startDate == null) {
            val pairDaysMatch = pairDaysRegex.find(workingTitle)
            val inDaysMatch = if (pairDaysMatch == null) inDaysRegex.find(workingTitle) else null
            val nextWeekMatch = if (pairDaysMatch == null && inDaysMatch == null) nextWeekRegex.find(workingTitle) else null
            val nextMonthMatch = if (pairDaysMatch == null && inDaysMatch == null && nextWeekMatch == null) nextMonthRegex.find(workingTitle) else null
            val slashMatch = if (pairDaysMatch == null && inDaysMatch == null && nextWeekMatch == null && nextMonthMatch == null) singleSlashRegex.find(workingTitle) else null
            val namedMatchCandidate = if (pairDaysMatch == null && inDaysMatch == null && nextWeekMatch == null && nextMonthMatch == null && slashMatch == null) {
                singleNamedMonthRegex.findAll(workingTitle).firstNotNullOfOrNull { match ->
                    val day = match.groupValues[1].toIntOrNull() ?: return@firstNotNullOfOrNull null
                    if (day !in 1..31) return@firstNotNullOfOrNull null
                    val m = resolveMonthFuzzy(match.groupValues[2], afterDayNumber = true) ?: return@firstNotNullOfOrNull null
                    match to m
                }
            } else null
            val monthFirstCandidate = if (pairDaysMatch == null && inDaysMatch == null && nextWeekMatch == null && nextMonthMatch == null && slashMatch == null && namedMatchCandidate == null) {
                monthFirstNamedRegex.findAll(workingTitle).firstNotNullOfOrNull { match ->
                    val day = match.groupValues[2].toIntOrNull() ?: return@firstNotNullOfOrNull null
                    if (day !in 1..31) return@firstNotNullOfOrNull null
                    val m = resolveMonthFuzzy(match.groupValues[1], afterDayNumber = false) ?: return@firstNotNullOfOrNull null
                    match to m
                }
            } else null
            val relMatch = if (pairDaysMatch == null && inDaysMatch == null && nextWeekMatch == null && nextMonthMatch == null && slashMatch == null && namedMatchCandidate == null && monthFirstCandidate == null) {
                relativeDayRegex.find(workingTitle)
            } else null
            val wdCandidate = if (pairDaysMatch == null && inDaysMatch == null && nextWeekMatch == null && nextMonthMatch == null && slashMatch == null && namedMatchCandidate == null && monthFirstCandidate == null && relMatch == null) {
                weekdayRegex.findAll(workingTitle).firstNotNullOfOrNull { match ->
                    val w = resolveWeekdayFuzzy(match.groupValues[1]) ?: return@firstNotNullOfOrNull null
                    match to w
                }
            } else null

            when {
                pairDaysMatch != null -> {
                    val resolved = today.plusDays(2)
                    startDate = resolved
                    endDate = resolved
                    workingTitle = workingTitle.removeRange(pairDaysMatch.range).trim()
                }
                inDaysMatch != null -> {
                    val qty = parseNumberToken(inDaysMatch.groupValues[1]) ?: 1
                    val unit = inDaysMatch.groupValues[2].lowercase(Locale.ITALIAN)
                    val resolved = when {
                        unit.startsWith("giorn") -> today.plusDays(qty)
                        unit.startsWith("settiman") -> today.plusDays(qty * 7)
                        else -> today.plusMonths(qty)
                    }
                    startDate = resolved
                    endDate = resolved
                    workingTitle = workingTitle.removeRange(inDaysMatch.range).trim()
                }
                nextWeekMatch != null -> {
                    val resolved = nextWeekday(today, 1, includeToday = false)
                    startDate = resolved
                    endDate = resolved
                    workingTitle = workingTitle.removeRange(nextWeekMatch.range).trim()
                }
                nextMonthMatch != null -> {
                    val resolved = today.plusMonths(1)
                    startDate = resolved
                    endDate = resolved
                    workingTitle = workingTitle.removeRange(nextMonthMatch.range).trim()
                }
                slashMatch != null -> {
                    val d = slashMatch.groupValues[1].toInt()
                    val m = slashMatch.groupValues[2].toInt()
                    val y = normalizeYear(slashMatch.groupValues[3], inferYearForMonth(m, today))
                    buildSafeDate(y, m, d)?.let {
                        startDate = it
                        endDate = it
                        workingTitle = workingTitle.removeRange(slashMatch.range).trim()
                    }
                }
                namedMatchCandidate != null -> {
                    val (namedMatch, m) = namedMatchCandidate
                    val d = namedMatch.groupValues[1].toInt()
                    val y = namedMatch.groupValues[3].toIntOrNull() ?: inferYearForMonth(m, today)
                    buildSafeDate(y, m, d)?.let {
                        startDate = it
                        endDate = it
                        workingTitle = workingTitle.removeRange(namedMatch.range).trim()
                    }
                }
                monthFirstCandidate != null -> {
                    val (mfMatch, m) = monthFirstCandidate
                    val d = mfMatch.groupValues[2].toInt()
                    val y = mfMatch.groupValues[3].toIntOrNull() ?: inferYearForMonth(m, today)
                    buildSafeDate(y, m, d)?.let {
                        startDate = it
                        endDate = it
                        workingTitle = workingTitle.removeRange(mfMatch.range).trim()
                    }
                }
                relMatch != null -> {
                    val word = normalizeAccentFree(relMatch.groupValues[1])
                    val resolved = when {
                        word.startsWith("og") -> today
                        word.startsWith("dopo") || word.startsWith("dopd") || word.startsWith("posd") -> today.plusDays(2)
                        word.startsWith("dom") -> today.plusDays(1)
                        else -> selectedDate
                    }
                    startDate = resolved
                    endDate = resolved
                    workingTitle = workingTitle.removeRange(relMatch.range).trim()
                }
                wdCandidate != null -> {
                    val (wdMatch, w) = wdCandidate
                    val resolved = nextWeekday(today, w, includeToday = false)
                    startDate = resolved
                    endDate = resolved
                    workingTitle = workingTitle.removeRange(wdMatch.range).trim()
                }
            }
        }

        val baseStart = startDate ?: relativeTimeResolvedDate ?: if (recurrenceType != RecurrenceType.NONE && recurrenceWeekdays.isNotEmpty()) {
            recurrenceWeekdays.minOf { nextWeekday(today, it, includeToday = true) }
        } else {
            selectedDate
        }
        val baseEnd = endDate ?: baseStart
        val spanDays = AppDate.daysBetween(baseStart, baseEnd).coerceAtLeast(0)

        // Resolve "dopo scuola" / "prima di scuola" using the actual school schedule for baseStart
        if (schoolTimeCue != SchoolTimeCue.NONE && !isBirthday) {
            val daySched = schedule?.effectiveDaySchedule(baseStart)?.takeIf { it.enabled }
                ?: schedule?.daySchedule(baseStart.dayOfWeek())?.takeIf { it.enabled }
            val resolvedSchoolTime = when (schoolTimeCue) {
                SchoolTimeCue.AFTER_SCHOOL -> AppTime.parse(daySched?.endTime ?: "13:20") ?: AppTime(13, 20)
                SchoolTimeCue.BEFORE_SCHOOL -> AppTime.parse(daySched?.startTime ?: "08:15") ?: AppTime(8, 15)
                SchoolTimeCue.NONE -> null
            }
            if (resolvedSchoolTime != null) {
                startTime = resolvedSchoolTime
                endTime = durationMinutesOverride?.let { resolvedSchoolTime.plusMinutes(it) }
            }
        }

        val isAllDay = when {
            isBirthday -> true
            turnsOffSchool && startTime == null -> true
            baseEnd > baseStart && startTime == null -> true
            startTime != null -> false
            else -> true
        }

        val finalStartTime = if (isAllDay) null else startTime
        val finalEndTime = if (isAllDay) null else endTime
        val fallbackTitle = when {
            turnsOffSchool -> "A casa da scuola"
            schoolTimeCue == SchoolTimeCue.AFTER_SCHOOL -> "Impegno dopo scuola"
            schoolTimeCue == SchoolTimeCue.BEFORE_SCHOOL -> "Impegno prima di scuola"
            else -> trimmed
        }
        val cleanedTitle = cleanTitle(workingTitle, fallbackTitle, isBirthday)

        val detectedSubject = detectSubject(cleanedTitle, category)

        // 7. Expand recurrences if requested (explicit count, "ogni...", or duration span)
        val periodSpan = explicitPeriodSpan
        val repeatCount = explicitRepeatCount

        var effectiveBaseEnd = baseEnd
        val effectiveRecurrence = when {
            recurrenceType != RecurrenceType.NONE -> recurrenceType
            repeatCount != null && repeatCount > 1 -> RecurrenceType.WEEKLY
            periodSpan != null -> when (periodSpan.unit) {
                RecurrenceSpanUnit.DAYS -> {
                    // "Vacanza per 3 giorni" (without "ogni giorno") -> single multi-day event spanning N days
                    if (effectiveBaseEnd == baseStart && periodSpan.value > 1) {
                        effectiveBaseEnd = baseStart.plusDays((periodSpan.value - 1).coerceIn(0, 365))
                    }
                    RecurrenceType.NONE
                }
                RecurrenceSpanUnit.WEEKS -> RecurrenceType.WEEKLY
                RecurrenceSpanUnit.MONTHS -> RecurrenceType.MONTHLY
                RecurrenceSpanUnit.YEARS -> RecurrenceType.YEARLY
            }
            else -> RecurrenceType.NONE
        }
        val effectiveSpanDays = AppDate.daysBetween(baseStart, effectiveBaseEnd).coerceAtLeast(0)
        val effectiveIsAllDay = if (effectiveBaseEnd > baseStart && startTime == null) true else isAllDay

        if (effectiveRecurrence == RecurrenceType.NONE) {
            return listOf(
                ParsedEventDraft(
                    title = cleanedTitle,
                    category = category,
                    startDate = baseStart,
                    endDate = effectiveBaseEnd,
                    allDay = effectiveIsAllDay,
                    startTime = if (effectiveIsAllDay) null else finalStartTime,
                    endTime = if (effectiveIsAllDay) null else finalEndTime,
                    turnsOffSchoolForDay = turnsOffSchool,
                    subject = detectedSubject
                )
            )
        }

        val occurrenceDates = if (repeatCount != null) {
            generateRecurrenceDates(
                startDate = baseStart,
                recurrenceType = effectiveRecurrence,
                weekdays = recurrenceWeekdays,
                count = repeatCount.coerceIn(1, MAX_RECURRENCE_OCCURRENCES)
            )
        } else if (periodSpan != null) {
            val endExclusive = resolveSpanEndExclusive(baseStart, periodSpan.value, periodSpan.unit)
            generateRecurrenceDatesUntil(
                startDate = baseStart,
                recurrenceType = effectiveRecurrence,
                weekdays = recurrenceWeekdays,
                endExclusive = endExclusive,
                maxCount = MAX_RECURRENCE_OCCURRENCES
            )
        } else {
            val defaultCount = when (effectiveRecurrence) {
                RecurrenceType.DAILY -> 5
                RecurrenceType.WEEKLY -> 4
                RecurrenceType.MONTHLY -> 3
                RecurrenceType.YEARLY -> 2
                RecurrenceType.NONE -> 1
            }
            generateRecurrenceDates(
                startDate = baseStart,
                recurrenceType = effectiveRecurrence,
                weekdays = recurrenceWeekdays,
                count = defaultCount
            )
        }

        val prefix = recurrenceLabelPrefix ?: effectiveRecurrence.labelItalian
        return occurrenceDates.mapIndexed { idx, occStart ->
            ParsedEventDraft(
                title = cleanedTitle,
                category = category,
                startDate = occStart,
                endDate = occStart.plusDays(effectiveSpanDays),
                allDay = effectiveIsAllDay,
                startTime = if (effectiveIsAllDay) null else finalStartTime,
                endTime = if (effectiveIsAllDay) null else finalEndTime,
                recurrenceLabel = "$prefix (${idx + 1}/${occurrenceDates.size})",
                turnsOffSchoolForDay = turnsOffSchool,
                subject = detectedSubject
            )
        }
    }

    fun resolveSpanEndExclusive(
        startDate: AppDate,
        value: Int,
        unit: RecurrenceSpanUnit
    ): AppDate {
        val safeVal = value.coerceIn(1, 365)
        return when (unit) {
            RecurrenceSpanUnit.DAYS -> startDate.plusDays(safeVal)
            RecurrenceSpanUnit.WEEKS -> startDate.plusDays(safeVal * 7)
            RecurrenceSpanUnit.MONTHS -> startDate.plusMonths(safeVal)
            RecurrenceSpanUnit.YEARS -> startDate.plusYears(safeVal)
        }
    }

    fun generateRecurrenceDatesUntil(
        startDate: AppDate,
        recurrenceType: RecurrenceType,
        weekdays: List<Int> = emptyList(),
        endExclusive: AppDate,
        maxCount: Int = MAX_RECURRENCE_OCCURRENCES
    ): List<AppDate> {
        val safeMax = maxCount.coerceIn(1, MAX_RECURRENCE_OCCURRENCES)
        if (endExclusive <= startDate) return listOf(startDate)
        return when (recurrenceType) {
            RecurrenceType.NONE -> listOf(startDate)
            RecurrenceType.DAILY -> {
                val dates = mutableListOf<AppDate>()
                var cursor = startDate
                while (cursor < endExclusive && dates.size < safeMax) {
                    dates.add(cursor)
                    cursor = cursor.plusDays(1)
                }
                if (dates.isEmpty()) listOf(startDate) else dates
            }
            RecurrenceType.WEEKLY -> {
                if (weekdays.size <= 1) {
                    val anchor = if (weekdays.size == 1) {
                        nextWeekday(startDate, weekdays.first(), includeToday = true)
                    } else {
                        startDate
                    }
                    val dates = mutableListOf<AppDate>()
                    var cursor = anchor
                    while (cursor < endExclusive && dates.size < safeMax) {
                        dates.add(cursor)
                        cursor = cursor.plusDays(7)
                    }
                    if (dates.isEmpty()) listOf(anchor) else dates
                } else {
                    val sorted = weekdays.distinct().sorted()
                    val dates = mutableListOf<AppDate>()
                    var cursor = startDate
                    var guard = 0
                    val maxDaysScan = safeMax * 7
                    while (cursor < endExclusive && dates.size < safeMax && guard < maxDaysScan) {
                        if (cursor.dayOfWeek() in sorted) {
                            dates.add(cursor)
                        }
                        cursor = cursor.plusDays(1)
                        guard++
                    }
                    if (dates.isEmpty()) listOf(startDate) else dates
                }
            }
            RecurrenceType.MONTHLY -> {
                val dates = mutableListOf<AppDate>()
                var i = 0
                while (dates.size < safeMax) {
                    val candidate = startDate.plusMonths(i)
                    if (candidate >= endExclusive) break
                    dates.add(candidate)
                    i++
                }
                if (dates.isEmpty()) listOf(startDate) else dates
            }
            RecurrenceType.YEARLY -> {
                val dates = mutableListOf<AppDate>()
                var i = 0
                while (dates.size < safeMax) {
                    val candidate = startDate.plusYears(i)
                    if (candidate >= endExclusive) break
                    dates.add(candidate)
                    i++
                }
                if (dates.isEmpty()) listOf(startDate) else dates
            }
        }
    }

    fun generateRecurrenceDates(
        startDate: AppDate,
        recurrenceType: RecurrenceType,
        weekdays: List<Int> = emptyList(),
        count: Int
    ): List<AppDate> {
        val safeCount = count.coerceIn(1, MAX_RECURRENCE_OCCURRENCES)
        return when (recurrenceType) {
            RecurrenceType.NONE -> listOf(startDate)
            RecurrenceType.DAILY -> (0 until safeCount).map { startDate.plusDays(it) }
            RecurrenceType.WEEKLY -> {
                if (weekdays.size <= 1) {
                    val anchor = if (weekdays.size == 1) {
                        nextWeekday(startDate, weekdays.first(), includeToday = true)
                    } else {
                        startDate
                    }
                    (0 until safeCount).map { anchor.plusDays(it * 7) }
                } else {
                    val sorted = weekdays.distinct().sorted()
                    val dates = mutableListOf<AppDate>()
                    var cursor = startDate
                    var guard = 0
                    val maxScanDays = safeCount * 7 + 14
                    while (dates.size < safeCount && guard < maxScanDays) {
                        if (cursor.dayOfWeek() in sorted) {
                            dates.add(cursor)
                        }
                        cursor = cursor.plusDays(1)
                        guard++
                    }
                    dates
                }
            }
            RecurrenceType.MONTHLY -> (0 until safeCount).map { startDate.plusMonths(it) }
            RecurrenceType.YEARLY -> (0 until safeCount).map { startDate.plusYears(it) }
        }
    }

    private fun parseMinuteToken(raw: String): Int {
        if (raw.isBlank()) return 0
        return when (raw.lowercase(Locale.ITALIAN)) {
            "mezza", "mezzo" -> 30
            else -> raw.toIntOrNull()?.coerceIn(0, 59) ?: 0
        }
    }

    private fun parseNumberToken(raw: String): Int? {
        val cleaned = raw.trim().lowercase(Locale.ITALIAN)
        return cleaned.toIntOrNull() ?: italianNumbers[cleaned]
    }

    private fun cleanTitle(candidate: String, fallback: String, isBirthday: Boolean): String {
        var cleaned = candidate
            .replace(cleanBirthdayTypoRegex, "Compleanno")
            .replace(cleanExamTypoRegex, "Verifica")
            .replace(cleanInterroTypoRegex, "Interrogazione")
            .replace(cleanHomeworkTypoRegex, "Compito")
            .replace(cleanExercisesTypoRegex, "Esercizi")
            .replace(cleanReviewTypoRegex, "Ripasso")
            .replace(cleanCommandPrefixRegex, "")
            .replace(multiSpaceRegex, " ")
            .replace(trailingPunctRegex, "")
            .replace(leadingPunctRegex, "")
            .replace(trailingPrepRegex, "")
            .replace(leadingPrepRegex, "")
            .trim()

        if (cleaned.isBlank()) {
            cleaned = if (isBirthday) "Compleanno" else fallback
        }
        return cleaned.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.ITALIAN) else it.toString()
        }.take(120)
    }

    private val nonCreateIntentRegex = Regex(
        "$WB_START(" +
            "elimina(mi|lo|la|li|le)?|eliminare|cancella(mi|lo|la|li|le)?|cancellare|rimuovi(mi|lo|la|li|le)?|rimuovere|togli(mi|lo|la|li|le)?|togliere|svuota|pulisci|" +
            "sposta(mi|lo|la|li|le)?|spostare|rimanda(mi|lo|la|li|le)?|rimandare|posticipa(mi|lo|la|li|le)?|posticipare|anticipa(mi|lo|la|li|le)?|anticipare|riprogramma(mi|lo|la|li|le)?|riprogrammare|" +
            "modifica(mi|lo|la|li|le)?|modificare|cambia(mi|lo|la|li|le)?|cambiare|aggiorna(mi|lo|la|li|le)?|aggiornare|rinomina(mi|lo|la|li|le)?|rinominare|" +
            "segna(mi|lo|la|li|le)?|segnare|completa(mi|lo|la|li|le)?|completare|completato|completata|completati|completate|" +
            "fatto|fatta|fatti|finito|finita|riapri(re)?|annulla(re)?|riattiva(re)?|riprendi|spegni|accendi|" +
            "cosa\\s+ho|che\\s+cosa\\s+ho|cosa\\s+c['’]?[eè]|che\\s+impegni|ho\\s+qualcosa|ho\\s+impegni|" +
            "quali\\s+|quanti\\s+|quante\\s+|quando\\s+ho|quando\\s+c['’]?[eè]|quanto\\s+manca|tra\\s+quanto|che\\s+giorno|a\\s+che\\s+ora|" +
            "che\\s+media|media\\s+ho|che\\s+voti|miei\\s+voti|ho\\s+preso|metti\\s+voto|cosa\\s+devo|cosa\\s+porto|zaino|" +
            "com['’]?[eè]|come\\s+[eè]|come\\s+sono|come\\s+funziona|come\\s+si\\s+|cos['’]?[eè]|perch[eé]|spiega(mi)?|" +
            "sono\\s+libero|tempo\\s+libero|mostra(mi)?|dimmi|elenca(mi)?|trova(mi)?|cerca|riassumi(mi)?|riepilogo|" +
            "aiuta(mi)?|organizza(mi)?|pianifica(mi)?|consiglia(mi)?|suggerisci(mi)?|controlla(mi)?|fammi|creami\\s+un\\s+piano" +
        ")$WB_END",
        RegexOption.IGNORE_CASE
    )

    fun looksLikeNonCreateCommandOrQuestion(rawInput: String): Boolean {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return false
        if (trimmed.contains("?")) return true
        val normalized = normalizeAccentFree(trimmed)
        return nonCreateIntentRegex.containsMatchIn(normalized)
    }

    /**
     * Heuristic deciding whether cloud Gemini can add value over the instant local offline engine.
     * Clear, concise event-creation commands execute locally in <2ms; questions, edits, deletes,
     * completions, checklists, or complex prose route to Gemini when online.
     */
    fun needsCloudAiRefinement(
        rawInput: String,
        localDrafts: List<ParsedEventDraft>
    ): Boolean {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank() || localDrafts.isEmpty()) return true
        if (looksLikeNonCreateCommandOrQuestion(trimmed)) return true
        if (trimmed.length > 75) return true

        val wordCount = trimmed.split(whitespaceSplitRegex).count { it.isNotBlank() }
        if (wordCount > 11) return true

        val normalized = normalizeAccentFree(trimmed)
        val complexCues = listOf(
            "forse", "circa", "appena", "quando", "prima che", "dopo che",
            "oppure", "tranne", "eccetto", "alterni", "lavorativ",
            "ultimo giorno", "fine mese", "fine settimana prossima",
            "invece", "dipende", "se non", "checklist", "sotto-attivita", "con nota"
        )
        if (complexCues.any { normalized.contains(it) }) return true

        // If title contains suspicious unresolved temporal fragments that weren't extracted
        if (unresolvedTimeHintRegex.containsMatchIn(normalized)) return true

        return false
    }

    private fun normalizeYear(raw: String, defaultYear: Int): Int {
        if (raw.isBlank()) return defaultYear
        val parsed = raw.toIntOrNull() ?: return defaultYear
        return if (parsed < 100) 2000 + parsed else parsed
    }

    private fun inferYearForMonth(month: Int, today: AppDate): Int =
        if (month < today.month - 1) today.year + 1 else today.year

    private fun nextWeekday(from: AppDate, targetDayOfWeek: Int, includeToday: Boolean): AppDate {
        val currentDow = from.dayOfWeek()
        var diff = (targetDayOfWeek - currentDow + 7) % 7
        if (diff == 0 && !includeToday) diff = 7
        return from.plusDays(diff)
    }

    private fun buildSafeDate(year: Int, month: Int, day: Int): AppDate? {
        if (month !in 1..12) return null
        val maxDay = AppDate.daysInMonth(year, month)
        if (day !in 1..maxDay) return null
        return AppDate(year, month, day)
    }

    private val canonicalMonths = listOf(
        "gennaio" to 1,
        "febbraio" to 2,
        "marzo" to 3,
        "aprile" to 4,
        "maggio" to 5,
        "giugno" to 6,
        "luglio" to 7,
        "agosto" to 8,
        "settembre" to 9,
        "ottobre" to 10,
        "novembre" to 11,
        "dicembre" to 12
    )

    private val canonicalWeekdays = listOf(
        "lunedi" to 1,
        "martedi" to 2,
        "mercoledi" to 3,
        "giovedi" to 4,
        "venerdi" to 5,
        "sabato" to 6,
        "domenica" to 7
    )

    private val nonDatePersonNames = setOf(
        "marco", "mario", "marta", "maria", "marina", "marino",
        "giulia", "giulio", "luca", "lorenzo", "domenico",
        "martino", "martina", "federico", "valerio", "veronica",
        "monica", "matteo", "matte", "giorgio", "giorgia",
        "sabrina", "giovanni", "giovanna"
    )

    private val nonMonthStopWords = nonDatePersonNames + setOf(
        "di", "del", "della", "alle", "dalle", "al", "il", "lo", "la",
        "per", "con", "su", "in", "da", "e", "o", "ore", "ora",
        "min", "minuti", "minuto", "giorno", "giorni", "settimana", "settimane",
        "mese", "mesi", "anno", "anni", "mattina", "pomeriggio", "sera", "notte",
        "oggi", "domani", "dopodomani", "volte", "volta", "casa", "scuola",
        "classe", "compito", "compiti", "verifica", "verifi", "interro",
        "interrogazione", "esame", "papa", "mamma", "nonna", "nonno", "festa",
        "pagine", "pagina", "esercizi", "esercizio", "studenti", "punti",
        "lunedi", "martedi", "mercoledi", "giovedi", "venerdi", "sabato", "domenica"
    )

    private val nonWeekdayStopWords = nonDatePersonNames + setOf(
        "giorno", "giorni", "mese", "mesi", "anno", "anni",
        "mattina", "pomeriggio", "sera", "notte", "scuola", "compiti",
        "verifica", "verifi", "interro", "interrogazione", "esame", "oggi",
        "domani", "dopodomani", "compleanno", "colpeanno", "nonna", "nonno"
    )

    private fun containsFuzzyExamKeyword(lowerText: String): Boolean {
        val tokens = lowerText.split(nonLettersSplitRegex).filter { it.length >= 5 }
        val examTargets = listOf("verifica", "verifiche", "interrogazione", "interrogazioni")
        return tokens.any { tok ->
            val norm = collapseRepeats(normalizeAccentFree(tok))
            if (norm == "verifi" || norm == "interro") return@any true
            examTargets.any { target ->
                val collapsedTarget = collapseRepeats(target)
                val d = osaDistance(norm, collapsedTarget)
                (target.length >= 10 && d <= 2) || (target.length < 10 && d <= 1)
            }
        }
    }

    private fun resolveMonthFuzzy(rawToken: String, afterDayNumber: Boolean): Int? {
        val clean = rawToken.trim { !it.isLetter() }
        if (clean.length < 3) return null
        val norm = normalizeAccentFree(clean)
        monthMap[norm]?.let { return it }
        if (norm in nonMonthStopWords) return null
        if (canonicalWeekdays.any { it.first == norm }) return null

        val collapsedInput = collapseRepeats(norm)
        var bestMonth: Int? = null
        var bestCollapsedDist = Int.MAX_VALUE
        var bestRawDist = Int.MAX_VALUE

        for ((canonical, monthNum) in canonicalMonths) {
            val collapsedTarget = collapseRepeats(canonical)
            val dCollapsed = osaDistance(collapsedInput, collapsedTarget)
            val dRaw = osaDistance(norm, canonical)

            val matches = when {
                dCollapsed == 0 -> true
                afterDayNumber -> {
                    val maxAllowed = if (canonical.length >= 6) 2 else 1
                    dCollapsed <= maxAllowed &&
                        norm.length >= 4 &&
                        (norm.first() == canonical.first() || dCollapsed <= 1)
                }
                else -> {
                    norm.length >= 5 &&
                        canonical.length >= 5 &&
                        dCollapsed <= 1 &&
                        norm.first() == canonical.first()
                }
            }

            if (matches && (dCollapsed < bestCollapsedDist || (dCollapsed == bestCollapsedDist && dRaw < bestRawDist))) {
                bestCollapsedDist = dCollapsed
                bestRawDist = dRaw
                bestMonth = monthNum
            }
        }
        return bestMonth
    }

    private fun resolveWeekdayFuzzy(rawToken: String): Int? {
        val clean = rawToken.trim { !it.isLetter() }
        if (clean.length < 4) return null
        val norm = normalizeAccentFree(clean)
        weekdayMap[norm]?.let { return it }
        if (norm in nonWeekdayStopWords) return null
        if (monthMap.containsKey(norm)) return null

        val collapsedInput = collapseRepeats(norm)
        var bestDay: Int? = null
        var bestCollapsedDist = Int.MAX_VALUE
        var bestRawDist = Int.MAX_VALUE

        for ((canonical, dayNum) in canonicalWeekdays) {
            val collapsedTarget = collapseRepeats(canonical)
            val dCollapsed = osaDistance(collapsedInput, collapsedTarget)
            val dRaw = osaDistance(norm, canonical)

            val matches = when {
                dCollapsed == 0 -> true
                dCollapsed == 1 && norm.length >= 5 -> true
                dCollapsed == 2 && canonical.length >= 8 && norm.length >= 6 && norm.first() == canonical.first() -> true
                else -> false
            }

            if (matches && (dCollapsed < bestCollapsedDist || (dCollapsed == bestCollapsedDist && dRaw < bestRawDist))) {
                bestCollapsedDist = dCollapsed
                bestRawDist = dRaw
                bestDay = dayNum
            }
        }
        return bestDay
    }

    private fun normalizeAccentFree(raw: String): String {
        val lower = raw.lowercase(Locale.ITALIAN)
        val sb = StringBuilder(lower.length)
        for (ch in lower) {
            sb.append(
                when (ch) {
                    'à', 'á' -> 'a'
                    'è', 'é' -> 'e'
                    'ì', 'í' -> 'i'
                    'ò', 'ó' -> 'o'
                    'ù', 'ú' -> 'u'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    private fun collapseRepeats(s: String): String {
        if (s.isEmpty()) return s
        val sb = StringBuilder(s.length)
        var prev = '\u0000'
        for (ch in s) {
            if (ch != prev) {
                sb.append(ch)
                prev = ch
            }
        }
        return sb.toString()
    }

    /** Optimal String Alignment (Damerau-Levenshtein) distance handling typos + letter swaps as 1 edit. */
    private fun osaDistance(a: String, b: String): Int {
        val n = a.length
        val m = b.length
        if (n == 0) return m
        if (m == 0) return n
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j
        for (i in 1..n) {
            for (j in 1..m) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = minOf(best, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = best
            }
        }
        return dp[n][m]
    }
}
