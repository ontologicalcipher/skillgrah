package com.example.core.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "SkillgrahAi"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiSkillRecommendation(
    val headline: String,
    val recommendedSkillIds: List<String>,
    val starterSteps: List<String>
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

/**
 * Gemini API integration backed exclusively by Firebase AI Logic + App Check.
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with split-timeout failover to
 * gemini-3.5-flash-lite (ThinkingLevel.MINIMAL) on transient errors only.
 */
class SkillgrahAiService {

    private val sharedSystemInstruction = content {
        text(
            "You are the SKILLGRAH Learning Guide. Help learners pick practical skills from the " +
                "SKILLGRAH catalogue and plan safe home or online study steps. " +
                "Never invent mentor ratings, reviews, background checks, or degree requirements. " +
                "Remember: anyone can apply to teach practical skills, and mentor approval is " +
                "granted separately for each exact subject and level by an administrator."
        )
    }

    private fun createGuideModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sharedSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryGuideModel by lazy {
        createGuideModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackGuideModel by lazy {
        createGuideModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val recommendationSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "One-line encouraging study plan headline"),
            "recommendedSkillIds" to Schema.array(
                items = Schema.string(),
                description = "Exact skill IDs selected from the provided SKILLGRAH catalogue"
            ),
            "starterSteps" to Schema.array(
                items = Schema.string(),
                description = "3 short practical steps the learner can take this week"
            )
        )
    )

    private fun createPlanModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sharedSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = recommendationSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryPlanModel by lazy {
        createPlanModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackPlanModel by lazy {
        createPlanModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(AI_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /** Streams a concise answer from Gemini for learning questions or study planning. */
    fun streamGuidance(prompt: String, catalogueSummary: String): Flow<AiUiState> = flow {
        emit(AiUiState.Loading)
        val composedPrompt = """
            SKILLGRAH Catalogue (use exact titles and levels when relevant):
            $catalogueSummary

            Learner or mentor question:
            ${prompt.trim()}
        """.trimIndent()
        try {
            val finalText = runWithFallback(primaryGuideModel, fallbackGuideModel) { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(composedPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(AiUiState.Streaming(accumulated.toString()))
                    }
                }
                accumulated.toString()
            }
            if (finalText.isNotBlank()) {
                emit(AiUiState.Success(finalText))
            } else {
                emit(AiUiState.Error("Gemini returned an empty response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Guidance streaming timed out after fallback", e)
            emit(AiUiState.Error("AI request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Guidance streaming failed", e)
            emit(AiUiState.Error(e.localizedMessage ?: "Gemini request failed."))
        }
    }

    /** Generates a structured JSON skill recommendation mapped directly against catalogue IDs. */
    suspend fun generateStructuredPlan(
        goal: String,
        catalogueEntries: List<String>
    ): Result<AiSkillRecommendation> {
        val prompt = """
            Pick up to 3 relevant skill IDs from this SKILLGRAH catalogue for the learner goal below.
            Return ONLY matching IDs from the list and 3 concise weekly starter steps.

            Catalogue:
            ${catalogueEntries.joinToString("\n")}

            Goal: ${goal.trim()}
        """.trimIndent()
        return try {
            val rawJson = runWithFallback(primaryPlanModel, fallbackPlanModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Model returned empty JSON."))
            }
            val json = JSONObject(rawJson)
            val headline = json.optString("headline", "Recommended SKILLGRAH path")
            val skillIdsArray = json.optJSONArray("recommendedSkillIds")
            val skillIds = if (skillIdsArray != null) {
                (0 until skillIdsArray.length()).mapNotNull { skillIdsArray.optString(it).takeIf(String::isNotBlank) }
            } else emptyList()
            val stepsArray = json.optJSONArray("starterSteps")
            val steps = if (stepsArray != null) {
                (0 until stepsArray.length()).mapNotNull { stepsArray.optString(it).takeIf(String::isNotBlank) }
            } else emptyList()
            Result.success(AiSkillRecommendation(headline, skillIds, steps))
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Structured plan timed out after fallback", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Structured plan generation failed", e)
            Result.failure(e)
        }
    }
}
