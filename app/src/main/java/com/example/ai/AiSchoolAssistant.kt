package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AttendanceType
import com.example.data.FlashcardItem
import com.example.domain.BellSprintCard
import com.example.domain.ParsedEventDraft
import com.example.domain.ProfessionalToolsEngine
import com.example.domain.StudySlotCandidate
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.EventCategory
import com.example.model.SchoolLesson
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

data class TimetableImageInput(
    val dayOfWeek: Int?,
    val bitmap: Bitmap
)

data class TimetableScanResult(
    val lessons: List<SchoolLesson>,
    val aiNote: String? = null
)

data class StudyQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class StudyReviewContent(
    val topicTitle: String,
    val subject: String?,
    val summaryPoints: List<String>,
    val questions: List<StudyQuizQuestion>
)

data class StudyPlanSessionDraft(
    val id: String,
    val title: String,
    val subject: String?,
    val date: AppDate,
    val startTime: AppTime,
    val durationMinutes: Int,
    val topicFocus: String,
    val checklist: List<String>,
    val selected: Boolean = true
)

data class StudyPlanResult(
    val planTitle: String,
    val examTitle: String,
    val aiAdvice: String?,
    val sessions: List<StudyPlanSessionDraft>
)

data class NotesAiResult(
    val topicTitle: String,
    val subject: String?,
    val summaryPoints: List<String>,
    val flashcards: List<FlashcardItem>
)

data class OralExamQuestion(
    val question: String,
    val difficulty: String,
    val focusHint: String
)

data class OralExamEvaluation(
    val estimatedGrade: Double,
    val verdict: String,
    val strongPoints: List<String>,
    val missingPoints: List<String>,
    val improvedAnswerHint: String,
    val followUpQuestion: String
)

data class ExtractedGradeItem(
    val id: String,
    val subject: String,
    val grade: Double,
    val title: String,
    val date: AppDate,
    val notes: String = ""
)

data class ExtractedAttendanceItem(
    val id: String,
    val type: AttendanceType,
    val date: AppDate,
    val minutesMissed: Int,
    val justified: Boolean,
    val note: String = "",
    val subject: String? = null
)

data class ExtractedRegisterDocument(
    val documentType: String,
    val summaryNote: String,
    val grades: List<ExtractedGradeItem>,
    val attendance: List<ExtractedAttendanceItem>,
    val events: List<ParsedEventDraft>
)

data class BlackboardAnalysisResult(
    val title: String,
    val subject: String,
    val summaryPoints: List<String>,
    val flashcards: List<FlashcardItem>
)

object AiSchoolAssistant {

    private const val TAG = "AiSchoolAssistant"
    private const val TEXT_MODEL_NAME = "gemini-3.8-flash"
    private const val VISION_MODEL_NAME = "gemini-3.8-flash"
    private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
    private const val TIMEOUT_MS = 60_000L

    private const val TIMETABLE_JSON_CONTRACT_HINT =
        """Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con chiavi: "lessons" (array di oggetti con dayOfWeek 1..7, startTime HH:mm, endTime HH:mm, subject, room, materials) e "aiNote"."""

    private const val STUDY_JSON_CONTRACT_HINT =
        """Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con chiavi: "topicTitle", "subject", "summaryPoints" (array di 4-7 stringhe) e "questions" (array di 5 oggetti con question, options [4 stringhe], correctIndex 0..3, explanation)."""

    private const val STUDY_PLAN_JSON_CONTRACT_HINT =
        """Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con chiavi: "planTitle", "aiAdvice", "sessions" (array di oggetti con dateIso YYYY-MM-DD, startTime HH:mm, durationMinutes int, title, topicFocus, checklist [2-4 stringhe])."""

    private const val NOTES_FLASHCARDS_JSON_CONTRACT_HINT =
        """Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con chiavi: "topicTitle", "subject", "summaryPoints" (array di 4-6 stringhe) e "flashcards" (array di 6-10 oggetti con front, back)."""

    private const val ORAL_QUESTION_JSON_CONTRACT_HINT =
        """Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con chiavi: "question", "difficulty" ("Base", "Intermedia" o "Avanzata") e "focusHint"."""

    private const val ORAL_EVALUATION_JSON_CONTRACT_HINT =
        """Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con chiavi: "estimatedGrade" (numero 1.0..10.0), "verdict", "strongPoints" (array stringhe), "missingPoints" (array stringhe), "improvedAnswerHint" e "followUpQuestion"."""

    private const val BELL_SPRINT_JSON_CONTRACT_HINT =
        """Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con chiave "cards" (array di esattamente 3 oggetti con "front", "back", "memoryTip")."""

    private const val REGISTER_DOC_JSON_CONTRACT_HINT =
        """Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con chiavi: "documentType" ("VOTI"|"ASSENZE"|"DIARIO"|"MISTO"), "summaryNote", "grades" ([{subject, grade, title, dateIso, notes}]), "attendance" ([{type, dateIso, minutesMissed, justified, note, subject}]), "events" ([{title, category, dateIso, startTime, notes, subject}])."""

    private const val BLACKBOARD_JSON_CONTRACT_HINT =
        """Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con chiavi: "title", "subject", "summaryPoints" (array 3-6 stringhe), "flashcards" (array 3-5 oggetti {front, back})."""

    private const val ORAL_QUESTION_SYSTEM_INSTRUCTION = """
Sei un professore delle scuole superiori italiane chiaro, incoraggiante ma rigoroso durante un'interrogazione orale.
Formula UNA domanda orale realistica in italiano sull'argomento e materia indicati, adatta per essere letta ad alta voce.
Indica anche la difficoltà ("Base", "Intermedia" o "Avanzata") e un breve suggerimento mentale ("focusHint") su cosa il professore vuole sentir dire.
Rispondi SOLO in JSON valido secondo lo schema.
"""

    private const val ORAL_EVALUATION_SYSTEM_INSTRUCTION = """
Sei un professore delle scuole superiori italiane che valuta una risposta orale dello studente.
Valuta con equità ma rigore scolastico italiano (scala da 1.0 a 10.0, usando quarti o mezzi voti come 5.5, 6.0, 7.25, 8.0):
- "estimatedGrade": voto numerico realistico da 1.0 a 10.0 in base a completezza, correttezza concettuale e lessico.
- "verdict": giudizio sintetico diretto allo studente (es. "Esposizione solida e chiara, manca solo un collegamento finale").
- "strongPoints": 1-3 punti corretti della risposta.
- "missingPoints": 1-3 concetti chiave omessi o imprecisi.
- "improvedAnswerHint": come formulare in 2 frasi la risposta da 9/10.
- "followUpQuestion": una domanda di rilancio breve e naturale per proseguire l'interrogazione.
Rispondi SOLO in JSON valido secondo lo schema.
"""

    private const val BELL_SPRINT_SYSTEM_INSTRUCTION = """
Sei un tutor di ripasso lampo "5 minuti prima della campanella" per SmartCalendar.
Genera ESATTAMENTE 3 flashcard ultra-sintetiche ad alto rendimento per la materia indicata:
- "front": domanda diretta o parola-chiave di verifica (max 14 parole).
- "back": risposta immediata, precisa e memorizzabile (max 30 parole).
- "memoryTip": trucco mnemonico lampo o regola d'oro (max 12 parole).
Rispondi SOLO in JSON valido secondo lo schema.
"""

