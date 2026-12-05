package com.villagenova.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.villagenova.app.data.model.RiskFlag
import com.villagenova.app.data.repository.AnalyticsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RiskReviewUiState(
    val flags: List<RiskFlag> = emptyList(),
    val riskFilter: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

class RiskReviewViewModel(
    private val analyticsRepository: AnalyticsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(RiskReviewUiState())
    val uiState: StateFlow<RiskReviewUiState> = _uiState.asStateFlow()

    fun loadFlags(risk: String? = _uiState.value.riskFilter) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, riskFilter = risk, errorMessage = null) }
            analyticsRepository.getRiskFlags(risk = risk, status = "OPEN").fold(
                onSuccess = { flags ->
                    _uiState.update { it.copy(flags = flags, isLoading = false) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = error.message ?: "Unable to load risk flags.")
                    }
                }
            )
        }
    }

    fun reviewFlag(id: String, note: String) = updateFlag(id, note, dismiss = false)

    fun dismissFlag(id: String, note: String) = updateFlag(id, note, dismiss = true)

    private fun updateFlag(id: String, note: String, dismiss: Boolean) {
        viewModelScope.launch {
            val result = if (dismiss) {
                analyticsRepository.dismissRiskFlag(id, note)
            } else {
                analyticsRepository.reviewRiskFlag(id, note)
            }
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(feedbackMessage = if (dismiss) "Flag dismissed." else "Flag marked reviewed.")
                    }
                    loadFlags()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(feedbackMessage = error.message ?: "Unable to update risk flag.")
                    }
                }
            )
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
