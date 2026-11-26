package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AppTime
import com.example.model.SchoolLesson
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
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