    private const val REGISTER_DOC_SYSTEM_INSTRUCTION = """
Sei l'assistente SmartCalendar per la lettura automatica di screenshot e foto di registri elettronici italiani (ClasseViva, Argo, Axios, Nuvola, MasterCom), pagelle, fogli voti, assenze e diario scolastico.
Analizza l'immagine e estrai TUTTI i dati reali visibili in JSON valido:
1. "grades": ogni voto numerico visibile (converti + / - / mezzi voti in decimali precisi su scala 1.0..10.0: es. "7+" -> 7.25, "7-" -> 6.75, "7½" -> 7.5, "6/7" -> 6.5, "8++" -> 8.25). Associa ogni voto alla materia canonica preferendo l'elenco delle materie note fornito dall'utente.
2. "attendance": assenze ("ABSENCE", tipicamente 300 min per giorno intero), ritardi/entrate posticipate ("LATE_ENTRY", stima minuti persi se non indicati, default 30) e uscite anticipate ("EARLY_EXIT", stima minuti persi, default 60). Indica justified=true se risultano giustificate.
3. "events": compiti assegnati, verifiche/interrogazioni future o avvisi scolastici con date YYYY-MM-DD, categoria "EXAM"|"HOMEWORK"|"GENERAL" e materia.
4. "documentType": "VOTI", "ASSENZE", "DIARIO" o "MISTO".
5. "summaryNote": breve riepilogo in italiano di cosa è stato letto.
Non inventare dati non presenti nell'immagine. Rispondi SOLO in JSON valido secondo lo schema.
"""

    private const val BLACKBOARD_SYSTEM_INSTRUCTION = """
Sei l'assistente SmartCalendar che trasforma foto della lavagna (o slide proiettate in classe) in appunti ordinati e flashcard.
1. "title": titolo conciso dell'argomento spiegato alla lavagna.
2. "subject": materia della lezione (usa il suggerimento orario se coerente con quanto scritto alla lavagna).
3. "summaryPoints": 3-6 punti chiave puliti in italiano che riassumono formule, definizioni o date dalla foto.
4. "flashcards": 3-5 flashcard {front, back} pronte per il ripasso.
Rispondi SOLO in JSON valido secondo lo schema.
"""

    private const val TIMETABLE_SYSTEM_INSTRUCTION = """
Sei l'assistente SmartCalendar per la lettura di orari scolastici italiani da foto o screenshot (anche uno screenshot per singolo giorno).
Estrai TUTTE le lezioni visibili nelle immagini in JSON valido secondo lo schema e ordinale per giorno e orario di inizio.
Regole:
1. dayOfWeek è un intero da 1 a 7 (1=Lunedì, 2=Martedì, 3=Mercoledì, 4=Giovedì, 5=Venerdì, 6=Sabato, 7=Domenica).
2. Se viene specificato esplicitamente il giorno per un'immagine (es. "Immagine per giorno: Lunedì (1)"), assegna quel dayOfWeek a tutte le lezioni di quella immagine.
3. startTime e endTime in formato HH:mm 24h (es. "08:15", "09:15"). Se è visibile solo l'ora di inizio o la scansione è per blocchi orari, stima +60 minuti per endTime (es. 08:15 -> 09:15).
4. subject: nome pulito della materia in italiano (es. "Matematica", "Italiano", "Inglese", "Storia", "Scienze Motorie").
5. room: aula o laboratorio se visibile (es. "Aula 2B", "Lab Fisica"), altrimenti null.
6. materials: eventuali materiali richiesti se indicati, altrimenti "".
7. aiNote: breve riepilogo in italiano delle lezioni lette.
"""

    private const val STUDY_SYSTEM_INSTRUCTION = """
Sei un tutor scolastico italiano chiaro ed essenziale per SmartCalendar.
Partendo da una foto (appunti, libro, mappa, verifica precedente) e/o da un argomento scritto dall'utente:
1. Genera un titolo breve ("topicTitle") e identifica la materia ("subject").
2. Scrivi da 4 a 7 punti chiave chiari, concisi e memorizzabili ("summaryPoints") in italiano per ripassare subito.
3. Crea ESATTAMENTE 5 domande a risposta multipla ("questions") di verifica comprensione, ciascuna con esattamente 4 opzioni ("options"), l'indice 0..3 della risposta corretta ("correctIndex"), e una breve spiegazione ("explanation").
Rispondi SOLO in JSON valido secondo lo schema.
"""

    private const val STUDY_PLAN_SYSTEM_INSTRUCTION = """
Sei un tutor di pianificazione scolastica per SmartCalendar.
Dato l'esame/verifica in arrivo, la materia, gli appunti/argomenti e gli slot orari liberi dello studente:
1. Distribuisci le sessioni di studio sugli slot liberi forniti in ordine cronologico prima della verifica (l'ultima sessione dedicata al ripasso finale e simulazione).
2. Usa ESATTAMENTE dateIso e startTime scelti tra gli slot disponibili forniti dall'utente.
3. Per ogni sessione genera un titolo chiaro ("title", es. "Studio Matematica: Equazioni"), "topicFocus" e una "checklist" di 2-4 micro-attività pratiche e realistiche.
4. Fornisci un breve consiglio strategico in "aiAdvice".
Rispondi SOLO in JSON valido secondo lo schema.
"""

    private const val NOTES_FLASHCARDS_SYSTEM_INSTRUCTION = """
Sei un assistente di studio italiano per SmartCalendar.
Partendo da appunti rapidi o dettatura vocale dello studente:
1. Dai un titolo pulito ("topicTitle") e riconosci la materia ("subject").
2. Estrai da 4 a 6 punti chiave chiari e ben formulati ("summaryPoints").
3. Crea da 6 a 8 flashcard di ripasso attivo ("flashcards"), ciascuna con una domanda/concetto breve sul fronte ("front") e una risposta precisa e memorizzabile sul retro ("back").
Rispondi SOLO in JSON valido secondo lo schema.
"""

    private val timetableLessonSchema = Schema.obj(
        properties = mapOf(
            "dayOfWeek" to Schema.integer(description = "Giorno settimana 1=Lun .. 7=Dom."),
            "startTime" to Schema.string(description = "Ora inizio HH:mm 24h."),
            "endTime" to Schema.string(description = "Ora fine HH:mm 24h."),
            "subject" to Schema.string(description = "Materia in italiano."),
            "room" to Schema.string(description = "Aula o laboratorio, o null.", nullable = true),
            "materials" to Schema.string(description = "Materiali opzionali o null.", nullable = true)
        ),
        optionalProperties = listOf("room", "materials")
    )

    private val timetableResponseSchema = Schema.obj(
        properties = mapOf(
            "lessons" to Schema.array(items = timetableLessonSchema, description = "Elenco lezioni."),
            "aiNote" to Schema.string(description = "Breve nota riepilogativa in italiano.", nullable = true)
        ),
        optionalProperties = listOf("aiNote")
    )

    private val quizQuestionSchema = Schema.obj(
        properties = mapOf(
            "question" to Schema.string(description = "Testo della domanda."),
            "options" to Schema.array(items = Schema.string(), description = "Esattamente 4 opzioni di risposta."),
            "correctIndex" to Schema.integer(description = "Indice 0..3 della risposta esatta."),
            "explanation" to Schema.string(description = "Spiegazione breve e chiara in italiano.")
        )
    )

    private val studyReviewResponseSchema = Schema.obj(
        properties = mapOf(
            "topicTitle" to Schema.string(description = "Titolo breve dell'argomento."),
            "subject" to Schema.string(description = "Materia scolastica o null.", nullable = true),
            "summaryPoints" to Schema.array(items = Schema.string(), description = "4-7 punti chiave di ripasso."),
            "questions" to Schema.array(items = quizQuestionSchema, description = "Esattamente 5 domande quiz.")
        ),
        optionalProperties = listOf("subject")
    )

    private val studyPlanSessionSchema = Schema.obj(
        properties = mapOf(
            "dateIso" to Schema.string(description = "Data YYYY-MM-DD presa dagli slot disponibili."),
            "startTime" to Schema.string(description = "Ora inizio HH:mm presa dagli slot disponibili."),
            "durationMinutes" to Schema.integer(description = "Durata sessione in minuti."),
            "title" to Schema.string(description = "Titolo compatto per il calendario."),
            "topicFocus" to Schema.string(description = "Argomento specifico da studiare in questa sessione."),
            "checklist" to Schema.array(items = Schema.string(), description = "2-4 micro-obiettivi della sessione.")
        )
    )

