package com.celllock.app.ai

import com.celllock.app.domain.model.AiCoachConfig
import com.celllock.app.domain.model.AiCoachInsight
import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.CoachChatMessage
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.LockedApp
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.domain.model.UserProgress
import com.celllock.app.domain.model.WeightRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class CoachTelemetrySnapshot(
    val progress: UserProgress,
    val tasks: List<DailyTask>,
    val lockedApps: List<LockedApp>,
    val profile: BodyProfile,
    val recentWeights: List<WeightRecord>,
    val weighedInToday: Boolean
)

sealed interface MistralResult {
    data class Success(val insight: AiCoachInsight) : MistralResult
    data class Error(val message: String) : MistralResult
}

/**
 * Native HTTP client for Mistral API (hosting DeepSeek V4.1 Flash: deepseek-v4.1-flash-1017).
 * Uses zero external networking libraries.
 */
object MistralCoachClient {
    private const val ENDPOINT = "https://api.mistral.ai/v1/chat/completions"

    suspend fun generateDashboardInsight(
        config: AiCoachConfig,
        snapshot: CoachTelemetrySnapshot
    ): MistralResult {
        val apiKey = config.mistralApiKey.trim()
        if (apiKey.isBlank()) {
            return MistralResult.Success(buildOfflineInsight(snapshot))
        }

        val prompt = buildString {
            appendLine("Analizá mis datos reales de hoy y dame un comentario breve (máximo 2-3 oraciones, directo, cercano y motivador, sin relleno).")
            appendLine("Mencioná concretamente mi progreso en peso/masa muscular, uso de apps o tareas pendientes.")
            appendLine("Empezá tu respuesta con UNA etiqueta de ánimo entre corchetes: [PROUD], [HAPPY], [CHEERING], [STRICT] o [THINKING].")
            appendLine()
            append(buildTelemetryContext(snapshot))
        }

        return callMistral(
            apiKey = apiKey,
            modelId = config.modelId.ifBlank { "deepseek-v4.1-flash-1017" },
            mascotName = config.mascotName.ifBlank { "Meek" },
            history = emptyList(),
            userMessage = prompt,
            snapshot = snapshot
        )
    }

    suspend fun sendChatMessage(
        config: AiCoachConfig,
        snapshot: CoachTelemetrySnapshot,
        history: List<CoachChatMessage>,
        userQuestion: String
    ): MistralResult {
        val apiKey = config.mistralApiKey.trim()
        if (apiKey.isBlank()) {
            return MistralResult.Error("Configurá tu API key de Mistral en Ajustes para chatear con DeepSeek V4.1 Flash.")
        }

        return callMistral(
            apiKey = apiKey,
            modelId = config.modelId.ifBlank { "deepseek-v4.1-flash-1017" },
            mascotName = config.mascotName.ifBlank { "Meek" },
            history = history.takeLast(8),
            userMessage = userQuestion,
            snapshot = snapshot
        )
    }

    fun buildOfflineInsight(snapshot: CoachTelemetrySnapshot): AiCoachInsight {
        val enabledTasks = snapshot.tasks.filter { it.isEnabled }
        val completedCount = enabledTasks.count { it.isCompletedToday }
        val totalUsageMin = snapshot.lockedApps.sumOf { it.usedTodaySeconds } / 60L
        val latest = snapshot.recentWeights.firstOrNull()
        val oldest = snapshot.recentWeights.lastOrNull()

        val muscleDelta = if (latest != null && oldest != null && latest.id != oldest.id) {
            latest.muscleMassKg - oldest.muscleMassKg
        } else null

        val (mood, text) = when {
            enabledTasks.isNotEmpty() && completedCount == enabledTasks.size && snapshot.weighedInToday -> {
                val muscleNote = if (muscleDelta != null && muscleDelta > 0.1) {
                    " Además sumaste +${String.format(Locale.US, "%.1f", muscleDelta)} kg de masa muscular."
                } else ""
                MascotMood.CHEERING to "Completaste todas tus tareas de hoy y te pesaste.$muscleNote Racha de ${snapshot.progress.currentStreakDays}d activa."
            }

            !snapshot.weighedInToday -> {
                MascotMood.THINKING to "Todavía no registraste tu pesaje de hoy. Llevás $completedCount/${enabledTasks.size} tareas y ${totalUsageMin}m en apps protegidas."
            }

            totalUsageMin >= 45L -> {
                MascotMood.STRICT to "Ojo: ya sumás ${totalUsageMin}m hoy en apps distractoras. Te quedan ${enabledTasks.size - completedCount} tareas pendientes."
            }

            latest != null && muscleDelta != null && muscleDelta >= 0.1 -> {
                MascotMood.PROUD to "Venís bien: ${latest.weightKg} kg y +${String.format(Locale.US, "%.1f", muscleDelta)} kg de músculo. Seguí cuidando tus sesiones."
            }

            else -> {
                MascotMood.HAPPY to "Nivel ${snapshot.progress.level} · $completedCount/${enabledTasks.size} tareas listas y ${totalUsageMin}m de uso hoy. Conectá tu API key de Mistral para análisis IA."
            }
        }

        return AiCoachInsight(message = text, mood = mood)
    }

