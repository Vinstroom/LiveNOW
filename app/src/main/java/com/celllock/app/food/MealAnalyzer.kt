package com.celllock.app.food

import com.celllock.app.ai.MistralModels
import com.celllock.app.domain.model.AiCoachConfig
import com.celllock.app.domain.model.MealDraft
import com.celllock.app.domain.model.MealItem
import com.celllock.app.domain.model.MealType
import com.celllock.app.domain.model.Micronutrient
import com.celllock.app.domain.model.NutritionFacts
import com.celllock.app.domain.model.NutritionRules
import com.celllock.app.domain.model.NutritionTargets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/**
 * Turns "desayuné 3 huevos fritos, 2 tostadas…" into items with nutrition.
 * With a Mistral key Meek asks the model (any food, brands, home recipes); otherwise — or if
 * the request fails — the offline [FoodParser] table is used.
 */
object MealAnalyzer {
    private const val ENDPOINT = "https://api.mistral.ai/v1/chat/completions"

    suspend fun analyze(
        text: String,
        type: MealType,
        config: AiCoachConfig,
        targets: NutritionTargets,
        eatenToday: NutritionFacts
    ): MealDraft {
        val apiKey = config.mistralApiKey.trim()
        var aiError: String? = null
        if (apiKey.isNotBlank()) {
            val model = MistralModels.resolve(config.modelId)
            var result = runCatching { askMistral(apiKey, model, config.mascotName, text, type, targets, eatenToday) }
                .getOrElse { AiResult.Failed("sin conexión (${it.localizedMessage ?: "verificá internet"})") }
            // Wrong model ID in Ajustes → retry once with the default one.
            var retry = MistralModels.retryAfterInvalid(model)
            while (result is AiResult.InvalidModel && retry != null) {
                val next = retry
                result = runCatching { askMistral(apiKey, next, config.mascotName, text, type, targets, eatenToday) }
                    .getOrElse { AiResult.Failed("sin conexión (${it.localizedMessage ?: "verificá internet"})") }
                retry = MistralModels.retryAfterInvalid(next)
            }
            when (result) {
                is AiResult.Ok -> {
                    val ai = result.draft
                    if (ai.items.isNotEmpty()) {
                        return if (ai.comment.isBlank()) ai.copy(comment = NutritionRules.mealComment(type, ai.totals, targets)) else ai
                    }
                    aiError = "la IA no devolvió alimentos"
                }
                is AiResult.InvalidModel -> aiError = "modelo '${result.model}' inválido"
                is AiResult.Failed -> aiError = result.reason
            }
        }
        val items = FoodParser.parse(text)
        val totals = NutritionFacts.sum(items.map { it.facts })
        val unknown = items.filterNot { it.recognized }.map { it.name }
        val note = buildString {
            if (aiError != null) append("La IA de Mistral falló ($aiError), usé mi tabla offline. ")
            when {
                items.isEmpty() -> append("No entendí ningún alimento. Probá con algo como \"2 tostadas y un café con leche\".")
                unknown.isNotEmpty() && apiKey.isBlank() ->
                    append("No conozco: ${unknown.joinToString(", ")}. Cargá una API key de Mistral para que reconozca cualquier comida.")
                unknown.isNotEmpty() -> append("No conozco: ${unknown.joinToString(", ")}.")
            }
        }.trim()
        return MealDraft(
            items = items,
            comment = if (items.isEmpty()) "" else NutritionRules.mealComment(type, totals, targets),
            aiParsed = false,
            note = note
        )
    }