    private val studyPlanResponseSchema = Schema.obj(
        properties = mapOf(
            "planTitle" to Schema.string(description = "Titolo piano di studio."),
            "aiAdvice" to Schema.string(description = "Consiglio pratico in italiano.", nullable = true),
            "sessions" to Schema.array(items = studyPlanSessionSchema, description = "Sessioni di studio pianificate.")
        ),
        optionalProperties = listOf("aiAdvice")
    )

    private val flashcardSchema = Schema.obj(
        properties = mapOf(
            "front" to Schema.string(description = "Domanda o termine sul fronte della flashcard."),
            "back" to Schema.string(description = "Spiegazione o risposta concisa sul retro.")
        )
    )

    private val notesFlashcardsResponseSchema = Schema.obj(
        properties = mapOf(
            "topicTitle" to Schema.string(description = "Titolo sintetico degli appunti."),
            "subject" to Schema.string(description = "Materia o null.", nullable = true),
            "summaryPoints" to Schema.array(items = Schema.string(), description = "4-6 punti chiave."),
            "flashcards" to Schema.array(items = flashcardSchema, description = "6-8 flashcard per ripasso.")
        ),
        optionalProperties = listOf("subject")
    )

    private val oralQuestionResponseSchema = Schema.obj(
        properties = mapOf(
            "question" to Schema.string(description = "Domanda orale da leggere ad alta voce."),
            "difficulty" to Schema.string(description = "Livello Base, Intermedia o Avanzata."),
            "focusHint" to Schema.string(description = "Breve indizio sui punti chiave attesi.")
        )
    )

    private val oralEvaluationResponseSchema = Schema.obj(
        properties = mapOf(
            "estimatedGrade" to Schema.double(description = "Voto stimato nella scala italiana 1.0..10.0."),
            "verdict" to Schema.string(description = "Giudizio sintetico e costruttivo."),
            "strongPoints" to Schema.array(items = Schema.string(), description = "Punti corretti nella risposta."),
            "missingPoints" to Schema.array(items = Schema.string(), description = "Concetti mancanti o imprecisi."),
            "improvedAnswerHint" to Schema.string(description = "Esempio sintetico di risposta ideale."),
            "followUpQuestion" to Schema.string(description = "Domanda di approfondimento successiva.")
        )
    )

    private val bellSprintCardSchema = Schema.obj(
        properties = mapOf(
            "front" to Schema.string(description = "Domanda lampo sul fronte."),
            "back" to Schema.string(description = "Risposta precisa e concisa."),
            "memoryTip" to Schema.string(description = "Trucco di memoria lampo.")
        )
    )

    private val bellSprintResponseSchema = Schema.obj(
        properties = mapOf(
            "cards" to Schema.array(items = bellSprintCardSchema, description = "Esattamente 3 flashcard sprint.")
        )
    )

    private val extractedGradeSchema = Schema.obj(
        properties = mapOf(
            "subject" to Schema.string(description = "Nome della materia scolastica."),
            "grade" to Schema.double(description = "Voto numerico italiano 1.0..10.0 (es. 7.25 per 7+, 6.75 per 7-)."),
            "title" to Schema.string(description = "Descrizione verifica/orale/scritto.", nullable = true),
            "dateIso" to Schema.string(description = "Data YYYY-MM-DD se visibile.", nullable = true),
            "notes" to Schema.string(description = "Nota docente o dettaglio opzionale.", nullable = true)
        ),
        optionalProperties = listOf("title", "dateIso", "notes")
    )

    private val extractedAttendanceSchema = Schema.obj(
        properties = mapOf(
            "type" to Schema.string(description = "ABSENCE, LATE_ENTRY o EARLY_EXIT."),
            "dateIso" to Schema.string(description = "Data YYYY-MM-DD."),
            "minutesMissed" to Schema.integer(description = "Minuti di lezione persi (300 per assenza intera).", nullable = true),
            "justified" to Schema.boolean(description = "True se risulta giustificata."),
            "note" to Schema.string(description = "Dettaglio o ora di ingresso/uscita.", nullable = true),
            "subject" to Schema.string(description = "Materia se specifica (es. assenza ora specifica).", nullable = true)
        ),
        optionalProperties = listOf("minutesMissed", "note", "subject")
    )

