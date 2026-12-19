package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.AiSkillRecommendation
import com.example.core.firebase.AiUiState
import com.example.core.firebase.SkillgrahAiService
import com.example.domain.model.Skill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AiPlanUiState {
    data object Idle : AiPlanUiState
    data object Loading : AiPlanUiState
    data class Success(val plan: AiSkillRecommendation) : AiPlanUiState
    data class Error(val message: String) : AiPlanUiState
}

/**
 * Coordinates Gemini streaming guidance and structured JSON skill-path planning
 * via Firebase AI Logic (no API key or mock fallbacks).
 */
class SkillgrahAiViewModel(
    private val aiService: SkillgrahAiService
) : ViewModel() {

    private val _guidanceState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val guidanceState: StateFlow<AiUiState> = _guidanceState.asStateFlow()

    private val _planState = MutableStateFlow<AiPlanUiState>(AiPlanUiState.Idle)
    val planState: StateFlow<AiPlanUiState> = _planState.asStateFlow()

    private var streamJob: Job? = null

    fun askGuide(question: String, skills: List<Skill>) {
        if (question.isBlank()) {
            _guidanceState.value = AiUiState.Error("Enter a question about a skill or learning goal.")
            return
        }
        val summary = skills.joinToString("\n") { "- ${it.title} (${it.level}) [${it.id}]: ${it.summary}" }
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            aiService.streamGuidance(question, summary).collect { state ->
                _guidanceState.value = state
            }
        }
    }

    fun buildWeeklyPlan(goal: String, skills: List<Skill>) {
        if (goal.isBlank()) {
            _planState.value = AiPlanUiState.Error("Describe what you want to learn first.")
            return
        }
        val entries = skills.map { "${it.id} | ${it.title} (${it.level}) | ${it.formats.joinToString("/")}" }
        viewModelScope.launch {
            _planState.value = AiPlanUiState.Loading
            try {
                val result = aiService.generateStructuredPlan(goal, entries)
                _planState.value = result.fold(
                    onSuccess = { AiPlanUiState.Success(it) },
                    onFailure = { AiPlanUiState.Error(it.localizedMessage ?: "Failed to generate learning plan.") }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _planState.value = AiPlanUiState.Error(e.localizedMessage ?: "Failed to generate learning plan.")
            }
        }
    }

    fun clearResponses() {
        streamJob?.cancel()
        _guidanceState.value = AiUiState.Idle
        _planState.value = AiPlanUiState.Idle
    }

    class Factory(private val aiService: SkillgrahAiService) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SkillgrahAiViewModel(aiService) as T
    }
}
