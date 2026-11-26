package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import com.example.domain.ParsedEventDraft
import com.example.domain.RecurrenceSpanUnit
import com.example.domain.RecurrenceType
import com.example.domain.SmartEventParser
import com.example.domain.StudyStatsCalculator
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.ChecklistItem
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONException
import org.json.JSONObject
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.roundToInt

data class AiParsedResult(
    val drafts: List<ParsedEventDraft>,
    val note: String?,
    val isOffline: Boolean = false,
    val fromCache: Boolean = false
)

enum class AiCommandAction {
    CREATE_EVENTS,
    UPDATE_EVENTS,
    DELETE_EVENTS,
    SET_COMPLETED,
    SKIP_SCHOOL,
    RESTORE_SCHOOL,
    ANSWER_QUESTION;

    companion object {
        fun fromRaw(raw: String?): AiCommandAction =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: CREATE_EVENTS
    }
}

data class AiEventMutation(
    val targetEventId: String,
    val targetTitlePreview: String? = null,
    val newTitle: String? = null,
    val newCategory: EventCategory? = null,
    val newStartDate: AppDate? = null,
    val newEndDate: AppDate? = null,
    val newAllDay: Boolean? = null,
    val newStartTime: AppTime? = null,
    val newEndTime: AppTime? = null,
    val clearTime: Boolean = false,
    val notes: String? = null,
    val subject: String? = null,
    val completed: Boolean? = null,
    val grade: Double? = null,
    val checklistItems: List<String>? = null
)

data class AiSeriesFilter(
    val titleContains: String? = null,
    val category: EventCategory? = null,
    val dateFrom: AppDate? = null,
    val dateTo: AppDate? = null
) {
    val hasAnyCriteria: Boolean
        get() = !titleContains.isNullOrBlank() || category != null || dateFrom != null || dateTo != null
}

data class AiAssistantResult(
    val action: AiCommandAction,
    val drafts: List<ParsedEventDraft> = emptyList(),
    val mutations: List<AiEventMutation> = emptyList(),
    val targetEventIds: List<String> = emptyList(),
    val seriesFilter: AiSeriesFilter? = null,
    val completedValue: Boolean = true,
    val schoolDates: List<AppDate> = emptyList(),
    val answerText: String? = null,
    val note: String? = null,
    val isOffline: Boolean = false,
    val fromCache: Boolean = false
)

object AiEventParser {

    private const val TAG = "AiEventParser"
    private const val MODEL_NAME = "gemini-3.8-flash"
    private const val VISION_MODEL_NAME = "gemini-3.8-flash"
    private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
    private const val TIMEOUT_MS = 60_000L
    private const val VISION_TIMEOUT_MS = 60_000L
    private const val MAX_OUTPUT_TOKENS = 8192
    private const val MAX_CACHE_ENTRIES = 48

    private val prewarmed = AtomicBoolean(false)
    private val prewarmScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stageModelCache = ConcurrentHashMap<String, GenerativeModel>()

    private val cacheLock = Any()
    private val responseCache = object : LinkedHashMap<String, AiParsedResult>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, AiParsedResult>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    private val assistantCache = object : LinkedHashMap<String, AiAssistantResult>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, AiAssistantResult>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    internal const val SYSTEM_INSTRUCTION = """
Sei il parser rapido di SmartCalendar (calendario scolastico italiano).
Converti il testo utente in JSON valido secondo lo schema.
Regole:
1. Correggi errori di battitura italiani (es. novembbre->novembre, verifi->verifica, interro->interrogazione, colpeanno->compleanno).
2. Rimuovi dal "title" date, orari e ripetizioni, mantenendo soggetto/materia (es. "Verifica di Matematica").
3. Categorie: EXAM (verifiche, interrogazioni, esami, quiz), HOMEWORK (compiti, esercizi, studiare, ripassare, tema, ricerca), BIRTHDAY (compleanni/onomastici/anniversari -> SEMPRE allDay=true, startTime=null, endTime=null), GENERAL (altro).
4. Orari: se c'è solo inizio ("alle 17", "tra mezz'ora"), startTime="HH:mm" e endTime=null. Imposta endTime SOLO per intervalli o durate esplicite ("dalle 15 alle 17", "per 2 ore"). "dopo scuola"/"all'uscita" = fine scuola del giorno; "prima di scuola"/"all'entrata" = inizio scuola. Nessun orario -> allDay=true.
5. Date: calcola espressioni relative ("oggi", "domani", "dopodomani", "tra X giorni/ore/minuti", giorni settimana, date) rispetto a Oggi e Ora; senza data esplicita usa Selezionato.
6. Eventi multipli/ripetizioni: estrai più eventi o espandi ripetizioni (max 60) con "recurrenceLabel" breve.
7. Assenze scuola ("a casa da scuola", "niente scuola", "non vado a scuola", "scuola chiusa"): turnsOffSchoolForDay=true, category=GENERAL, allDay=true, startTime=null, endTime=null, title="A casa da scuola". Altrimenti turnsOffSchoolForDay=false.
"""

    internal const val ASSISTANT_SYSTEM_INSTRUCTION = """
Sei l'assistente intelligente integrato di SmartCalendar (calendario scolastico e personale italiano).
Ricevi la richiesta dell'utente insieme al contesto reale del calendario (eventi esistenti con ID, note, checklist, voti, serie ripetute, orario settimanale e assenze).
Capisci l'intento reale anche da frasi colloquiali, abbreviate o con errori di battitura, scegli con precisione "action" e compila SOLO i campi pertinenti in JSON valido:

1. action="CREATE_EVENTS": quando l'utente vuole aggiungere/creare/ricordare uno o più nuovi impegni, compiti, verifiche, compleanni o eventi ricorrenti.
   - Risolvi date relative ("oggi", "domani", "prossimo venerdì", "tra 3 giorni", "settimana prossima"...) rispetto a Oggi e Ora; se manca una data usa Selezionato.
   - Correggi errori di battitura italiani nel titolo pulito.
   - Categorie: EXAM (verifiche/interrogazioni/esami/test), HOMEWORK (compiti/esercizi/studiare/ripassare), BIRTHDAY (compleanni -> SEMPRE allDay=true), GENERAL (altro).
   - Orari: startTime="HH:mm". endTime=null a meno di durata o intervallo esplicito ("dalle 15 alle 17", "per 2 ore"). "dopo scuola"/"all'uscita" -> ora di fine scuola del giorno; "prima di scuola" -> inizio scuola.
   - Ricorrenze (IMPORTANTE): per eventi ripetuti (es. "evento per 3 anni ogni giorno", "palestra ogni lunedì e mercoledì per 2 mesi", "nuoto ogni martedì fino al 15 giugno", "ogni settimana x5"), inserisci UN solo oggetto in "events" e compila "recurrence" (type, weekdays 1..7, repeatCount oppure durationValue + durationUnit oppure untilDate YYYY-MM-DD). L'app espanderà automaticamente tutte le occorrenze!
   - Se l'utente elenca cose da fare o argomenti per l'evento (es. "ripassa cap 1, esercizi pag 20"), mettili in "checklistItems".
   - Assenze ("non vado a scuola", "a casa da scuola", "niente scuola"): turnsOffSchoolForDay=true, category="GENERAL", allDay=true.

2. action="UPDATE_EVENTS": quando vuole spostare ("sposta verifica diritto a venerdì", "rimanda a lunedì"), cambiare orario/titolo/categoria/note/materia, inserire un voto ("ho preso 8 nella verifica di storia") o aggiornare la checklist di eventi ESISTENTI nel contesto.
   - Compila "mutations" usando gli ID esatti dal contesto ("targetEventId"). Compila SOLO i campi da modificare, lascia gli altri null.

3. action="DELETE_EVENTS": quando vuole eliminare/cancellare/rimuovere eventi ESISTENTI ("elimina verifica di domani", "cancella tutti gli eventi chiamati Evento").
   - Usa "targetEventIds" con gli ID esatti dal contesto E/O "seriesFilter" (titleContains, category, dateFrom, dateTo) se l'utente vuole cancellare un'intera serie o tutti gli eventi con un certo titolo/periodo.

4. action="SET_COMPLETED": quando dice che ha finito/completato un compito o verifica ("ho finito i compiti di storia", "segna completata verifica"), oppure vuole riaprirlo ("completedValue": false).
   - Usa "targetEventIds" e/o "seriesFilter" con gli eventi corrispondenti dal contesto.

5. action="SKIP_SCHOOL" / action="RESTORE_SCHOOL": quando chiede di spegnere o riattivare solo orario/notifica scolastica per date precise ("schoolDates": ["YYYY-MM-DD"]).

6. action="ANSWER_QUESTION": per QUALSIASI domanda, analisi, riepilogo, controllo orario/zaino/voti/media, ricerca tempo libero, piano di studio, consigli o spiegazioni scolastiche ("cosa ho questa settimana?", "quando ho la prossima verifica?", "che media ho in matematica?", "cosa devo portare domani nello zaino?", "come posso organizzare lo studio?", "spiegami le equazioni di secondo grado").
   - Scrivi una risposta chiara, naturale, utile e completa in italiano dentro "answerText".
   - Quando citi eventi, compiti, orari, zaino o voti dell'utente basati ESCLUSIVAMENTE sui dati reali nel contesto (mai inventare eventi o voti inesistenti). Per domande di studio o spiegazioni didattiche puoi usare liberamente le tue conoscenze per aiutare lo studente. Lascia "events" vuoto!

NON creare MAI un evento finto quando l'utente fa una domanda o chiede di modificare/eliminare/completare!
"""