    private suspend fun askMistral(
        apiKey: String,
        modelId: String,
        mascotName: String,
        text: String,
        type: MealType,
        targets: NutritionTargets,
        eatenToday: NutritionFacts
    ): AiResult = withContext(Dispatchers.IO) {
        val mealTarget = targets.forMeal(type)
        val system = buildString {
            appendLine("Sos $mascotName, nutricionista y coach dentro de la app 'Live NOW'. Hablás en español rioplatense, directo y cálido.")
            appendLine("El usuario te cuenta qué comió. Extraé cada alimento con su cantidad y estimá sus valores nutricionales reales")
            appendLine("(porciones típicas de Argentina si no dice gramos; huevo ~50 g, tostada ~25 g, vaso 250 ml, cucharada de azúcar 12.5 g).")
            appendLine("Respondé SOLO con JSON válido, sin texto extra ni markdown, con este formato exacto:")
            appendLine("{\"items\":[{\"name\":\"Huevo frito\",\"quantity\":3,\"unit\":\"u.\",\"grams\":150,\"kcal\":294,\"protein_g\":20.4,\"carbs_g\":1.2,\"fat_g\":22.5,\"sugar_g\":0.6,\"fiber_g\":0}],\"comment\":\"...\"}")
            appendLine("Los valores numéricos son el TOTAL de ese ítem (no por 100 g). 'unit' puede ser u., g, ml, vaso, taza, cda, cdita, plato, porción.")
            appendLine("Además, en cada ítem agregá \"micros\": un objeto con los micronutrientes TOTALES de ese ítem (valores típicos de tablas como USDA o etiquetas argentinas), usando SOLO estas claves y unidades:")
            appendLine(Micronutrient.entries.joinToString(", ") { "${it.id} (${it.unit})" } + ".")
            appendLine("Incluí todas las que puedas estimar con razonable confianza y omití las que no sepas; no inventes. Ej: \"micros\":{\"sodium\":372,\"calcium\":84,\"vit_a\":240,\"b12\":1.3,\"sat_fat\":6.3}")
            appendLine("En 'comment' (máx 2 oraciones cortas, unas 40 palabras, sin cortar la frase) compará esta comida con lo que le corresponde según su perfil físico y lo que ya comió hoy: si le faltó proteína, si se pasó de azúcar o calorías, y un consejo concreto.")
            appendLine()
            appendLine("Perfil físico (balanza): ${targets.profileLabel}. Objetivo: ${targets.goal.label}.")
            appendLine("Metabolismo basal ${targets.bmr.roundToInt()} kcal${if (targets.bmrFromScale) " (medido por la balanza)" else ""}, gasto diario ~${targets.tdee.roundToInt()} kcal.")
            appendLine("Objetivo diario: ${targets.kcal.roundToInt()} kcal, proteína ${targets.protein.roundToInt()} g, carbohidratos ${targets.carbs.roundToInt()} g, grasas ${targets.fat.roundToInt()} g, azúcar < ${targets.sugarMax.roundToInt()} g, fibra ${targets.fiber.roundToInt()} g.")
            appendLine("Para el ${type.label.lowercase()} le corresponden ~${mealTarget.kcal.roundToInt()} kcal y ~${mealTarget.protein.roundToInt()} g de proteína.")
            appendLine("Ya comió hoy antes de esto: ${eatenToday.kcal.roundToInt()} kcal, ${eatenToday.protein.roundToInt()} g proteína, ${eatenToday.carbs.roundToInt()} g carbohidratos, ${eatenToday.fat.roundToInt()} g grasas, ${eatenToday.sugar.roundToInt()} g azúcar.")
        }
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", system))
            .put(JSONObject().put("role", "user").put("content", "${type.label}: $text"))
        val body = JSONObject()
            .put("model", modelId)
            .put("messages", messages)
            .put("temperature", 0.2)
            .put("max_tokens", 4000)

        val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = runCatching {
                    BufferedReader(InputStreamReader(conn.errorStream, Charsets.UTF_8)).use { it.readText() }
                }.getOrDefault("")
                return@withContext when {
                    MistralModels.isInvalidModelError(code, err) -> AiResult.InvalidModel(modelId)
                    code == 401 -> AiResult.Failed("API key inválida (401)")
                    code == 429 -> AiResult.Failed("límite de requests (429), probá en un rato")
                    else -> AiResult.Failed("error $code")
                }
            }
            val raw = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            val content = MistralModels.extractContent(
                JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
            )
            parseDraft(content)?.let { AiResult.Ok(it) } ?: AiResult.Failed("respuesta ilegible")
        } finally {
            conn.disconnect()
        }
    }

    sealed interface AiResult {
        data class Ok(val draft: MealDraft) : AiResult
        data class InvalidModel(val model: String) : AiResult
        data class Failed(val reason: String) : AiResult
    }

    internal fun parseMicros(json: JSONObject?): Map<String, Double> {
        if (json == null) return emptyMap()
        return Micronutrient.entries.mapNotNull { m ->
            json.optDouble(m.id).takeIf { !it.isNaN() && it >= 0.0 }?.let { m.id to it }
        }.toMap()
    }

    /** Lenient: takes the JSON between the first '{' and the last '}'. */
    internal fun parseDraft(content: String): MealDraft? {
        val start = content.indexOf('{')
        val end = content.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val json = runCatching { JSONObject(content.substring(start, end + 1)) }.getOrNull() ?: return null
        val array = json.optJSONArray("items") ?: return null
        val items = (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim().ifBlank { return@mapNotNull null }
            fun num(vararg keys: String): Double =
                keys.firstNotNullOfOrNull { k -> o.optDouble(k).takeUnless { it.isNaN() } }?.coerceAtLeast(0.0) ?: 0.0
            MealItem(
                name = name.replaceFirstChar { it.uppercase() },
                quantity = num("quantity", "qty").takeIf { it > 0 } ?: 1.0,
                unit = o.optString("unit").trim().let { if (it == "unidad" || it == "unidades") "u." else it },
                grams = num("grams", "g"),
                facts = NutritionFacts(
                    kcal = num("kcal", "calories"),
                    protein = num("protein_g", "protein"),
                    carbs = num("carbs_g", "carbs"),
                    fat = num("fat_g", "fat"),
                    sugar = num("sugar_g", "sugar"),
                    fiber = num("fiber_g", "fiber"),
                    micros = parseMicros(o.optJSONObject("micros"))
                ),
                recognized = true
            )
        }
        return MealDraft(
            items = items,
            comment = json.optString("comment").trim(),
            aiParsed = true
        )
    }
}