    private val extractedRegisterEventSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Titolo compito/verifica/avviso."),
            "category" to Schema.string(description = "EXAM, HOMEWORK o GENERAL."),
            "dateIso" to Schema.string(description = "Data YYYY-MM-DD."),
            "startTime" to Schema.string(description = "Ora HH:mm se indicata, o null.", nullable = true),
            "notes" to Schema.string(description = "Dettagli aggiuntivi.", nullable = true),
            "subject" to Schema.string(description = "Materia associata o null.", nullable = true)
        ),
        optionalProperties = listOf("startTime", "notes", "subject")
    )

    private val registerDocumentResponseSchema = Schema.obj(
        properties = mapOf(
            "documentType" to Schema.string(description = "VOTI, ASSENZE, DIARIO o MISTO."),
            "summaryNote" to Schema.string(description = "Riepilogo sintetico in italiano."),
            "grades" to Schema.array(items = extractedGradeSchema, description = "Voti rilevati."),
            "attendance" to Schema.array(items = extractedAttendanceSchema, description = "Assenze, ritardi o uscite anticipate."),
            "events" to Schema.array(items = extractedRegisterEventSchema, description = "Compiti, verifiche o eventi rilevati.")
        )
    )

    private val blackboardResponseSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Titolo argomento alla lavagna."),
            "subject" to Schema.string(description = "Materia rilevata."),
            "summaryPoints" to Schema.array(items = Schema.string(), description = "3-6 punti chiave della lezione."),
            "flashcards" to Schema.array(items = flashcardSchema, description = "3-5 flashcard di ripasso.")
        )
    )

    suspend fun parseTimetableImagesWithAi(
        inputs: List<TimetableImageInput>,
        isOnline: Boolean
    ): Result<TimetableScanResult> {
        if (inputs.isEmpty()) {
            return Result.failure(IllegalArgumentException("Seleziona almeno una foto o screenshot dell'orario."))
        }
        if (!isOnline) {
            return Result.failure(IllegalStateException("Serve una connessione Internet per leggere le foto dell'orario con l'AI."))
        }

        val scaledInputs = withContext(Dispatchers.Default) {
            inputs.take(7).map { item ->
                item.dayOfWeek to AiEventParser.scaleBitmapForVision(item.bitmap, maxDim = 1400)
            }
        }

        val forcedSingleDay = scaledInputs
            .mapNotNull { it.first }
            .distinct()
            .singleOrNull()
            ?.takeIf { scaledInputs.all { entry -> entry.first == it } }

        return try {
            val decoded = AiEventParser.executeStructuredJsonWithFallback(
                featureKey = "timetable_vision",
                logTag = TAG,
                primaryModelName = VISION_MODEL_NAME,
                fallbackModelName = FALLBACK_MODEL_NAME,
                systemInstructionText = TIMETABLE_SYSTEM_INSTRUCTION,
                responseSchema = timetableResponseSchema,
                timeoutMs = TIMEOUT_MS,
                jsonContractHint = TIMETABLE_JSON_CONTRACT_HINT,
                buildContent = { hint ->
                    content {
                        scaledInputs.forEachIndexed { idx, (dow, bmp) ->
                            val label = if (dow != null && dow in 1..7) {
                                "Immagine ${idx + 1}: orario specifico per ${italianDayFullName(dow)} (dayOfWeek=$dow)."
                            } else {
                                "Immagine ${idx + 1}: orario scolastico settimanale completo (rileva i giorni da 1=Lun a 7=Dom)."
                            }
                            text(label)
                            image(bmp)
                        }
                        val footer = "Restituisci tutte le lezioni ordinate cronologicamente per giorno e ora di inizio."
                        text(if (hint != null) "$footer\n$hint" else footer)
                    }
                },
                decodeAndValidate = { cleanJson ->
                    val parsed = decodeTimetableJson(cleanJson, forcedDayOfWeek = forcedSingleDay)
                    if (parsed.lessons.isEmpty()) {
                        throw IllegalStateException("Nessuna materia o orario leggibile trovato nella foto.")
                    }
                    parsed
                }
            )
            Result.success(decoded)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Timetable AI scan timed out", e)
            Result.failure(IllegalStateException("Scansione orario scaduta: riprova con immagini più nitide."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Timetable AI scan failed", e)
            Result.failure(IllegalStateException(AiEventParser.mapFriendlyAiError(e, "Impossibile analizzare l'orario.")))
        }
    }

    suspend fun generateStudyReviewWithAi(
        bitmap: Bitmap?,
        topicOrNotes: String,
        subjectHint: String?,
        isOnline: Boolean
    ): Result<StudyReviewContent> {
        val cleanTopic = topicOrNotes.trim()
        val cleanSubject = subjectHint?.trim()?.takeIf { it.isNotBlank() }
        if (bitmap == null && cleanTopic.isBlank()) {
            return Result.failure(IllegalArgumentException("Carica una foto degli appunti o scrivi un argomento da ripassare."))
        }
        if (!isOnline) {
            return Result.failure(IllegalStateException("Connessione Internet richiesta per generare il ripasso e il quiz AI."))
        }

        val scaledBitmap = bitmap?.let {
            withContext(Dispatchers.Default) {
                AiEventParser.scaleBitmapForVision(it, maxDim = 1280)
            }
        }

        val prompt = buildString {
            if (cleanSubject != null) appendLine("Materia: $cleanSubject")
            if (cleanTopic.isNotBlank()) {
                appendLine("Argomento o appunti dello studente:")
                appendLine(cleanTopic.take(1500))
            } else {
                appendLine("Analizza gli appunti/pagine nella foto.")
            }
            append("Crea il ripasso sintetico in punti chiave e esattamente 5 domande a risposta multipla in italiano.")
        }

        return try {
            val decoded = AiEventParser.executeStructuredJsonWithFallback(
                featureKey = if (scaledBitmap != null) "study_vision" else "study_text",
                logTag = TAG,
                primaryModelName = if (scaledBitmap != null) VISION_MODEL_NAME else TEXT_MODEL_NAME,
                fallbackModelName = FALLBACK_MODEL_NAME,
                systemInstructionText = STUDY_SYSTEM_INSTRUCTION,
                responseSchema = studyReviewResponseSchema,
                timeoutMs = TIMEOUT_MS,
                jsonContractHint = STUDY_JSON_CONTRACT_HINT,
                buildContent = { hint ->
                    val fullPrompt = if (hint != null) "$prompt\n$hint" else prompt
                    content {
                        if (scaledBitmap != null) {
                            image(scaledBitmap)
                        }
                        text(fullPrompt)
                    }
                },
                decodeAndValidate = { cleanJson ->
                    val parsed = decodeStudyReviewJson(cleanJson)
                    if (parsed.summaryPoints.isEmpty() && parsed.questions.isEmpty()) {
                        throw IllegalStateException("Impossibile generare punti chiave o quiz da questo contenuto.")
                    }
                    parsed
                }
            )
            Result.success(decoded)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Study review AI failed with timeout", e)
            Result.failure(IllegalStateException("Generazione ripasso scaduta: riprova tra poco."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Study review AI failed", e)
            Result.failure(IllegalStateException(AiEventParser.mapFriendlyAiError(e, "Impossibile generare il ripasso AI.")))
        }
    }

    suspend fun generatePreExamStudyPlanWithAi(
        examTitle: String,
        subject: String?,
        examDate: AppDate,
        notes: String,
        candidateSlots: List<StudySlotCandidate>,
        sessionMinutes: Int,
        isOnline: Boolean
    ): Result<StudyPlanResult> {
        val cleanExam = examTitle.trim().take(120)
        if (cleanExam.isBlank()) {
            return Result.failure(IllegalArgumentException("Inserisci il nome della verifica o dell'argomento."))
        }
        if (candidateSlots.isEmpty()) {
            return Result.failure(IllegalStateException("Nessuno slot libero disponibile prima della verifica."))
        }
        if (!isOnline) {
            return Result.failure(IllegalStateException("Connessione Internet richiesta per generare il piano di studio AI."))
        }

        val cleanSubject = subject?.trim()?.takeIf { it.isNotBlank() }
        val slotsDescription = candidateSlots.joinToString("\n") { slot ->
            "- ${slot.date.toIsoString()} (${slot.date.formatItalianShort()}) dalle ${slot.startTime.formatHHmm()} alle ${slot.endTime.formatHHmm()} (${sessionMinutes} min)"
        }
        val prompt = buildString {
            appendLine("Verifica target: $cleanExam")
            if (cleanSubject != null) appendLine("Materia: $cleanSubject")
            appendLine("Data verifica: ${examDate.toIsoString()} (${examDate.formatItalianFull()})")
            if (notes.isNotBlank()) {
                appendLine("Argomenti / note dello studente: ${notes.trim().take(800)}")
            }
            appendLine("Slot liberi disponibili (usa queste date e orari):")
            appendLine(slotsDescription)
            append("Genera ${candidateSlots.size} sessioni di studio progressive e ben organizzate.")
        }

        return try {
            val decoded = AiEventParser.executeStructuredJsonWithFallback(
                featureKey = "study_plan",
                logTag = TAG,
                primaryModelName = TEXT_MODEL_NAME,
                fallbackModelName = FALLBACK_MODEL_NAME,
                systemInstructionText = STUDY_PLAN_SYSTEM_INSTRUCTION,
                responseSchema = studyPlanResponseSchema,
                timeoutMs = TIMEOUT_MS,
                jsonContractHint = STUDY_PLAN_JSON_CONTRACT_HINT,
                buildContent = { hint ->
                    content { text(if (hint != null) "$prompt\n$hint" else prompt) }
                },
                decodeAndValidate = { cleanJson ->
                    val parsed = decodeStudyPlanJson(
                        rawJson = cleanJson,
                        examTitle = cleanExam,
                        subject = cleanSubject,
                        candidateSlots = candidateSlots,
                        defaultMinutes = sessionMinutes
                    )
                    if (parsed.sessions.isEmpty()) {
                        throw IllegalStateException("Impossibile generare sessioni dal piano di studio.")
                    }
                    parsed
                }
            )
            Result.success(decoded)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Study plan AI timed out", e)
            Result.failure(IllegalStateException("Generazione piano scaduta: riprova tra poco."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Study plan AI failed", e)
            Result.failure(IllegalStateException(AiEventParser.mapFriendlyAiError(e, "Impossibile generare il piano di studio AI.")))
        }
    }

    suspend fun generateNotesSummaryAndFlashcardsWithAi(
        subjectHint: String?,
        rawNotes: String,
        isOnline: Boolean
    ): Result<NotesAiResult> {
        val cleanNotes = rawNotes.trim()
        if (cleanNotes.length < 10) {
            return Result.failure(IllegalArgumentException("Scrivi o detta almeno qualche frase di appunti."))
        }
        if (!isOnline) {
            return Result.failure(IllegalStateException("Connessione Internet richiesta per riassumere e creare flashcard AI."))
        }
        val cleanSubject = subjectHint?.trim()?.takeIf { it.isNotBlank() }
        val prompt = buildString {
            if (cleanSubject != null) appendLine("Materia: $cleanSubject")
            appendLine("Appunti o trascrizione vocale dello studente:")
            appendLine(cleanNotes.take(3500))
            append("Genera titolo, 4-6 punti chiave e 6-8 flashcard Q&A.")
        }

        return try {
            val decoded = AiEventParser.executeStructuredJsonWithFallback(
                featureKey = "notes_flashcards",
                logTag = TAG,
                primaryModelName = TEXT_MODEL_NAME,
                fallbackModelName = FALLBACK_MODEL_NAME,
                systemInstructionText = NOTES_FLASHCARDS_SYSTEM_INSTRUCTION,
                responseSchema = notesFlashcardsResponseSchema,
                timeoutMs = TIMEOUT_MS,
                jsonContractHint = NOTES_FLASHCARDS_JSON_CONTRACT_HINT,
                buildContent = { hint ->
                    content { text(if (hint != null) "$prompt\n$hint" else prompt) }
                },
                decodeAndValidate = { cleanJson ->
                    val parsed = decodeNotesAiJson(cleanJson, fallbackSubject = cleanSubject)
                    if (parsed.summaryPoints.isEmpty() && parsed.flashcards.isEmpty()) {
                        throw IllegalStateException("Nessun punto chiave o flashcard generata.")
                    }
                    parsed
                }
            )
            Result.success(decoded)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Notes AI timed out", e)
            Result.failure(IllegalStateException("Elaborazione appunti scaduta: riprova tra poco."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Notes AI failed", e)
            Result.failure(IllegalStateException(AiEventParser.mapFriendlyAiError(e, "Impossibile analizzare gli appunti.")))
        }
    }

    suspend fun generateOralExamQuestion(
        subject: String,
        topic: String,
        previousFeedback: String? = null,
        isOnline: Boolean
    ): Result<OralExamQuestion> {
        val cleanSubject = subject.trim().take(60)
        val cleanTopic = topic.trim().take(300)
        if (cleanSubject.isBlank() && cleanTopic.isBlank()) {
            return Result.failure(IllegalArgumentException("Seleziona una materia o scrivi l'argomento dell'interrogazione."))
        }
        if (!isOnline) {
            return Result.failure(IllegalStateException("Connessione Internet richiesta per avviare l'interrogazione AI."))
        }

        val prompt = buildString {
            if (cleanSubject.isNotBlank()) appendLine("Materia: $cleanSubject")
            if (cleanTopic.isNotBlank()) appendLine("Argomento richiesto: $cleanTopic")
            if (!previousFeedback.isNullOrBlank()) {
                appendLine("Nota su domanda precedente (evita ripetizioni): ${previousFeedback.take(220)}")
            }
            append("Genera una domanda orale realistica e chiara in italiano.")
        }

        return try {
            val decoded = AiEventParser.executeStructuredJsonWithFallback(
                featureKey = "oral_exam_question",
                logTag = TAG,
                primaryModelName = TEXT_MODEL_NAME,
                fallbackModelName = FALLBACK_MODEL_NAME,
                systemInstructionText = ORAL_QUESTION_SYSTEM_INSTRUCTION,
                responseSchema = oralQuestionResponseSchema,
                timeoutMs = TIMEOUT_MS,
                jsonContractHint = ORAL_QUESTION_JSON_CONTRACT_HINT,
                buildContent = { hint ->
                    content { text(if (hint != null) "$prompt\n$hint" else prompt) }
                },
                decodeAndValidate = { cleanJson ->
                    decodeOralQuestionJson(cleanJson)
                }
            )
            Result.success(decoded)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Oral question AI timed out", e)
            Result.failure(IllegalStateException("Generazione domanda scaduta: riprova."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Oral question AI failed", e)
            Result.failure(IllegalStateException(AiEventParser.mapFriendlyAiError(e, "Impossibile generare la domanda orale.")))
        }
    }

    suspend fun evaluateOralExamAnswer(
        subject: String,
        topic: String,
        question: String,
        studentAnswer: String,
        isOnline: Boolean
    ): Result<OralExamEvaluation> {
        val cleanAnswer = studentAnswer.trim()
        if (cleanAnswer.length < 8) {
            return Result.failure(IllegalArgumentException("Esponi o scrivi una risposta un po' più articolata prima di chiedere il voto."))
        }
        if (!isOnline) {
            return Result.failure(IllegalStateException("Connessione Internet richiesta per la valutazione orale AI."))
        }

        val prompt = buildString {
            if (subject.isNotBlank()) appendLine("Materia: ${subject.trim().take(60)}")
            if (topic.isNotBlank()) appendLine("Argomento: ${topic.trim().take(240)}")
            appendLine("Domanda del professore: ${question.trim().take(400)}")
            appendLine("Risposta dello studente:")
            appendLine(cleanAnswer.take(3000))
            append("Assegna il voto (1..10) e genera feedback dettagliato in JSON.")
        }

        return try {
            val decoded = AiEventParser.executeStructuredJsonWithFallback(
                featureKey = "oral_exam_eval",
                logTag = TAG,
                primaryModelName = TEXT_MODEL_NAME,
                fallbackModelName = FALLBACK_MODEL_NAME,
                systemInstructionText = ORAL_EVALUATION_SYSTEM_INSTRUCTION,
                responseSchema = oralEvaluationResponseSchema,
                timeoutMs = TIMEOUT_MS,
                jsonContractHint = ORAL_EVALUATION_JSON_CONTRACT_HINT,
                buildContent = { hint ->
                    content { text(if (hint != null) "$prompt\n$hint" else prompt) }
                },
                decodeAndValidate = { cleanJson ->
                    decodeOralEvaluationJson(cleanJson)
                }
            )
            Result.success(decoded)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Oral evaluation AI timed out", e)
            Result.failure(IllegalStateException("Valutazione risposta scaduta: riprova tra poco."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Oral evaluation AI failed", e)
            Result.failure(IllegalStateException(AiEventParser.mapFriendlyAiError(e, "Impossibile valutare la risposta orale.")))
        }
    }

    suspend fun generateBellSprintCards(
        subject: String,
        contextTitle: String? = null,
        isOnline: Boolean
    ): Result<List<BellSprintCard>> {
        val cleanSubject = subject.trim().take(60).ifBlank { "Cultura Generale" }
        if (!isOnline) {
            return Result.failure(IllegalStateException("Connessione Internet richiesta per generare le schede lampo AI."))
        }

        val prompt = buildString {
            appendLine("Materia prossima ora / verifica: $cleanSubject")
            if (!contextTitle.isNullOrBlank()) {
                appendLine("Contesto evento / verifica: ${contextTitle.trim().take(160)}")
            }
            append("Genera esattamente 3 carte lampo essenziali per il ripasso in 60 secondi.")
        }

        return try {
            val decoded = AiEventParser.executeStructuredJsonWithFallback(
                featureKey = "bell_sprint",
                logTag = TAG,
                primaryModelName = TEXT_MODEL_NAME,
                fallbackModelName = FALLBACK_MODEL_NAME,
                systemInstructionText = BELL_SPRINT_SYSTEM_INSTRUCTION,
                responseSchema = bellSprintResponseSchema,
                timeoutMs = TIMEOUT_MS,
                jsonContractHint = BELL_SPRINT_JSON_CONTRACT_HINT,
                buildContent = { hint ->
                    content { text(if (hint != null) "$prompt\n$hint" else prompt) }
                },
                decodeAndValidate = { cleanJson ->
                    val parsed = decodeBellSprintJson(cleanJson)
                    if (parsed.isEmpty()) {
                        throw IllegalStateException("Nessuna carta di ripasso lampo generata.")
                    }
                    parsed
                }
            )
            Result.success(decoded)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Bell sprint AI timed out", e)
            Result.failure(IllegalStateException("Generazione ripasso lampo scaduta: riprova."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Bell sprint AI failed", e)
            Result.failure(IllegalStateException(AiEventParser.mapFriendlyAiError(e, "Impossibile generare le carte lampo AI.")))
        }
    }

    suspend fun analyzeSchoolDocumentPhotoWithAi(
        bitmap: Bitmap,
        knownSubjects: List<String>,
        today: AppDate,
        modeHint: String = "Auto",
        isOnline: Boolean
    ): Result<ExtractedRegisterDocument> {
        if (!isOnline) {
            return Result.failure(IllegalStateException("Connessione Internet richiesta per analizzare foto di registro e voti con AI."))
        }
        val scaledBitmap = withContext(Dispatchers.Default) {
            AiEventParser.scaleBitmapForVision(bitmap, maxDim = 1500)
        }
        val subjectsListStr = if (knownSubjects.isEmpty()) {
            "Nessuna materia predefinita (usa nomi italiani standard come Matematica, Italiano, Inglese, Storia, Fisica)."
        } else {
            knownSubjects.joinToString(", ")
        }
        val prompt = buildString {
            appendLine("Data odierna di riferimento: ${today.toIsoString()} (${today.formatItalianFull()}).")
            appendLine("Modalità preferita dall'utente: $modeHint.")
            appendLine("Materie conosciute nello studente (mappa i voti su questi nomi quando corrispondono): $subjectsListStr")
            append("Analizza la foto/screenshot ed estrai tutti i voti, assenze/ritardi/uscite e compiti/verifiche presenti.")
        }

        return try {
            val decoded = AiEventParser.executeStructuredJsonWithFallback(
                featureKey = "register_photo_vision",
                logTag = TAG,
                primaryModelName = VISION_MODEL_NAME,
                fallbackModelName = FALLBACK_MODEL_NAME,
                systemInstructionText = REGISTER_DOC_SYSTEM_INSTRUCTION,
                responseSchema = registerDocumentResponseSchema,
                timeoutMs = TIMEOUT_MS,
                jsonContractHint = REGISTER_DOC_JSON_CONTRACT_HINT,
                buildContent = { hint ->
                    content {
                        image(scaledBitmap)
                        text(if (hint != null) "$prompt\n$hint" else prompt)
                    }
                },
                decodeAndValidate = { cleanJson ->
                    val parsed = decodeRegisterDocumentJson(
                        rawJson = cleanJson,
                        knownSubjects = knownSubjects,
                        today = today
                    )
                    if (parsed.grades.isEmpty() && parsed.attendance.isEmpty() && parsed.events.isEmpty()) {
                        throw IllegalStateException("Non ho trovato voti, assenze o impegni leggibili in questa immagine.")
                    }
                    parsed
                }
            )
            Result.success(decoded)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Register photo AI timed out", e)
            Result.failure(IllegalStateException("Analisi immagine scaduta: riprova con uno screenshot più nitido."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Register photo AI failed", e)
            Result.failure(IllegalStateException(AiEventParser.mapFriendlyAiError(e, "Impossibile analizzare la foto del registro.")))
        }
    }

    suspend fun analyzeBlackboardPhotoWithAi(
        bitmap: Bitmap,
        detectedSubjectHint: String?,
        knownSubjects: List<String>,
        isOnline: Boolean
    ): Result<BlackboardAnalysisResult> {
        if (!isOnline) {
            return Result.failure(IllegalStateException("Connessione Internet richiesta per trascrivere la lavagna con AI."))
        }
        val scaledBitmap = withContext(Dispatchers.Default) {
            AiEventParser.scaleBitmapForVision(bitmap, maxDim = 1400)
        }
        val cleanHint = detectedSubjectHint?.trim()?.takeIf { it.isNotBlank() }
        val prompt = buildString {
            if (cleanHint != null) {
                appendLine("Materia stimata dall'orario scolastico corrente: $cleanHint")
            }
            if (knownSubjects.isNotEmpty()) {
                appendLine("Materie dello studente: ${knownSubjects.joinToString(", ")}")
            }
            append("Trascrivi e sintetizza i concetti chiave dalla foto della lavagna, poi genera 3-5 flashcard.")
        }

        return try {
            val decoded = AiEventParser.executeStructuredJsonWithFallback(
                featureKey = "blackboard_vision",
                logTag = TAG,
                primaryModelName = VISION_MODEL_NAME,
                fallbackModelName = FALLBACK_MODEL_NAME,
                systemInstructionText = BLACKBOARD_SYSTEM_INSTRUCTION,
                responseSchema = blackboardResponseSchema,
                timeoutMs = TIMEOUT_MS,
                jsonContractHint = BLACKBOARD_JSON_CONTRACT_HINT,
                buildContent = { hint ->
                    content {
                        image(scaledBitmap)
                        text(if (hint != null) "$prompt\n$hint" else prompt)
                    }
                },
                decodeAndValidate = { cleanJson ->
                    decodeBlackboardJson(
                        rawJson = cleanJson,
                        fallbackSubject = cleanHint ?: knownSubjects.firstOrNull() ?: "Generale",
                        knownSubjects = knownSubjects
                    )
                }
            )
            Result.success(decoded)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Blackboard AI timed out", e)
            Result.failure(IllegalStateException("Lettura lavagna scaduta: riprova con una foto più vicina."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Blackboard AI failed", e)
            Result.failure(IllegalStateException(AiEventParser.mapFriendlyAiError(e, "Impossibile analizzare la foto della lavagna.")))
        }
    }

    internal fun decodeTimetableJson(
        rawJson: String,
        forcedDayOfWeek: Int? = null
    ): TimetableScanResult {
        val root = JSONObject(AiEventParser.extractCleanJson(rawJson))
        val aiNote = root.optString("aiNote").trim().takeIf {
            it.isNotEmpty() && !it.equals("null", ignoreCase = true)
        }?.take(120)
        val arr = root.optJSONArray("lessons") ?: return TimetableScanResult(emptyList(), aiNote)

        val parsed = buildList {
            for (i in 0 until arr.length().coerceAtMost(90)) {
                val obj = arr.optJSONObject(i) ?: continue
                val subject = obj.optString("subject").trim().take(60)
                if (subject.isBlank()) continue

                val parsedDay = forcedDayOfWeek?.takeIf { it in 1..7 }
                    ?: parseDayOfWeekValue(obj.opt("dayOfWeek"))
                val dayOfWeek = parsedDay.coerceIn(1, 7)

                val startParsed = AppTime.parse(obj.optString("startTime").trim()) ?: AppTime(8, 15)
                val endParsed = AppTime.parse(obj.optString("endTime").trim())
                    ?.takeIf { it > startParsed }
                    ?: startParsed.plusMinutes(60)

                val room = obj.optNullableString("room")?.take(30).orEmpty()
                val materials = obj.optNullableString("materials")?.take(80).orEmpty()

                add(
                    SchoolLesson(
                        id = "ai_${dayOfWeek}_${startParsed.formatHHmm()}_$i",
                        dayOfWeek = dayOfWeek,
                        startTime = startParsed.formatHHmm(),
                        endTime = endParsed.formatHHmm(),
                        subject = subject,
                        room = room,
                        materials = materials
                    )
                )
            }
        }
        return TimetableScanResult(
            lessons = SchoolLesson.normalizeAndSort(parsed),
            aiNote = aiNote
        )
    }

    internal fun decodeStudyReviewJson(rawJson: String): StudyReviewContent {
        val root = JSONObject(AiEventParser.extractCleanJson(rawJson))
        val topicTitle = root.optString("topicTitle").trim().ifBlank { "Ripasso rapido" }.take(120)
        val subject = root.optNullableString("subject")?.take(50)

        val summaryArr = root.optJSONArray("summaryPoints")
        val points = buildList {
            if (summaryArr != null) {
                for (i in 0 until summaryArr.length().coerceAtMost(10)) {
                    val text = summaryArr.optString(i).trim()
                    if (text.isNotBlank() && !text.equals("null", ignoreCase = true)) {
                        add(text.take(260))
                    }
                }
            }
        }

        val qArr = root.optJSONArray("questions")
        val questions = buildList {
            if (qArr != null) {
                for (i in 0 until qArr.length().coerceAtMost(8)) {
                    val obj = qArr.optJSONObject(i) ?: continue
                    val qText = obj.optString("question").trim().take(260)
                    if (qText.isBlank()) continue
                    val optArr = obj.optJSONArray("options") ?: continue
                    val options = buildList {
                        for (j in 0 until optArr.length().coerceAtMost(4)) {
                            val opt = optArr.optString(j).trim().take(160)
                            if (opt.isNotBlank()) add(opt)
                        }
                    }
                    if (options.size < 2) continue
                    val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, options.lastIndex)
                    val explanation = obj.optString("explanation").trim().take(320)
                    add(
                        StudyQuizQuestion(
                            question = qText,
                            options = options,
                            correctIndex = correctIdx,
                            explanation = explanation
                        )
                    )
                }
            }
        }

        return StudyReviewContent(
            topicTitle = topicTitle,
            subject = subject,
            summaryPoints = points,
            questions = questions
        )
    }

    internal fun decodeStudyPlanJson(
        rawJson: String,
        examTitle: String,
        subject: String?,
        candidateSlots: List<StudySlotCandidate>,
        defaultMinutes: Int
    ): StudyPlanResult {
        val root = JSONObject(AiEventParser.extractCleanJson(rawJson))
        val planTitle = root.optString("planTitle").trim().ifBlank { "Piano per $examTitle" }.take(120)
        val aiAdvice = root.optNullableString("aiAdvice")?.take(280)
        val arr = root.optJSONArray("sessions")

        val sessions = buildList {
            if (arr != null) {
                val limit = arr.length().coerceAtMost(candidateSlots.size.coerceAtLeast(8))
                for (i in 0 until limit) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val slotFallback = candidateSlots.getOrNull(i)
                    val parsedDate = AppDate.parseIso(obj.optString("dateIso").trim())
                        ?: slotFallback?.date
                        ?: continue
                    val parsedTime = AppTime.parse(obj.optString("startTime").trim())
                        ?: slotFallback?.startTime
                        ?: AppTime(15, 30)
                    val mins = obj.optInt("durationMinutes", defaultMinutes).coerceIn(20, 180)
                    val title = obj.optString("title").trim().ifBlank {
                        "Studio ${subject ?: examTitle}"
                    }.take(110)
                    val focus = obj.optString("topicFocus").trim().take(240)
                    val chkArr = obj.optJSONArray("checklist")
                    val checklist = buildList {
                        if (chkArr != null) {
                            for (c in 0 until chkArr.length().coerceAtMost(5)) {
                                val item = chkArr.optString(c).trim().take(120)
                                if (item.isNotBlank()) add(item)
                            }
                        }
                    }
                    add(
                        StudyPlanSessionDraft(
                            id = "sp_${i}_${parsedDate.toIsoString()}_${parsedTime.formatHHmm()}",
                            title = title,
                            subject = subject,
                            date = parsedDate,
                            startTime = parsedTime,
                            durationMinutes = mins,
                            topicFocus = focus,
                            checklist = checklist,
                            selected = true
                        )
                    )
                }
            }
        }.sortedWith(compareBy<StudyPlanSessionDraft> { it.date }.thenBy { it.startTime.toTotalMinutes() })

        return StudyPlanResult(
            planTitle = planTitle,
            examTitle = examTitle,
            aiAdvice = aiAdvice,
            sessions = sessions
        )
    }

    internal fun decodeNotesAiJson(
        rawJson: String,
        fallbackSubject: String? = null
    ): NotesAiResult {
        val root = JSONObject(AiEventParser.extractCleanJson(rawJson))
        val topicTitle = root.optString("topicTitle").trim().ifBlank { "Appunti di studio" }.take(120)
        val subject = root.optNullableString("subject")?.take(50) ?: fallbackSubject
        val ptsArr = root.optJSONArray("summaryPoints")
        val points = buildList {
            if (ptsArr != null) {
                for (i in 0 until ptsArr.length().coerceAtMost(8)) {
                    val t = ptsArr.optString(i).trim()
                    if (t.isNotBlank() && !t.equals("null", ignoreCase = true)) {
                        add(t.take(260))
                    }
                }
            }
        }
        val cardsArr = root.optJSONArray("flashcards")
        val cards = buildList {
            if (cardsArr != null) {
                for (i in 0 until cardsArr.length().coerceAtMost(12)) {
                    val obj = cardsArr.optJSONObject(i) ?: continue
                    val front = obj.optString("front").trim().take(220)
                    val back = obj.optString("back").trim().take(360)
                    if (front.isNotBlank() && back.isNotBlank()) {
                        add(
                            FlashcardItem(
                                id = "fc_${System.currentTimeMillis()}_$i",
                                front = front,
                                back = back,
                                mastered = false
                            )
                        )
                    }
                }
            }
        }
        return NotesAiResult(
            topicTitle = topicTitle,
            subject = subject,
            summaryPoints = points,
            flashcards = cards
        )
    }

    internal fun decodeOralQuestionJson(rawJson: String): OralExamQuestion {
        val root = JSONObject(AiEventParser.extractCleanJson(rawJson))
        val q = root.optString("question").trim().take(420)
        if (q.isBlank()) {
            throw IllegalStateException("Il professore AI non ha restituito una domanda valida.")
        }
        val diff = root.optString("difficulty").trim().ifBlank { "Intermedia" }.take(30)
        val hint = root.optString("focusHint").trim().take(240)
        return OralExamQuestion(
            question = q,
            difficulty = diff,
            focusHint = hint
        )
    }

    internal fun decodeOralEvaluationJson(rawJson: String): OralExamEvaluation {
        val root = JSONObject(AiEventParser.extractCleanJson(rawJson))
        val rawGrade = root.optDouble("estimatedGrade", 6.0)
        val roundedQuarter = ((rawGrade.coerceIn(1.0, 10.0) * 4.0).roundToInt() / 4.0).coerceIn(1.0, 10.0)
        val verdict = root.optString("verdict").trim().ifBlank { "Valutazione completata." }.take(280)

        val strongArr = root.optJSONArray("strongPoints")
        val strongPoints = buildList {
            if (strongArr != null) {
                for (i in 0 until strongArr.length().coerceAtMost(4)) {
                    val s = strongArr.optString(i).trim().take(220)
                    if (s.isNotBlank() && !s.equals("null", ignoreCase = true)) add(s)
                }
            }
        }
        val missingArr = root.optJSONArray("missingPoints")
        val missingPoints = buildList {
            if (missingArr != null) {
                for (i in 0 until missingArr.length().coerceAtMost(4)) {
                    val s = missingArr.optString(i).trim().take(220)
                    if (s.isNotBlank() && !s.equals("null", ignoreCase = true)) add(s)
                }
            }
        }
        val improved = root.optString("improvedAnswerHint").trim().take(340)
        val followUp = root.optString("followUpQuestion").trim().take(280)
        return OralExamEvaluation(
            estimatedGrade = roundedQuarter,
            verdict = verdict,
            strongPoints = strongPoints,
            missingPoints = missingPoints,
            improvedAnswerHint = improved,
            followUpQuestion = followUp
        )
    }

    internal fun decodeBellSprintJson(rawJson: String): List<BellSprintCard> {
        val root = JSONObject(AiEventParser.extractCleanJson(rawJson))
        val arr = root.optJSONArray("cards") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length().coerceAtMost(5)) {
                val obj = arr.optJSONObject(i) ?: continue
                val front = obj.optString("front").trim().take(180)
                val back = obj.optString("back").trim().take(280)
                val tip = obj.optString("memoryTip").trim().take(140)
                if (front.isNotBlank() && back.isNotBlank()) {
                    add(BellSprintCard(front = front, back = back, memoryTip = tip))
                }
            }
        }
    }

    internal fun decodeRegisterDocumentJson(
        rawJson: String,
        knownSubjects: List<String>,
        today: AppDate
    ): ExtractedRegisterDocument {
        val root = JSONObject(AiEventParser.extractCleanJson(rawJson))
        val docType = root.optString("documentType").trim().uppercase(Locale.ITALIAN).ifBlank { "MISTO" }
        val summaryNote = root.optNullableString("summaryNote")?.take(240) ?: "Documento analizzato"
        val nowMs = System.currentTimeMillis()

        val gradesArr = root.optJSONArray("grades")
        val grades = buildList {
            if (gradesArr != null) {
                for (i in 0 until gradesArr.length().coerceAtMost(40)) {
                    val obj = gradesArr.optJSONObject(i) ?: continue
                    val rawSub = obj.optString("subject").trim()
                    val rawVal = obj.optDouble("grade", Double.NaN)
                    if (rawSub.isBlank() || rawVal.isNaN()) continue
                    val cleanGrade = ((rawVal.coerceIn(1.0, 10.0) * 4.0).roundToInt() / 4.0).coerceIn(1.0, 10.0)
                    val matchedSubject = ProfessionalToolsEngine.matchCanonicalSubject(rawSub, knownSubjects)
                    val date = AppDate.parseIso(obj.optString("dateIso").trim()) ?: today
                    val title = obj.optNullableString("title")?.take(100)
                        ?: "Verifica di $matchedSubject"
                    val notes = obj.optNullableString("notes")?.take(160).orEmpty()
                    add(
                        ExtractedGradeItem(
                            id = "aigrade_${nowMs}_$i",
                            subject = matchedSubject,
                            grade = cleanGrade,
                            title = title,
                            date = date,
                            notes = notes
                        )
                    )
                }
            }
        }

        val attArr = root.optJSONArray("attendance")
        val attendance = buildList {
            if (attArr != null) {
                for (i in 0 until attArr.length().coerceAtMost(40)) {
                    val obj = attArr.optJSONObject(i) ?: continue
                    val type = AttendanceType.fromRaw(obj.optString("type"))
                    val date = AppDate.parseIso(obj.optString("dateIso").trim()) ?: today
                    val mins = obj.optInt("minutesMissed", type.defaultMinutesMissed).coerceIn(5, 480)
                    val justified = obj.optBoolean("justified", false)
                    val note = obj.optNullableString("note")?.take(160).orEmpty()
                    val subRaw = obj.optNullableString("subject")
                    val matchedSub = subRaw?.let { ProfessionalToolsEngine.matchCanonicalSubject(it, knownSubjects) }
                    add(
                        ExtractedAttendanceItem(
                            id = "aiatt_${nowMs}_$i",
                            type = type,
                            date = date,
                            minutesMissed = mins,
                            justified = justified,
                            note = note,
                            subject = matchedSub
                        )
                    )
                }
            }
        }

        val evArr = root.optJSONArray("events")
        val events = buildList {
            if (evArr != null) {
                for (i in 0 until evArr.length().coerceAtMost(30)) {
                    val obj = evArr.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim().take(120)
                    if (title.isBlank()) continue
                    val catRaw = obj.optString("category").trim().uppercase(Locale.ITALIAN)
                    val cat = when {
                        catRaw.contains("EXAM") || catRaw.contains("VERIF") -> EventCategory.EXAM
                        catRaw.contains("HOME") || catRaw.contains("COMP") -> EventCategory.HOMEWORK
                        catRaw.contains("BIRTH") -> EventCategory.BIRTHDAY
                        else -> EventCategory.GENERAL
                    }
                    val date = AppDate.parseIso(obj.optString("dateIso").trim()) ?: today
                    val startTime = obj.optNullableString("startTime")?.let { AppTime.parse(it) }
                    val notes = obj.optNullableString("notes")?.take(240).orEmpty()
                    val subRaw = obj.optNullableString("subject")
                    val matchedSub = subRaw?.let { ProfessionalToolsEngine.matchCanonicalSubject(it, knownSubjects) }
                    add(
                        ParsedEventDraft(
                            title = title,
                            category = cat,
                            startDate = date,
                            endDate = date,
                            allDay = startTime == null,
                            startTime = startTime,
                            endTime = startTime?.plusMinutes(60),
                            notes = notes,
                            subject = matchedSub
                        )
                    )
                }
            }
        }

        return ExtractedRegisterDocument(
            documentType = docType,
            summaryNote = summaryNote,
            grades = grades,
            attendance = attendance,
            events = events
        )
    }

    internal fun decodeBlackboardJson(
        rawJson: String,
        fallbackSubject: String,
        knownSubjects: List<String>
    ): BlackboardAnalysisResult {
        val root = JSONObject(AiEventParser.extractCleanJson(rawJson))
        val title = root.optString("title").trim().ifBlank { "Appunti dalla lavagna" }.take(120)
        val rawSubject = root.optNullableString("subject") ?: fallbackSubject
        val subject = ProfessionalToolsEngine.matchCanonicalSubject(rawSubject, knownSubjects)
        val ptsArr = root.optJSONArray("summaryPoints")
        val points = buildList {
            if (ptsArr != null) {
                for (i in 0 until ptsArr.length().coerceAtMost(8)) {
                    val t = ptsArr.optString(i).trim().take(260)
                    if (t.isNotBlank() && !t.equals("null", ignoreCase = true)) add(t)
                }
            }
        }
        val cardsArr = root.optJSONArray("flashcards")
        val nowMs = System.currentTimeMillis()
        val cards = buildList {
            if (cardsArr != null) {
                for (i in 0 until cardsArr.length().coerceAtMost(8)) {
                    val obj = cardsArr.optJSONObject(i) ?: continue
                    val f = obj.optString("front").trim().take(220)
                    val b = obj.optString("back").trim().take(360)
                    if (f.isNotBlank() && b.isNotBlank()) {
                        add(FlashcardItem(id = "bb_${nowMs}_$i", front = f, back = b))
                    }
                }
            }
        }
        return BlackboardAnalysisResult(
            title = title,
            subject = subject,
            summaryPoints = points,
            flashcards = cards
        )
    }

    private fun parseDayOfWeekValue(raw: Any?): Int {
        if (raw is Number) {
            return raw.toInt().coerceIn(1, 7)
        }
        val str = raw?.toString()?.trim()?.lowercase(Locale.ITALIAN).orEmpty()
        str.toIntOrNull()?.let { return it.coerceIn(1, 7) }
        return when {
            str.startsWith("lun") || str.startsWith("mon") -> 1
            str.startsWith("mar") || str.startsWith("tue") -> 2
            str.startsWith("mer") || str.startsWith("wed") -> 3
            str.startsWith("gio") || str.startsWith("thu") -> 4
            str.startsWith("ven") || str.startsWith("fri") -> 5
            str.startsWith("sab") || str.startsWith("sat") -> 6
            str.startsWith("dom") || str.startsWith("sun") -> 7
            else -> 1
        }
    }

    private fun italianDayFullName(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "Lunedì"
        2 -> "Martedì"
        3 -> "Mercoledì"
        4 -> "Giovedì"
        5 -> "Venerdì"
        6 -> "Sabato"
        7 -> "Domenica"
        else -> "Lunedì"
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = optString(key).trim()
        return value.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }
}