    internal const val VISION_SYSTEM_INSTRUCTION = """
Sei il lettore visivo di diari scolastici, lavagne, schede e circolari di SmartCalendar.
Analizza l'immagine caricata e trascrivi TUTTI i compiti, le verifiche, gli esami, le gite, i ricevimenti o le date rilevanti in JSON valido secondo lo schema.
Regole:
1. Mantieni titoli puliti in italiano (es. "Compiti di Storia: pag. 42-45" o "Verifica di Inglese"). Metti pagine, capitoli o dettagli secondari in "notes".
2. Risolvi le date scritte in alto sulla pagina del diario o accanto alle righe rispetto a Oggi e al contesto dell'anno scolastico; se manca la data per una riga usa la data dell'intestazione della pagina o Selezionato.
3. Categorie: EXAM per verifiche/interrogazioni/compiti in classe/test/quiz; HOMEWORK per compiti/esercizi/studiare/leggere; BIRTHDAY per compleanni; GENERAL per avvisi, circolari o uscite.
4. Orari: se non c'è un orario specifico nell'immagine, imposta allDay=true, startTime=null, endTime=null.
5. In "aiNote" riassumi brevemente in italiano quanti impegni hai letto dall'immagine.
"""

    private val eventItemSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Titolo pulito in italiano senza date/orari."),
            "category" to Schema.enumeration(
                values = listOf("EXAM", "HOMEWORK", "BIRTHDAY", "GENERAL"),
                description = "Categoria evento."
            ),
            "startDate" to Schema.string(description = "Data inizio YYYY-MM-DD."),
            "endDate" to Schema.string(description = "Data fine YYYY-MM-DD."),
            "allDay" to Schema.boolean(description = "true se tutto il giorno o compleanno."),
            "startTime" to Schema.string(description = "HH:mm 24h o null.", nullable = true),
            "endTime" to Schema.string(description = "HH:mm 24h solo se intervallo/durata espliciti, altrimenti null.", nullable = true),
            "notes" to Schema.string(description = "Dettagli extra o null.", nullable = true),
            "subject" to Schema.string(description = "Materia scolastica breve (es. Matematica, Storia) o null.", nullable = true),
            "recurrenceLabel" to Schema.string(description = "Etichetta breve ricorrenza o null.", nullable = true),
            "turnsOffSchoolForDay" to Schema.boolean(description = "true solo per assenze/chiusura scuola.", nullable = true)
        ),
        optionalProperties = listOf("startTime", "endTime", "notes", "subject", "recurrenceLabel", "turnsOffSchoolForDay")
    )

    private val responseSchemaObj = Schema.obj(
        properties = mapOf(
            "events" to Schema.array(items = eventItemSchema, description = "Lista eventi estratti."),
            "aiNote" to Schema.string(description = "Nota italiana brevissima (max 70 caratteri).", nullable = true)
        ),
        optionalProperties = listOf("aiNote")
    )

    private val recurrenceRuleSchema = Schema.obj(
        properties = mapOf(
            "type" to Schema.enumeration(
                values = listOf("NONE", "DAILY", "WEEKLY", "MONTHLY", "YEARLY"),
                description = "Frequenza ricorrenza."
            ),
            "weekdays" to Schema.array(
                items = Schema.integer(description = "Giorno settimana 1=Lun..7=Dom."),
                description = "Giorni settimana se WEEKLY.",
                nullable = true
            ),
            "repeatCount" to Schema.integer(
                description = "Numero esatto di ripetizioni (es. per 5 volte).",
                nullable = true
            ),
            "durationValue" to Schema.integer(
                description = "Valore durata (es. 3 per '3 anni').",
                nullable = true
            ),
            "durationUnit" to Schema.string(
                description = "Unità durata tra DAYS, WEEKS, MONTHS, YEARS, oppure null.",
                nullable = true
            ),
            "untilDate" to Schema.string(
                description = "Data finale inclusa YYYY-MM-DD (es. 'fino al 15 giugno') oppure null.",
                nullable = true
            )
        ),
        optionalProperties = listOf("weekdays", "repeatCount", "durationValue", "durationUnit", "untilDate"),
        nullable = true
    )

    private val assistantEventItemSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Titolo pulito in italiano senza date/orari/ripetizioni."),
            "category" to Schema.enumeration(
                values = listOf("EXAM", "HOMEWORK", "BIRTHDAY", "GENERAL"),
                description = "Categoria evento."
            ),
            "startDate" to Schema.string(description = "Data inizio YYYY-MM-DD."),
            "endDate" to Schema.string(description = "Data fine YYYY-MM-DD."),
            "allDay" to Schema.boolean(description = "true se giornata intera o compleanno."),
            "startTime" to Schema.string(description = "HH:mm 24h o null.", nullable = true),
            "endTime" to Schema.string(description = "HH:mm 24h solo per intervallo o durata espliciti.", nullable = true),
            "notes" to Schema.string(description = "Dettagli o argomenti extra, o null.", nullable = true),
            "subject" to Schema.string(description = "Materia scolastica o null.", nullable = true),
            "checklistItems" to Schema.array(
                items = Schema.string(),
                description = "Sotto-attività opzionali estratte dal testo.",
                nullable = true
            ),
            "recurrenceLabel" to Schema.string(description = "Etichetta breve opzionale.", nullable = true),
            "turnsOffSchoolForDay" to Schema.boolean(description = "true per assenza o scuola chiusa.", nullable = true),
            "recurrence" to recurrenceRuleSchema
        ),
        optionalProperties = listOf(
            "startTime", "endTime", "notes", "subject", "checklistItems",
            "recurrenceLabel", "turnsOffSchoolForDay", "recurrence"
        )
    )

    private val mutationItemSchema = Schema.obj(
        properties = mapOf(
            "targetEventId" to Schema.string(description = "ID esatto dell'evento da modificare dal contesto."),
            "targetTitlePreview" to Schema.string(description = "Titolo originale evento per anteprima.", nullable = true),
            "newTitle" to Schema.string(description = "Nuovo titolo o null se invariato.", nullable = true),
            "newCategory" to Schema.string(
                description = "Nuova categoria tra EXAM, HOMEWORK, BIRTHDAY, GENERAL, oppure null.",
                nullable = true
            ),
            "newStartDate" to Schema.string(description = "Nuova data inizio YYYY-MM-DD o null.", nullable = true),
            "newEndDate" to Schema.string(description = "Nuova data fine YYYY-MM-DD o null.", nullable = true),
            "newAllDay" to Schema.boolean(description = "true/false o null se invariato.", nullable = true),
            "newStartTime" to Schema.string(description = "Nuova ora inizio HH:mm o null.", nullable = true),
            "newEndTime" to Schema.string(description = "Nuova ora fine HH:mm o null.", nullable = true),
            "clearTime" to Schema.boolean(description = "true per rimuovere l'orario e rendere giornata intera.", nullable = true),
            "notes" to Schema.string(description = "Note aggiornate o null se invariate.", nullable = true),
            "subject" to Schema.string(description = "Materia aggiornata o null se invariata.", nullable = true),
            "completed" to Schema.boolean(description = "Stato completato o null se invariato.", nullable = true),
            "grade" to Schema.double(description = "Voto numerico 1.0..10.0 o null se invariato.", nullable = true),
            "checklistItems" to Schema.array(
                items = Schema.string(),
                description = "Lista sotto-attività aggiornata o null se invariata.",
                nullable = true
            )
        ),
        optionalProperties = listOf(
            "targetTitlePreview", "newTitle", "newCategory", "newStartDate", "newEndDate",
            "newAllDay", "newStartTime", "newEndTime", "clearTime", "notes", "subject",
            "completed", "grade", "checklistItems"
        )
    )

    private val seriesFilterSchema = Schema.obj(
        properties = mapOf(
            "titleContains" to Schema.string(description = "Sottostringa titolo da abbinare (case-insensitive) o null.", nullable = true),
            "category" to Schema.string(
                description = "Filtra categoria tra EXAM, HOMEWORK, BIRTHDAY, GENERAL, oppure null.",
                nullable = true
            ),
            "dateFrom" to Schema.string(description = "Data minima inclusa YYYY-MM-DD o null.", nullable = true),
            "dateTo" to Schema.string(description = "Data massima inclusa YYYY-MM-DD o null.", nullable = true)
        ),
        optionalProperties = listOf("category", "dateFrom", "dateTo"),
        nullable = true
    )

    private val assistantResponseSchemaObj = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = listOf(
                    "CREATE_EVENTS",
                    "UPDATE_EVENTS",
                    "DELETE_EVENTS",
                    "SET_COMPLETED",
                    "SKIP_SCHOOL",
                    "RESTORE_SCHOOL",
                    "ANSWER_QUESTION"
                ),
                description = "Azione principale richiesta dall'utente."
            ),
            "events" to Schema.array(items = assistantEventItemSchema, description = "Nuovi eventi per CREATE_EVENTS/SKIP_SCHOOL.", nullable = true),
            "mutations" to Schema.array(items = mutationItemSchema, description = "Modifiche eventi esistenti per UPDATE_EVENTS.", nullable = true),
            "targetEventIds" to Schema.array(items = Schema.string(), description = "ID eventi per DELETE_EVENTS o SET_COMPLETED.", nullable = true),
            "seriesFilter" to seriesFilterSchema,
            "completedValue" to Schema.boolean(description = "true=completato, false=da fare per SET_COMPLETED.", nullable = true),
            "schoolDates" to Schema.array(items = Schema.string(), description = "Date YYYY-MM-DD per SKIP_SCHOOL/RESTORE_SCHOOL.", nullable = true),
            "answerText" to Schema.string(description = "Risposta chiara e completa in italiano per ANSWER_QUESTION.", nullable = true),
            "aiNote" to Schema.string(description = "Breve nota riepilogativa in italiano (max 90 caratteri).", nullable = true)
        ),
        optionalProperties = listOf(
            "events", "mutations", "targetEventIds", "seriesFilter",
            "completedValue", "schoolDates", "answerText", "aiNote"
        )
    )

    private data class AiStageSpec(
        val key: String,
        val modelName: String,
        val schema: Schema?,
        val thinkingLevel: ThinkingLevel?
    )

    private fun getOrCreateStageModel(
        featureKey: String,
        spec: AiStageSpec,
        systemInstructionText: String
    ): GenerativeModel {
        val cacheKey = "${featureKey}_${spec.key}_${spec.modelName}"
        return stageModelCache.getOrPut(cacheKey) {
            val config = generationConfig {
                responseMimeType = "application/json"
                if (spec.schema != null) {
                    responseSchema = spec.schema
                }
                maxOutputTokens = MAX_OUTPUT_TOKENS
                if (spec.thinkingLevel != null) {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = spec.thinkingLevel
                    }
                }
            }
            Firebase.ai.generativeModel(
                modelName = spec.modelName,
                generationConfig = config,
                systemInstruction = content { text(systemInstructionText.trim()) }
            )
        }
    }

    internal suspend fun <T> executeStructuredJsonWithFallback(
        featureKey: String,
        logTag: String,
        primaryModelName: String = MODEL_NAME,
        fallbackModelName: String = FALLBACK_MODEL_NAME,
        systemInstructionText: String,
        responseSchema: Schema,
        timeoutMs: Long = TIMEOUT_MS,
        jsonContractHint: String,
        buildContent: (hintSuffix: String?) -> Content,
        decodeAndValidate: (cleanJson: String) -> T
    ): T {
        val stages = listOf(
            AiStageSpec("schema_low", primaryModelName, responseSchema, ThinkingLevel.LOW),
            AiStageSpec("json_low", primaryModelName, null, ThinkingLevel.LOW),
            AiStageSpec("lite_low", fallbackModelName, null, ThinkingLevel.LOW),
            AiStageSpec("lite_plain", fallbackModelName, null, null)
        )
        var lastError: Throwable? = null
        for ((index, stage) in stages.withIndex()) {
            try {
                val model = getOrCreateStageModel(featureKey, stage, systemInstructionText)
                val hint = if (stage.schema == null) jsonContractHint else null
                val requestContent = buildContent(hint)
                val rawText = withContext(Dispatchers.IO) {
                    withTimeout(timeoutMs) {
                        model.generateContent(requestContent).text
                    }
                }?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Il modello AI non ha restituito risultati.")
                val cleanJson = extractCleanJson(rawText)
                return decodeAndValidate(cleanJson)
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(logTag, "AI stage ${stage.key} timed out after ${timeoutMs}ms", e)
                    throw e
                }
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(logTag, "AI stage ${stage.key} failed (attempt ${index + 1}/${stages.size}): ${e.message}")
                if (isHardAbortError(e)) {
                    throw e
                }
            }
        }
        throw lastError ?: IllegalStateException("Servizio AI non disponibile al momento.")
    }

    internal fun extractCleanJson(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) return trimmed
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start in 0 until end) trimmed.substring(start, end + 1) else trimmed
    }

    private fun isHardAbortError(e: Throwable): Boolean {
        val chain = generateSequence(e) { it.cause }.toList()
        if (chain.any { it is UnknownHostException || it is ConnectException }) {
            return true
        }
        val msg = chain.mapNotNull { it.message }.joinToString(" ").lowercase(Locale.US)
        return msg.contains("app check") ||
            msg.contains("appcheck") ||
            msg.contains("http 403") ||
            msg.contains("403 forbidden") ||
            msg.contains("attestation")
    }

    internal fun mapFriendlyAiError(e: Throwable, fallbackMessage: String): String {
        if (e is TimeoutCancellationException || e is SocketTimeoutException) {
            return "Richiesta AI scaduta: riprova tra qualche secondo."
        }
        val chain = generateSequence(e) { it.cause }.toList()
        if (chain.any { it is UnknownHostException || it is ConnectException }) {
            return "Connessione al servizio AI non riuscita. Verifica Internet e riprova."
        }
        val msg = chain.mapNotNull { it.localizedMessage ?: it.message }.joinToString(" | ")
        val lower = msg.lowercase(Locale.US)
        return when {
            lower.contains("app check") || lower.contains("appcheck") || lower.contains("403") || lower.contains("attestation") ->
                "Verifica di sicurezza App Check non superata (403). Riprova o aggiorna la build."
            lower.contains("quota") || lower.contains("429") || lower.contains("resource_exhausted") ->
                "Limite momentaneo di richieste AI raggiunto. Riprova tra poco."
            e is JSONException ->
                "Risposta AI non leggibile. Riprova con una richiesta più chiara."
            msg.isNotBlank() -> msg
            else -> fallbackMessage
        }
    }

    private const val ASSISTANT_JSON_CONTRACT_HINT =
        """Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con chiavi: "action" ("CREATE_EVENTS"|"UPDATE_EVENTS"|"DELETE_EVENTS"|"SET_COMPLETED"|"SKIP_SCHOOL"|"RESTORE_SCHOOL"|"ANSWER_QUESTION"), "events", "mutations", "targetEventIds", "seriesFilter", "completedValue", "schoolDates", "answerText", "aiNote"."""

    private const val VISION_JSON_CONTRACT_HINT =
        """Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con chiavi: "events" (array di oggetti con title, category, startDate YYYY-MM-DD, endDate YYYY-MM-DD, allDay, startTime, endTime, notes, subject, recurrenceLabel, turnsOffSchoolForDay) e "aiNote"."""

    /**
     * Warms up the Gemini model and App Check token cache asynchronously on Dispatchers.IO
     * when the quick-add bar receives focus, avoiding cold-start delay on Send.
     */
    fun prewarm(context: Context? = null) {
        if (!prewarmed.compareAndSet(false, true)) return
        prewarmScope.launch {
            runCatching {
                getOrCreateStageModel(
                    featureKey = "assistant",
                    spec = AiStageSpec("schema_low", MODEL_NAME, assistantResponseSchemaObj, ThinkingLevel.LOW),
                    systemInstructionText = ASSISTANT_SYSTEM_INSTRUCTION
                ).hashCode()
                if (context != null && isNetworkAvailable(context)) {
                    FirebaseAppCheck.getInstance().getAppCheckToken(false)
                }
            }
        }
    }

    fun isNetworkAvailable(context: Context): Boolean = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Exception) {
        false
    }

    fun parseOffline(
        rawInput: String,
        selectedDate: AppDate,
        today: AppDate,
        nowTime: AppTime,
        schedule: SchoolScheduleSettings,
        note: String? = "Offline · Analisi sul dispositivo"
    ): AiParsedResult {
        val drafts = SmartEventParser.parseMany(
            rawInput = rawInput,
            selectedDate = selectedDate,
            today = today,
            nowTime = nowTime,
            schedule = schedule
        )
        return AiParsedResult(
            drafts = drafts,
            note = note,
            isOffline = true,
            fromCache = false
        )
    }

    suspend fun parseWithAi(
        rawInput: String,
        selectedDate: AppDate,
        today: AppDate,
        nowTime: AppTime,
        schedule: SchoolScheduleSettings,
        isOnline: Boolean = true,
        allowOfflineFallback: Boolean = true,
        existingEvents: List<CalendarEvent> = emptyList()
    ): Result<AiParsedResult> {
        val res = analyzeCommandWithAi(
            rawInput = rawInput,
            selectedDate = selectedDate,
            today = today,
            nowTime = nowTime,
            schedule = schedule,
            existingEvents = existingEvents,
            isOnline = isOnline,
            allowOfflineFallback = allowOfflineFallback
        )
        return res.mapCatching { assistant ->
            if (assistant.action != AiCommandAction.CREATE_EVENTS && assistant.action != AiCommandAction.SKIP_SCHOOL) {
                throw IllegalStateException(
                    assistant.answerText ?: assistant.note ?: "Richiesta gestita dall'assistente."
                )
            }
            AiParsedResult(
                drafts = assistant.drafts,
                note = assistant.note,
                isOffline = assistant.isOffline,
                fromCache = assistant.fromCache
            )
        }
    }

    suspend fun analyzeCommandWithAi(
        rawInput: String,
        selectedDate: AppDate,
        today: AppDate,
        nowTime: AppTime,
        schedule: SchoolScheduleSettings,
        existingEvents: List<CalendarEvent> = emptyList(),
        isOnline: Boolean = true,
        allowOfflineFallback: Boolean = true
    ): Result<AiAssistantResult> {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Scrivi prima una richiesta o un evento."))
        }

        // 1. Instant offline route when connectivity is absent
        if (!isOnline) {
            if (SmartEventParser.looksLikeNonCreateCommandOrQuestion(trimmed)) {
                return Result.failure(
                    IllegalStateException("Modalità offline: connettiti a Internet per usare l'assistente AI su modifiche o domande.")
                )
            }
            val offline = parseOffline(trimmed, selectedDate, today, nowTime, schedule)
            return if (offline.drafts.isNotEmpty()) {
                Result.success(
                    AiAssistantResult(
                        action = AiCommandAction.CREATE_EVENTS,
                        drafts = offline.drafts,
                        note = offline.note,
                        isOffline = true
                    )
                )
            } else {
                Result.failure(IllegalStateException("Modalità offline: aggiungi data o titolo chiaro per salvare."))
            }
        }

        // 2. Bounded LRU cache check (keyed with events fingerprint so mutations/Q&A never go stale)
        val cacheKey = buildAssistantCacheKey(trimmed, selectedDate, today, nowTime, schedule, existingEvents)
        synchronized(cacheLock) { assistantCache[cacheKey] }?.let { cached ->
            return Result.success(cached.copy(fromCache = true))
        }

        val prompt = buildAssistantPrompt(trimmed, selectedDate, today, nowTime, schedule, existingEvents)
        return try {
            val decoded = executeStructuredJsonWithFallback(
                featureKey = "assistant",
                logTag = TAG,
                primaryModelName = MODEL_NAME,
                fallbackModelName = FALLBACK_MODEL_NAME,
                systemInstructionText = ASSISTANT_SYSTEM_INSTRUCTION,
                responseSchema = assistantResponseSchemaObj,
                timeoutMs = TIMEOUT_MS,
                jsonContractHint = ASSISTANT_JSON_CONTRACT_HINT,
                buildContent = { hint ->
                    content {
                        if (hint != null) text("$prompt\n$hint") else text(prompt)
                    }
                },
                decodeAndValidate = { cleanJson ->
                    val parsed = decodeAssistantJsonResponse(cleanJson, selectedDate)
                    val hasPayload = when (parsed.action) {
                        AiCommandAction.CREATE_EVENTS -> parsed.drafts.isNotEmpty()
                        AiCommandAction.UPDATE_EVENTS -> parsed.mutations.isNotEmpty()
                        AiCommandAction.DELETE_EVENTS,
                        AiCommandAction.SET_COMPLETED -> parsed.targetEventIds.isNotEmpty() || (parsed.seriesFilter?.hasAnyCriteria == true)
                        AiCommandAction.SKIP_SCHOOL,
                        AiCommandAction.RESTORE_SCHOOL -> parsed.schoolDates.isNotEmpty() || parsed.drafts.isNotEmpty()
                        AiCommandAction.ANSWER_QUESTION -> !parsed.answerText.isNullOrBlank() || !parsed.note.isNullOrBlank()
                    }
                    if (!hasPayload) {
                        throw IllegalStateException("L'assistente AI non ha trovato azioni o dati utili nella richiesta.")
                    }
                    parsed
                }
            )
            synchronized(cacheLock) {
                assistantCache[cacheKey] = decoded
            }
            Result.success(decoded)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI assistant request timed out after ${TIMEOUT_MS}ms", e)
            fallbackAssistantOrFailure(
                trimmed, selectedDate, today, nowTime, schedule, allowOfflineFallback,
                "Connessione AI lenta: timeout dopo ${TIMEOUT_MS / 1000}s."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI assistant request failed", e)
            val friendly = mapFriendlyAiError(e, "Errore durante il controllo AI.")
            fallbackAssistantOrFailure(
                trimmed, selectedDate, today, nowTime, schedule, allowOfflineFallback,
                friendly
            )
        }
    }

    suspend fun parseImageWithAi(
        bitmap: Bitmap,
        selectedDate: AppDate,
        today: AppDate,
        nowTime: AppTime,
        schedule: SchoolScheduleSettings,
        isOnline: Boolean = true
    ): Result<AiParsedResult> {
        if (!isOnline) {
            return Result.failure(IllegalStateException("Connessione Internet richiesta per leggere foto o diario."))
        }
        val scaledBitmap = withContext(Dispatchers.Default) {
            scaleBitmapForVision(bitmap, maxDim = 1280)
        }
        val scheduleSummary = (1..7).joinToString(", ") { dow ->
            val dayName = AppDate.italianDayShort(dow)
            val d = schedule.daySchedule(dow)
            if (d.enabled) "$dayName ${d.startTime}-${d.endTime}" else "$dayName off"
        }
        val prompt = buildString {
            appendLine("Oggi:${today.toIsoString()}(${AppDate.italianDayShort(today.dayOfWeek())}) Ora:${nowTime.formatHHmm()} Sel:${selectedDate.toIsoString()}")
            appendLine("Orario scuola: $scheduleSummary")
            append("Estrai compiti, verifiche, scadenze, date ed eventi leggibili in questa foto.")
        }

        return try {
            val decoded = executeStructuredJsonWithFallback(
                featureKey = "vision_diary",
                logTag = TAG,
                primaryModelName = VISION_MODEL_NAME,
                fallbackModelName = FALLBACK_MODEL_NAME,
                systemInstructionText = VISION_SYSTEM_INSTRUCTION,
                responseSchema = responseSchemaObj,
                timeoutMs = VISION_TIMEOUT_MS,
                jsonContractHint = VISION_JSON_CONTRACT_HINT,
                buildContent = { hint ->
                    content {
                        image(scaledBitmap)
                        text(if (hint != null) "$prompt\n$hint" else prompt)
                    }
                },
                decodeAndValidate = { cleanJson ->
                    val parsed = decodeAiJsonResponse(cleanJson, selectedDate)
                    if (parsed.drafts.isEmpty()) {
                        throw IllegalStateException("Non ho trovato compiti o verifiche leggibili in questa immagine.")
                    }
                    parsed
                }
            )
            Result.success(decoded)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI vision scan timed out after ${VISION_TIMEOUT_MS}ms", e)
            Result.failure(IllegalStateException("Scansione scaduta: riprova con una foto più nitida o connessione migliore."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI vision scan failed", e)
            Result.failure(IllegalStateException(mapFriendlyAiError(e, "Impossibile analizzare l'immagine.")))
        }
    }

    suspend fun loadScaledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDim: Int = 1280
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDim * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            val orientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val rotationDegrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }

            val oriented = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            scaleBitmapForVision(oriented, maxDim)
        }.getOrNull()
    }

    internal fun scaleBitmapForVision(bitmap: Bitmap, maxDim: Int = 1280): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun fallbackAssistantOrFailure(
        rawInput: String,
        selectedDate: AppDate,
        today: AppDate,
        nowTime: AppTime,
        schedule: SchoolScheduleSettings,
        allowOfflineFallback: Boolean,
        cloudError: String
    ): Result<AiAssistantResult> {
        if (allowOfflineFallback && !SmartEventParser.looksLikeNonCreateCommandOrQuestion(rawInput)) {
            val offline = parseOffline(
                rawInput = rawInput,
                selectedDate = selectedDate,
                today = today,
                nowTime = nowTime,
                schedule = schedule,
                note = "Offline · Fallback automatico"
            )
            if (offline.drafts.isNotEmpty()) {
                return Result.success(
                    AiAssistantResult(
                        action = AiCommandAction.CREATE_EVENTS,
                        drafts = offline.drafts,
                        note = offline.note,
                        isOffline = true
                    )
                )
            }
        }
        return Result.failure(IllegalStateException(cloudError))
    }

    private fun computeEventsFingerprint(events: List<CalendarEvent>): Int {
        var acc = events.size * 31
        events.take(120).forEach { ev ->
            acc = acc * 31 + ev.id.hashCode()
            acc = acc * 31 + ev.startDate.hashCode()
            acc = acc * 31 + ev.title.hashCode()
            acc = acc * 31 + (if (ev.completed) 1 else 0)
            acc = acc * 31 + (ev.grade?.hashCode() ?: 0)
        }
        return acc
    }

    private fun buildAssistantCacheKey(
        trimmedInput: String,
        selectedDate: AppDate,
        today: AppDate,
        nowTime: AppTime,
        schedule: SchoolScheduleSettings,
        existingEvents: List<CalendarEvent>
    ): String {
        val lower = trimmedInput.lowercase(Locale.ITALIAN)
        val isTimeSensitive = lower.contains("tra ") || lower.contains("fra ") ||
            lower.contains("ora") || lower.contains("min")
        val timeKey = if (isTimeSensitive) nowTime.formatHHmm() else "STATIC"
        val schedKey = (1..7).joinToString(",") { dow ->
            val d = schedule.daySchedule(dow)
            if (d.enabled) "${d.startTime}-${d.endTime}" else "off"
        }
        val fp = computeEventsFingerprint(existingEvents)
        return "$lower|${selectedDate.toIsoString()}|${today.toIsoString()}|$timeKey|$schedKey|$fp"
    }

    internal fun buildPrompt(
        rawInput: String,
        selectedDate: AppDate,
        today: AppDate,
        nowTime: AppTime,
        schedule: SchoolScheduleSettings
    ): String {
        val scheduleSummary = (1..7).joinToString(", ") { dow ->
            val dayName = AppDate.italianDayShort(dow)
            val d = schedule.daySchedule(dow)
            if (d.enabled) "$dayName ${d.startTime}-${d.endTime}" else "$dayName off"
        }
        return "Oggi:${today.toIsoString()}(${AppDate.italianDayShort(today.dayOfWeek())}) Ora:${nowTime.formatHHmm()} Sel:${selectedDate.toIsoString()}\n" +
            "Scuola: $scheduleSummary\n" +
            "Testo: \"$rawInput\""
    }

    internal fun buildAssistantPrompt(
        rawInput: String,
        selectedDate: AppDate,
        today: AppDate,
        nowTime: AppTime,
        schedule: SchoolScheduleSettings,
        existingEvents: List<CalendarEvent>
    ): String = buildString {
        appendLine("Oggi:${today.toIsoString()}(${AppDate.italianDayShort(today.dayOfWeek())}) Ora:${nowTime.formatHHmm()} Sel:${selectedDate.toIsoString()}")
        val scheduleSummary = (1..7).joinToString(", ") { dow ->
            val dayName = AppDate.italianDayShort(dow)
            val d = schedule.daySchedule(dow)
            if (d.enabled) "$dayName ${d.startTime}-${d.endTime}" else "$dayName off"
        }
        appendLine("Scuola: $scheduleSummary")

        val skipped = schedule.skippedSchoolDatesList()
            .filter { it >= today.minusDays(2) }
            .take(15)
        if (skipped.isNotEmpty()) {
            appendLine("Assenze: ${skipped.joinToString(",") { it.toIsoString() }}")
        }

        val lessons = schedule.parsedLessons()
        if (lessons.isNotEmpty()) {
            val groupedLessons = lessons.groupBy { it.dayOfWeek }.entries
                .sortedBy { it.key }
                .joinToString("; ") { (dow, dayLessons) ->
                    val items = dayLessons.joinToString(",") { "${it.startTime}-${it.endTime} ${it.subject}" }
                    "${AppDate.italianDayShort(dow)}[$items]"
                }
            appendLine("Lezioni: $groupedLessons")
        }

        val gradesOverview = StudyStatsCalculator.computeGradesOverview(existingEvents, schedule)
        if (gradesOverview.totalGradedCount > 0) {
            val overallStr = String.format(Locale.US, "%.2f", gradesOverview.overallAverage ?: 0.0)
            val subjectsStr = gradesOverview.subjectSummaries.take(12).joinToString("; ") { sub ->
                val avgStr = String.format(Locale.US, "%.2f", sub.average)
                "${sub.subject}:$avgStr(ob:${CalendarEvent.formatItalianGrade(sub.targetAverage)})"
            }
            appendLine("Voti: media=$overallStr (${gradesOverview.totalGradedCount} voti) -> $subjectsStr")
        }

        if (existingEvents.isEmpty()) {
            appendLine("Eventi: nessun evento presente.")
        } else {
            val byTitle = existingEvents.groupBy { it.title.trim().lowercase(Locale.ITALIAN) }
            val repeatedSeries = byTitle.values.filter { it.size >= 4 }
            if (repeatedSeries.isNotEmpty()) {
                val seriesLines = repeatedSeries.take(8).joinToString("; ") { group ->
                    val sample = group.first()
                    val minD = group.minOf { it.startDate }
                    val maxD = group.maxOf { it.endDate }
                    "\"${sample.title}\"(${group.size}x ${sample.categoryEnum.name} $minD..$maxD sampleId=${sample.id})"
                }
                appendLine("SerieRipetute: $seriesLines")
            }

            // Include individual unique/upcoming events + recent graded events + max 2 reps per huge series
            val windowMin = today.minusDays(7)
            val prioritized = buildList {
                val seenIds = HashSet<String>()
                val seenPerLargeGroup = HashMap<String, Int>()
                val upcomingFirst = existingEvents.sortedWith(
                    compareBy<CalendarEvent> { it.endAppDate < windowMin }
                        .thenBy { it.startDate }
                        .thenBy { it.startTime ?: "00:00" }
                )
                for (ev in upcomingFirst) {
                    val key = ev.title.trim().lowercase(Locale.ITALIAN)
                    val groupSize = byTitle[key]?.size ?: 1
                    if (groupSize >= 4) {
                        val seen = seenPerLargeGroup[key] ?: 0
                        if (seen >= 2) continue
                        seenPerLargeGroup[key] = seen + 1
                    }
                    if (seenIds.add(ev.id)) add(ev)
                    if (size >= 75) break
                }
                val recentGraded = existingEvents
                    .filter { it.grade != null && it.id !in seenIds }
                    .sortedByDescending { it.startDate }
                    .take(15)
                recentGraded.forEach { ev ->
                    if (seenIds.add(ev.id)) add(ev)
                }
            }
            appendLine("Eventi(${existingEvents.size} totali, principali):")
            prioritized.forEach { ev ->
                val dateSpan = if (ev.isMultiDay) "${ev.startDate}..${ev.endDate}" else ev.startDate
                val timePart = if (ev.allDay) "allDay" else listOfNotNull(ev.startTime, ev.endTime).joinToString("-")
                val subPart = ev.effectiveSubject()?.let { "|sub:$it" }.orEmpty()
                val gradePart = ev.formattedGrade()?.let { "|voto:$it" }.orEmpty()
                val notePart = ev.notes?.trim()?.takeIf { it.isNotBlank() }?.let {
                    "|note:${it.replace('\n', ' ').take(70)}"
                }.orEmpty()
                val checklistItems = ChecklistItem.decodeList(ev.checklist)
                val todoPart = if (checklistItems.isNotEmpty()) {
                    val pending = checklistItems.filter { !it.done }.take(3).joinToString(",") { it.text.take(30) }
                    val doneCount = checklistItems.count { it.done }
                    if (pending.isNotBlank()) "|todo($doneCount/${checklistItems.size}):$pending"
                    else "|todo(${checklistItems.size}/${checklistItems.size} ok)"
                } else ""
                val donePart = if (ev.completed) "|DONE" else ""
                appendLine("- [${ev.id}] $dateSpan $timePart ${ev.categoryEnum.name}$subPart$gradePart \"${ev.title}\"$donePart$notePart$todoPart")
            }
        }
        append("Richiesta utente: \"$rawInput\"")
    }

    internal fun decodeAiJsonResponse(
        jsonString: String,
        fallbackDate: AppDate
    ): AiParsedResult {
        val root = JSONObject(extractCleanJson(jsonString))
        val aiNote = root.optNullableString("aiNote")?.take(120)

        val arr = root.optJSONArray("events")
            ?: return AiParsedResult(emptyList(), aiNote)

        val drafts = buildList {
            for (i in 0 until arr.length().coerceAtMost(60)) {
                val obj = arr.optJSONObject(i) ?: continue
                decodeBaseEventObj(obj, fallbackDate)?.let { add(it) }
            }
        }
        return AiParsedResult(drafts = drafts, note = aiNote)
    }

    internal fun decodeAssistantJsonResponse(
        jsonString: String,
        fallbackDate: AppDate
    ): AiAssistantResult {
        val root = JSONObject(extractCleanJson(jsonString))
        val action = AiCommandAction.fromRaw(root.optString("action"))
        val aiNote = root.optNullableString("aiNote")?.take(120)
        val answerText = root.optNullableString("answerText")?.take(3500)

        val eventsArr = root.optJSONArray("events")
        val drafts = buildList {
            if (eventsArr != null) {
                for (i in 0 until eventsArr.length().coerceAtMost(60)) {
                    val obj = eventsArr.optJSONObject(i) ?: continue
                    val base = decodeBaseEventObj(obj, fallbackDate) ?: continue
                    val recObj = obj.optJSONObject("recurrence")
                    val expanded = if (recObj != null) {
                        expandEventWithRecurrence(base, recObj)
                    } else {
                        listOf(base)
                    }
                    expanded.forEach { item ->
                        if (size < SmartEventParser.MAX_RECURRENCE_OCCURRENCES) {
                            add(item)
                        }
                    }
                }
            }
        }

        val mutArr = root.optJSONArray("mutations")
        val mutations = buildList {
            if (mutArr != null) {
                for (i in 0 until mutArr.length().coerceAtMost(40)) {
                    val obj = mutArr.optJSONObject(i) ?: continue
                    val targetId = obj.optNullableString("targetEventId") ?: continue
                    val newCat = obj.optNullableString("newCategory")?.let {
                        EventCategory.fromRaw(it.uppercase(Locale.US))
                    }
                    val newStartDate = obj.optNullableString("newStartDate")?.let { AppDate.parseIso(it) }
                    val newEndDate = obj.optNullableString("newEndDate")?.let { AppDate.parseIso(it) }
                    val newStartTime = obj.optNullableString("newStartTime")?.let { AppTime.parse(it) }
                    val newEndTime = obj.optNullableString("newEndTime")?.let { AppTime.parse(it) }
                    val clearTime = obj.optBoolean("clearTime", false)
                    val newAllDay = if (obj.has("newAllDay") && !obj.isNull("newAllDay")) {
                        obj.optBoolean("newAllDay")
                    } else {
                        null
                    }
                    val completedVal = if (obj.has("completed") && !obj.isNull("completed")) {
                        obj.optBoolean("completed")
                    } else {
                        null
                    }
                    val gradeVal = if (obj.has("grade") && !obj.isNull("grade")) {
                        obj.optDouble("grade", Double.NaN)
                            .takeIf { !it.isNaN() && it in 0.5..10.0 }
                    } else {
                        null
                    }
                    val mutChkArr = obj.optJSONArray("checklistItems")
                    val mutChecklist: List<String>? = if (mutChkArr != null) {
                        buildList<String> {
                            for (j in 0 until mutChkArr.length().coerceAtMost(20)) {
                                val txt = mutChkArr.optString(j).trim().take(120)
                                if (txt.isNotBlank() && !txt.equals("null", ignoreCase = true)) {
                                    add(txt)
                                }
                            }
                        }
                    } else {
                        null
                    }
                    add(
                        AiEventMutation(
                            targetEventId = targetId,
                            targetTitlePreview = obj.optNullableString("targetTitlePreview")?.take(80),
                            newTitle = obj.optNullableString("newTitle")?.take(120),
                            newCategory = newCat,
                            newStartDate = newStartDate,
                            newEndDate = newEndDate,
                            newAllDay = newAllDay,
                            newStartTime = newStartTime,
                            newEndTime = newEndTime,
                            clearTime = clearTime,
                            notes = obj.optNullableString("notes")?.take(500),
                            subject = obj.optNullableString("subject")?.take(50),
                            completed = completedVal,
                            grade = gradeVal,
                            checklistItems = mutChecklist
                        )
                    )
                }
            }
        }

        val targetIdsArr = root.optJSONArray("targetEventIds")
        val targetIds = buildList {
            if (targetIdsArr != null) {
                for (i in 0 until targetIdsArr.length().coerceAtMost(120)) {
                    val id = targetIdsArr.optString(i).trim()
                    if (id.isNotBlank() && !id.equals("null", ignoreCase = true)) {
                        add(id)
                    }
                }
            }
        }

        val filterObj = root.optJSONObject("seriesFilter")
        val seriesFilter = filterObj?.let { f ->
            val titleContains = f.optNullableString("titleContains")?.take(80)
            val cat = f.optNullableString("category")?.let { EventCategory.fromRaw(it.uppercase(Locale.US)) }
            val dateFrom = f.optNullableString("dateFrom")?.let { AppDate.parseIso(it) }
            val dateTo = f.optNullableString("dateTo")?.let { AppDate.parseIso(it) }
            AiSeriesFilter(titleContains, cat, dateFrom, dateTo).takeIf { it.hasAnyCriteria }
        }

        val completedValue = if (root.has("completedValue") && !root.isNull("completedValue")) {
            root.optBoolean("completedValue", true)
        } else {
            true
        }

        val schoolDatesArr = root.optJSONArray("schoolDates")
        val schoolDates = buildList {
            if (schoolDatesArr != null) {
                for (i in 0 until schoolDatesArr.length().coerceAtMost(31)) {
                    AppDate.parseIso(schoolDatesArr.optString(i).trim())?.let { add(it) }
                }
            }
        }.distinct().sorted()

        return AiAssistantResult(
            action = action,
            drafts = drafts,
            mutations = mutations,
            targetEventIds = targetIds,
            seriesFilter = seriesFilter,
            completedValue = completedValue,
            schoolDates = schoolDates,
            answerText = answerText,
            note = aiNote
        )
    }

    fun resolveMatchingEventIds(
        result: AiAssistantResult,
        existingEvents: List<CalendarEvent>
    ): List<String> {
        val byId = existingEvents.associateBy { it.id }
        val resolved = LinkedHashSet<String>()
        result.targetEventIds.forEach { id ->
            if (id in byId) resolved.add(id)
        }
        val filter = result.seriesFilter
        if (filter != null && filter.hasAnyCriteria) {
            val titleNeedle = filter.titleContains?.trim()?.lowercase(Locale.ITALIAN)?.takeIf { it.isNotBlank() }
            existingEvents.forEach { ev ->
                val matchesTitle = titleNeedle == null ||
                    ev.title.lowercase(Locale.ITALIAN).contains(titleNeedle) ||
                    (ev.subject?.lowercase(Locale.ITALIAN)?.contains(titleNeedle) == true)
                val matchesCat = filter.category == null || ev.categoryEnum == filter.category
                val matchesFrom = filter.dateFrom == null || ev.endAppDate >= filter.dateFrom
                val matchesTo = filter.dateTo == null || ev.startAppDate <= filter.dateTo
                if (matchesTitle && matchesCat && matchesFrom && matchesTo) {
                    resolved.add(ev.id)
                }
            }
        }
        return resolved.toList()
    }

    private fun decodeBaseEventObj(
        obj: JSONObject,
        fallbackDate: AppDate
    ): ParsedEventDraft? {
        val title = obj.optString("title").trim().take(120)
        if (title.isBlank()) return null

        val rawCat = obj.optString("category", EventCategory.GENERAL.name)
            .trim()
            .uppercase(Locale.US)
        val category = EventCategory.fromRaw(rawCat)

        val startDate = AppDate.parseIso(obj.optString("startDate")) ?: fallbackDate
        val parsedEnd = AppDate.parseIso(obj.optString("endDate"))
        val endDate = if (parsedEnd != null && parsedEnd >= startDate) parsedEnd else startDate

        val rawStartTime = obj.optNullableString("startTime")?.let { AppTime.parse(it) }
        val rawEndTime = obj.optNullableString("endTime")?.let { AppTime.parse(it) }

        val allDay = when {
            category == EventCategory.BIRTHDAY -> true
            obj.optBoolean("allDay", rawStartTime == null) -> true
            rawStartTime == null -> true
            else -> false
        }

        val startTime = if (allDay) null else rawStartTime
        val endTime = if (
            !allDay &&
            startTime != null &&
            rawEndTime != null &&
            (endDate > startDate || rawEndTime > startTime)
        ) {
            rawEndTime
        } else {
            null
        }

        val notes = obj.optNullableString("notes")?.take(500).orEmpty()
        val rawSubject = obj.optNullableString("subject")?.take(50)
        val subject = rawSubject ?: SmartEventParser.detectSubject(title, category)
        val recurrenceLabel = obj.optNullableString("recurrenceLabel")?.take(60)
        val turnsOffSchool = obj.optBoolean("turnsOffSchoolForDay", false) ||
            SmartEventParser.detectTurnsOffSchool(title)

        val chkArr = obj.optJSONArray("checklistItems")
        val checklistEncoded = if (chkArr != null && chkArr.length() > 0) {
            val items = buildList {
                for (j in 0 until chkArr.length().coerceAtMost(20)) {
                    val txt = chkArr.optString(j).trim().take(120)
                    if (txt.isNotBlank() && !txt.equals("null", ignoreCase = true)) {
                        add(ChecklistItem(id = "ai_${j}_${txt.hashCode()}", text = txt, done = false))
                    }
                }
            }
            ChecklistItem.encodeList(items)
        } else {
            null
        }

        return ParsedEventDraft(
            title = title,
            category = category,
            startDate = startDate,
            endDate = endDate,
            allDay = allDay,
            startTime = startTime,
            endTime = endTime,
            notes = notes,
            recurrenceLabel = recurrenceLabel,
            turnsOffSchoolForDay = turnsOffSchool,
            subject = subject,
            checklist = checklistEncoded
        )
    }

    private fun expandEventWithRecurrence(
        base: ParsedEventDraft,
        recObj: JSONObject
    ): List<ParsedEventDraft> {
        val rawType = recObj.optString("type", "NONE").trim().uppercase(Locale.US)
        val type = RecurrenceType.entries.firstOrNull { it.name == rawType } ?: RecurrenceType.NONE
        val repeatCount = if (recObj.has("repeatCount") && !recObj.isNull("repeatCount")) {
            recObj.optInt("repeatCount", 0).takeIf { it > 0 }
        } else null
        val durationVal = if (recObj.has("durationValue") && !recObj.isNull("durationValue")) {
            recObj.optInt("durationValue", 0).takeIf { it > 0 }
        } else null
        val durationUnit = recObj.optNullableString("durationUnit")?.uppercase(Locale.US)?.let { rawU ->
            RecurrenceSpanUnit.entries.firstOrNull { it.name == rawU }
        }

        val untilDate = recObj.optNullableString("untilDate")?.let { AppDate.parseIso(it) }

        val weekdaysArr = recObj.optJSONArray("weekdays")
        val weekdays = buildList {
            if (weekdaysArr != null) {
                for (i in 0 until weekdaysArr.length().coerceAtMost(7)) {
                    val d = weekdaysArr.optInt(i, 0)
                    if (d in 1..7) add(d)
                }
            }
        }.distinct().sorted()

        if (type == RecurrenceType.NONE && repeatCount == null && durationVal == null && untilDate == null) {
            return listOf(base)
        }

        val effectiveType = if (type != RecurrenceType.NONE) {
            type
        } else if (durationUnit != null) {
            when (durationUnit) {
                RecurrenceSpanUnit.DAYS -> RecurrenceType.DAILY
                RecurrenceSpanUnit.WEEKS -> RecurrenceType.WEEKLY
                RecurrenceSpanUnit.MONTHS -> RecurrenceType.MONTHLY
                RecurrenceSpanUnit.YEARS -> RecurrenceType.YEARLY
            }
        } else {
            RecurrenceType.WEEKLY
        }

        val dates = when {
            repeatCount != null -> SmartEventParser.generateRecurrenceDates(
                startDate = base.startDate,
                recurrenceType = effectiveType,
                weekdays = weekdays,
                count = repeatCount.coerceIn(1, SmartEventParser.MAX_RECURRENCE_OCCURRENCES)
            )
            untilDate != null && untilDate >= base.startDate -> {
                SmartEventParser.generateRecurrenceDatesUntil(
                    startDate = base.startDate,
                    recurrenceType = effectiveType,
                    weekdays = weekdays,
                    endExclusive = untilDate.plusDays(1),
                    maxCount = SmartEventParser.MAX_RECURRENCE_OCCURRENCES
                )
            }
            durationVal != null && durationUnit != null -> {
                val endExclusive = SmartEventParser.resolveSpanEndExclusive(base.startDate, durationVal, durationUnit)
                SmartEventParser.generateRecurrenceDatesUntil(
                    startDate = base.startDate,
                    recurrenceType = effectiveType,
                    weekdays = weekdays,
                    endExclusive = endExclusive,
                    maxCount = SmartEventParser.MAX_RECURRENCE_OCCURRENCES
                )
            }
            else -> SmartEventParser.generateRecurrenceDates(
                startDate = base.startDate,
                recurrenceType = effectiveType,
                weekdays = weekdays,
                count = when (effectiveType) {
                    RecurrenceType.DAILY -> 5
                    RecurrenceType.WEEKLY -> 4
                    RecurrenceType.MONTHLY -> 3
                    RecurrenceType.YEARLY -> 2
                    RecurrenceType.NONE -> 1
                }
            )
        }

        val spanDays = AppDate.daysBetween(base.startDate, base.endDate).coerceAtLeast(0)
        val prefix = base.recurrenceLabel ?: if (effectiveType == RecurrenceType.WEEKLY && weekdays.isNotEmpty()) {
            "Ogni ${weekdays.joinToString(", ") { AppDate.italianDayShort(it) }}"
        } else {
            effectiveType.labelItalian
        }
        return dates.mapIndexed { idx, occDate ->
            base.copy(
                startDate = occDate,
                endDate = occDate.plusDays(spanDays),
                recurrenceLabel = if (dates.size > 1) "$prefix (${idx + 1}/${dates.size})" else base.recurrenceLabel
            )
        }
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = optString(key).trim()
        return value.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }
}
