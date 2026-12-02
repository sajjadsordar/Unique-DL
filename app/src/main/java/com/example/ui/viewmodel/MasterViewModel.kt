package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ApiToolCatalog
import com.example.data.model.ApiToolId
import com.example.data.model.RecentRunItem
import com.example.data.model.ToolCategory
import com.example.data.model.ToolExecutionState
import com.example.data.network.MasterApiRepository
import com.example.data.prefs.AppPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MasterUiState(
    val searchQuery: String = "",
    val selectedCategory: ToolCategory? = null,
    val toolStates: Map<ApiToolId, ToolExecutionState> = emptyMap(),
    val toolInputs: Map<ApiToolId, String> = emptyMap(),
    val toolExtraParams: Map<ApiToolId, String> = emptyMap(),
    val recentRuns: List<RecentRunItem> = emptyList(),
    val showDeveloperDialog: Boolean = false,
    val totalExecutions: Int = 0
)

class MasterViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = AppPreferences(application.applicationContext)
    private val repository = MasterApiRepository()

    val isDarkMode: StateFlow<Boolean> = preferences.isDarkMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _uiState = MutableStateFlow(MasterUiState())
    val uiState: StateFlow<MasterUiState> = _uiState.asStateFlow()

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectCategory(category: ToolCategory?) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun updateToolInput(toolId: ApiToolId, input: String) {
        _uiState.update { state ->
            state.copy(toolInputs = state.toolInputs + (toolId to input))
        }
    }

    fun updateToolExtraParam(toolId: ApiToolId, extra: String) {
        _uiState.update { state ->
            state.copy(toolExtraParams = state.toolExtraParams + (toolId to extra))
        }
    }

    fun clearToolResult(toolId: ApiToolId) {
        _uiState.update { state ->
            state.copy(toolStates = state.toolStates + (toolId to ToolExecutionState.Idle))
        }
    }

    fun executeTool(toolId: ApiToolId, customInput: String? = null) {
        val spec = ApiToolCatalog.getSpec(toolId)
        val input = (customInput ?: _uiState.value.toolInputs[toolId]).orEmpty().trim()
        val extraParam = _uiState.value.toolExtraParams[toolId] ?: spec.defaultExtraParam

        if (input.isBlank()) {
            _uiState.update { state ->
                state.copy(
                    toolStates = state.toolStates + (
                        toolId to ToolExecutionState.Error("Please enter a valid ${spec.inputLabel.lowercase()}.")
                    )
                )
            }
            return
        }

        _uiState.update { state ->
            state.copy(
                toolInputs = state.toolInputs + (toolId to input),
                toolStates = state.toolStates + (toolId to ToolExecutionState.Loading)
            )
        }

        viewModelScope.launch {
            val result = repository.executeTool(toolId, input, extraParam)
            result.fold(
                onSuccess = { response ->
                    val newCount = _uiState.value.totalExecutions + 1
                    val recent = RecentRunItem(
                        id = System.currentTimeMillis(),
                        toolId = toolId,
                        inputPreview = input.take(48),
                        statusLabel = response.badgeStatus ?: "OK",
                        isSuccess = response.httpStatus in 200..299
                    )
                    _uiState.update { state ->
                        state.copy(
                            toolStates = state.toolStates + (toolId to ToolExecutionState.Success(response)),
                            recentRuns = (listOf(recent) + state.recentRuns).take(12),
                            totalExecutions = newCount
                        )
                    }
                },
                onFailure = { err ->
                    val recent = RecentRunItem(
                        id = System.currentTimeMillis(),
                        toolId = toolId,
                        inputPreview = input.take(48),
                        statusLabel = "Error",
                        isSuccess = false
                    )
                    _uiState.update { state ->
                        state.copy(
                            toolStates = state.toolStates + (
                                toolId to ToolExecutionState.Error(
                                    message = err.localizedMessage ?: "Request failed. Please try again."
                                )
                            ),
                            recentRuns = (listOf(recent) + state.recentRuns).take(12)
                        )
                    }
                }
            )
        }
    }

    fun openDeveloperDialog() {
        _uiState.update { it.copy(showDeveloperDialog = true) }
    }

    fun closeDeveloperDialog() {
        _uiState.update { it.copy(showDeveloperDialog = false) }
    }

    fun toggleDarkMode() {
        val next = !isDarkMode.value
        viewModelScope.launch {
            preferences.setDarkMode(next)
        }
    }
}