    private suspend fun callMistral(
        apiKey: String,
        modelId: String,
        mascotName: String,
        history: List<CoachChatMessage>,
        userMessage: String,
        snapshot: CoachTelemetrySnapshot
    ): MistralResult = withContext(Dispatchers.IO) {
        try {
            val url = URL(ENDPOINT)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }

            val systemPrompt = buildString {
                appendLine("Sos $mascotName, la mascota y coach personal dentro de la app Android 'Live NOW'.")
                appendLine("Hablás en español rioplatense/latam natural, conciso, honesto y con onda (sin humo ni frases cliché largas).")
                appendLine("Tu objetivo es ayudar al usuario a bajar el uso impulsivo del celular, cumplir sus tareas diarias y mejorar su composición corporal (peso y masa muscular).")
                appendLine("Siempre empezá tu respuesta con UNA etiqueta de ánimo: [PROUD], [HAPPY], [CHEERING], [STRICT] o [THINKING].")
                appendLine("Datos actuales del usuario:")
                append(buildTelemetryContext(snapshot))
            }

            val messagesJson = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                history.forEach { msg ->
                    put(
                        JSONObject()
                            .put("role", if (msg.isUser) "user" else "assistant")
                            .put("content", msg.text)
                    )
                }
                put(JSONObject().put("role", "user").put("content", userMessage))
            }

            val body = JSONObject()
                .put("model", modelId)
                .put("messages", messagesJson)
                .put("temperature", 0.7)
                .put("max_tokens", 240)

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            conn.disconnect()

            if (code !in 200..299) {
                val errDetail = runCatching {
                    JSONObject(rawResponse).optString("message")
                        .ifBlank { JSONObject(rawResponse).optJSONObject("error")?.optString("message").orEmpty() }
                }.getOrDefault("")
                val friendly = when (code) {
                    401 -> "API key de Mistral inválida (401). Revisala en Seguridad y acceso."
                    404 -> "Modelo '$modelId' no encontrado en Mistral (404). Probá otro ID en Ajustes."
                    429 -> "Límite de requests alcanzado en Mistral (429). Reintentá en unos segundos."
                    else -> "Error Mistral ($code): ${errDetail.ifBlank { rawResponse.take(120) }}"
                }
                return@withContext MistralResult.Error(friendly)
            }

            val json = JSONObject(rawResponse)
            val content = json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()

            val (mood, cleaned) = parseMoodPrefix(content)
            MistralResult.Success(
                AiCoachInsight(
                    timestampMillis = System.currentTimeMillis(),
                    message = cleaned,
                    mood = mood
                )
            )
        } catch (e: Exception) {
            MistralResult.Error("Sin conexión con Mistral: ${e.localizedMessage ?: "verificá internet"}")
        }
    }

    private fun buildTelemetryContext(snapshot: CoachTelemetrySnapshot): String {
        val enabledTasks = snapshot.tasks.filter { it.isEnabled }
        val doneTasks = enabledTasks.filter { it.isCompletedToday }.map { it.title }
        val pendingTasks = enabledTasks.filterNot { it.isCompletedToday }.map { it.title }

        val appsSummary = snapshot.lockedApps.filter { it.isEnabled }.joinToString("; ") { app ->
            val usedMin = app.usedTodaySeconds / 60L
            "${app.appName}: ${usedMin}m/${app.dailyLimitMinutes}m hoy (sesión ${app.sessionLimitMinutes}m)"
        }.ifBlank { "Ninguna app protegida aún" }

        val latest = snapshot.recentWeights.firstOrNull()
        val prev = snapshot.recentWeights.getOrNull(1)
        val oldest = snapshot.recentWeights.lastOrNull()

        val bodySummary = if (latest != null) {
            val weightDelta = if (oldest != null && oldest.id != latest.id) {
                String.format(Locale.US, "%+.1f kg", latest.weightKg - oldest.weightKg)
            } else "primer registro"
            val muscleDelta = if (oldest != null && oldest.id != latest.id) {
                String.format(Locale.US, "%+.1f kg", latest.muscleMassKg - oldest.muscleMassKg)
            } else "n/a"
            val lastDiff = if (prev != null) {
                String.format(Locale.US, "%+.1f kg vs anterior", latest.weightKg - prev.weightKg)
            } else ""
            "Último pesaje (${latest.dateKey}): ${latest.weightKg} kg ($weightDelta, $lastDiff), " +
                "Masa muscular: ${latest.muscleMassKg} kg (${latest.musclePercent}%, cambio $muscleDelta), " +
                "Grasa: ${latest.bodyFatPercent}%, Agua: ${latest.waterPercent}%, IMC: ${latest.bmi}, " +
                "Meta: ${snapshot.profile.targetWeightKg?.let { "${it} kg" } ?: "no definida"}."
        } else {
            "Sin registros de balanza todavía."
        }

        return buildString {
            appendLine("- Nivel ${snapshot.progress.level} (${snapshot.progress.xp} XP), racha ${snapshot.progress.currentStreakDays} días, aperturas resistidas: ${snapshot.progress.totalResistedOpens}")
            appendLine("- Pesaje de hoy: ${if (snapshot.weighedInToday) "SÍ completado" else "PENDIENTE"}")
            appendLine("- Tareas completadas hoy (${doneTasks.size}/${enabledTasks.size}): ${doneTasks.joinToString(", ").ifBlank { "ninguna" }}")
            appendLine("- Tareas pendientes: ${pendingTasks.joinToString(", ").ifBlank { "ninguna" }}")
            appendLine("- Uso de apps hoy: $appsSummary")
            appendLine("- Cuerpo y músculo: $bodySummary")
        }
    }

    internal fun parseMoodPrefix(raw: String): Pair<MascotMood, String> {
        val regex = Regex("^\\[(PROUD|HAPPY|CHEERING|STRICT|THINKING|SLEEPY)]\\s*", RegexOption.IGNORE_CASE)
        val match = regex.find(raw)
        if (match != null) {
            val tag = match.groupValues[1].uppercase(Locale.US)
            val mood = runCatching { MascotMood.valueOf(tag) }.getOrDefault(MascotMood.HAPPY)
            val cleaned = raw.removePrefix(match.value).trim()
            return mood to cleaned
        }
        return MascotMood.HAPPY to raw.trim()
    }
}
