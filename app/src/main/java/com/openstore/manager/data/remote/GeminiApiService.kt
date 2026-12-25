package com.openstore.manager.data.remote

import com.openstore.manager.domain.model.DebloatRisk
import com.openstore.manager.domain.model.DebloatVerdict
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

@Serializable
data class GeminiInteractionRequest(
    val model: String,
    val input: String,
    @SerialName("system_instruction") val systemInstruction: String? = null,
    val store: Boolean = false
)

@Serializable
data class GeminiInteractionResponse(
    val id: String = "",
    val status: String = "",
    val steps: List<GeminiStepDto> = emptyList(),
    val errors: List<GeminiErrorDto> = emptyList()
)

@Serializable
data class GeminiStepDto(
    val type: String = "",
    val content: List<GeminiContentDto> = emptyList()
)

@Serializable
data class GeminiContentDto(
    val type: String = "",
    val text: String? = null
)

@Serializable
data class GeminiErrorDto(
    val message: String? = null,
    val code: String? = null
)

@Serializable
internal data class AiDebloatPayload(
    val risk: String = "CAUTION",
    val summary: String = "",
    val recommendation: String = "",
    val dependencies: List<String> = emptyList()
)

/**
 * Modern Gemini Interactions API (v1) client.
 * Endpoint: POST https://generativelanguage.googleapis.com/v1/interactions
 */
interface GeminiApiService {
    @POST("v1/interactions")
    suspend fun createInteraction(
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiInteractionRequest
    ): Response<GeminiInteractionResponse>
}

object GeminiResponseParser {
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun extractOutputText(response: GeminiInteractionResponse): String {
        val outputSteps = response.steps.filter { it.type == "model_output" }
        val textParts = outputSteps.flatMap { step ->
            step.content.filter { it.type == "text" && !it.text.isNullOrBlank() }.mapNotNull { it.text }
        }
        return textParts.joinToString("\n").trim()
    }

    fun parseDebloatVerdict(packageName: String, rawText: String): DebloatVerdict {
        val jsonBlock = extractJsonObject(rawText)
        val parsed = jsonBlock?.let {
            runCatching { lenientJson.decodeFromString<AiDebloatPayload>(it) }.getOrNull()
        }

        if (parsed == null) {
            return DebloatVerdict(
                packageName = packageName,
                risk = DebloatRisk.CAUTION,
                summary = rawText.take(280).ifBlank { "Unable to parse structured AI verdict." },
                recommendation = "Verify dependencies manually before disabling for user 0."
            )
        }

        val risk = when (parsed.risk.uppercase().replace("-", "_").replace(" ", "_")) {
            "SAFE_TO_REPLACE" -> DebloatRisk.SAFE_TO_REPLACE
            "SAFE_TO_DISABLE" -> DebloatRisk.SAFE_TO_DISABLE
            "CRITICAL_BOOTLOOP_RISK", "CRITICAL", "BOOTLOOP_RISK" -> DebloatRisk.CRITICAL_BOOTLOOP_RISK
            else -> DebloatRisk.CAUTION
        }

        return DebloatVerdict(
            packageName = packageName,
            risk = risk,
            summary = parsed.summary.ifBlank { "No summary returned." },
            recommendation = parsed.recommendation.ifBlank { "Review carefully before changing package state." },
            dependencies = parsed.dependencies
        )
    }

    private fun extractJsonObject(raw: String): String? {
        val cleaned = raw
            .replace(Regex("^```(?:json)?\\s*", RegexOption.MULTILINE), "")
            .replace(Regex("```\\s*$", RegexOption.MULTILINE), "")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return cleaned.substring(start, end + 1)
    }
}

class GeminiAdvisorRepository(private val api: GeminiApiService) {

    companion object {
        private const val SYSTEM_PROMPT = """
You are an Android OEM debloat & system stability safety advisor inside OpenStore Manager.
Given an Android package name and optional device manufacturer/Android version, assess the risk of disabling or uninstalling it for --user 0.
Respond ONLY with a single raw JSON object (no markdown fences) matching this exact schema:
{
  "risk": "SAFE_TO_REPLACE" | "SAFE_TO_DISABLE" | "CAUTION" | "CRITICAL_BOOTLOOP_RISK",
  "summary": "Concise 1-2 sentence technical explanation of what the package does.",
  "recommendation": "Actionable safe advice (e.g., install a FOSS replacement first, disable only, or never remove).",
  "dependencies": ["optional.related.package"]
}
Be conservative: if a package is tied to telephony, SystemUI, framework, authentication, or OEM core boot services, classify it as CRITICAL_BOOTLOOP_RISK.
"""
    }

    suspend fun analyzePackage(
        apiKey: String,
        modelId: String,
        packageName: String,
        manufacturer: String,
        androidVersion: String
    ): Result<DebloatVerdict> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Configure your Gemini API key in Settings first."))
        }

        val prompt = buildString {
            append("Package: ").append(packageName).append('\n')
            if (manufacturer.isNotBlank()) append("Manufacturer: ").append(manufacturer).append('\n')
            if (androidVersion.isNotBlank()) append("Android Version: ").append(androidVersion)
        }

        try {
            val response = api.createInteraction(
                apiKey = cleanKey,
                request = GeminiInteractionRequest(
                    model = modelId,
                    systemInstruction = SYSTEM_PROMPT.trim(),
                    input = prompt,
                    store = false
                )
            )
            if (!response.isSuccessful) {
                return@withContext when (response.code()) {
                    401, 403 -> Result.failure(IllegalStateException("Gemini API key invalid or unauthorized (HTTP ${response.code()})."))
                    429 -> Result.failure(IllegalStateException("Gemini API rate limit or quota exceeded (HTTP 429)."))
                    else -> Result.failure(IllegalStateException("Gemini API request failed (HTTP ${response.code()})."))
                }
            }
            val body = response.body()
                ?: return@withContext Result.failure(IllegalStateException("Empty Gemini API response."))
            if (body.errors.isNotEmpty()) {
                val err = body.errors.first().message ?: "Gemini interaction fault"
                return@withContext Result.failure(IllegalStateException(err))
            }

            val outputText = GeminiResponseParser.extractOutputText(body)
            val verdict = GeminiResponseParser.parseDebloatVerdict(packageName, outputText)
            Result.success(verdict)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Network error contacting Gemini API: ${t.message ?: "Offline"}"))
        }
    }
}
