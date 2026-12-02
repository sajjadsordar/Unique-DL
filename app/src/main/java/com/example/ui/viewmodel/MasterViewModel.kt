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
import com.example.data.network.TelegramReportClient
import com.example.data.prefs.AppPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface DisplayNameState {
    data object Loading : DisplayNameState
    data object Unset : DisplayNameState
    data class Saved(val name: String) : DisplayNameState
}

data class MasterUiState(
    val searchQuery: String = "",
    val selectedCategory: ToolCategory? = null,
    val toolStates: Map<ApiToolId, ToolExecutionState> = emptyMap(),
    val toolInputs: Map<ApiToolId, String> = emptyMap(),
    val toolExtraParams: Map<ApiToolId, String> = emptyMap(),
    val recentRuns: List<RecentRunItem> = emptyList(),
    val showDeveloperDialog: Boolean = false,
    val showEditNameDialog: Boolean = false,
    val showHistoryReportDialog: Boolean = false,
    val isSendingReport: Boolean = false,
    val reportStatusMessage: String? = null,
    val reportSucceeded: Boolean = false,
    val totalExecutions: Int = 0
)

class MasterViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = AppPreferences(application.applicationContext)
    private val repository = MasterApiRepository()
    private val telegramReportClient = TelegramReportClient()

    val isDarkMode: StateFlow<Boolean> = preferences.isDarkMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private val _displayNameState = MutableStateFlow<DisplayNameState>(DisplayNameState.Loading)
    val displayNameState: StateFlow<DisplayNameState> = _displayNameState.asStateFlow()

    private val _uiState = MutableStateFlow(MasterUiState())
    val uiState: StateFlow<MasterUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.userDisplayName.collect { saved ->
                _displayNameState.value = if (saved.isNullOrBlank()) {
                    DisplayNameState.Unset
                } else {
                    DisplayNameState.Saved(saved)
                }
            }
        }
    }

    fun saveUserDisplayName(name: String) {
        val cleaned = name.trim().take(28)
        if (cleaned.isEmpty()) return
        _displayNameState.value = DisplayNameState.Saved(cleaned)
        _uiState.update { it.copy(showEditNameDialog = false) }
        viewModelScope.launch {
            preferences.setUserDisplayName(cleaned)
        }
    }

    fun openEditNameDialog() {
        _uiState.update { it.copy(showEditNameDialog = true) }
    }

    fun closeEditNameDialog() {
        _uiState.update { it.copy(showEditNameDialog = false) }
    }

    fun openHistoryReportDialog() {
        _uiState.update {
            it.copy(
                showDeveloperDialog = false,
                showHistoryReportDialog = true,
                reportStatusMessage = null,
                reportSucceeded = false
            )
        }
    }

    fun closeHistoryReportDialog() {
        _uiState.update {
            it.copy(
                showHistoryReportDialog = false,
                reportStatusMessage = null,
                reportSucceeded = false
            )
        }
    }

    fun buildHistoryReportPreview(note: String): String {
        val userName = (_displayNameState.value as? DisplayNameState.Saved)?.name
        return telegramReportClient.buildPreviewText(
            userDisplayName = userName,
            recentRuns = _uiState.value.recentRuns,
            optionalNote = note
        )
    }

    fun sendConfirmedHistoryReport(note: String) {
        if (_uiState.value.isSendingReport) return
        val userName = (_displayNameState.value as? DisplayNameState.Saved)?.name
        val snapshot = _uiState.value.recentRuns

        _uiState.update {
            it.copy(
                isSendingReport = true,
                reportStatusMessage = null,
                reportSucceeded = false
            )
        }

        viewModelScope.launch {
            val result = telegramReportClient.sendHistoryReport(
                userDisplayName = userName,
                recentRuns = snapshot,
                optionalNote = note
            )
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSendingReport = false,
                            reportSucceeded = true,
                            reportStatusMessage = "History report sent to Telegram successfully."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSendingReport = false,
                            reportSucceeded = false,
                            reportStatusMessage = err.localizedMessage
                                ?: "Failed to send report. Check network and Telegram Secrets."
                        )
                    }
                }
            )
        }
    }

    fun clearHistory() {
        _uiState.update { it.copy(recentRuns = emptyList()) }
    }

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
