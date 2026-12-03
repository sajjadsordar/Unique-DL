package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ApiServerCatalog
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
    val selectedServers: Map<ApiToolId, String> = emptyMap(),
    val recentRuns: List<RecentRunItem> = emptyList(),
    val toolUsageCounts: Map<ApiToolId, Int> = emptyMap(),
    val showDeveloperDialog: Boolean = false,
    val expandAiSetupInDialog: Boolean = false,
    val showEditNameDialog: Boolean = false,
    val showHistoryReportDialog: Boolean = false,
    val isSendingReport: Boolean = false,
    val reportStatusMessage: String? = null,
    val reportSucceeded: Boolean = false,
    val totalExecutions: Int = 0,
    val aiChatCount: Int = 0,
    val lastActiveAtMillis: Long = 0L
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

    private val _activeSeconds = MutableStateFlow(0L)
    val activeSeconds: StateFlow<Long> = _activeSeconds.asStateFlow()

    private var unsavedActiveSeconds: Long = 0L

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
        viewModelScope.launch {
            preferences.activitySnapshot.collect { snapshot ->
                _activeSeconds.value = snapshot.totalActiveSeconds + unsavedActiveSeconds
                _uiState.update { state ->
                    state.copy(
                        recentRuns = snapshot.recentRuns,
                        toolUsageCounts = snapshot.toolUsageCounts,
                        totalExecutions = snapshot.totalExecutions,
                        aiChatCount = snapshot.aiChatCount,
                        lastActiveAtMillis = snapshot.lastActiveAtMillis
                    )
                }
            }
        }
        viewModelScope.launch {
            preferences.selectedServers.collect { servers ->
                _uiState.update { state ->
                    state.copy(selectedServers = servers)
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
        val state = _uiState.value
        return telegramReportClient.buildPreviewText(
            userDisplayName = userName,
            recentRuns = state.recentRuns,
            optionalNote = note,
            totalActiveSeconds = _activeSeconds.value,
            aiChatCount = state.aiChatCount
        )
    }

    fun sendConfirmedHistoryReport(note: String) {
        if (_uiState.value.isSendingReport) return
        val userName = (_displayNameState.value as? DisplayNameState.Saved)?.name
        val state = _uiState.value
        val activeSecondsSnapshot = _activeSeconds.value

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
                recentRuns = state.recentRuns,
                optionalNote = note,
                totalActiveSeconds = activeSecondsSnapshot,
                aiChatCount = state.aiChatCount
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

    fun onForegroundSecondTick() {
        unsavedActiveSeconds += 1L
        _activeSeconds.value += 1L
        if (unsavedActiveSeconds >= 15L) {
            flushActiveTime()
        }
    }

    fun flushActiveTime() {
        val delta = unsavedActiveSeconds
        if (delta <= 0L) return
        unsavedActiveSeconds = 0L
        viewModelScope.launch {
            preferences.addActiveSeconds(delta)
        }
    }

    fun recordAiChatInteraction() {
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                aiChatCount = it.aiChatCount + 1,
                lastActiveAtMillis = now
            )
        }
        viewModelScope.launch {
            preferences.recordAiChatMessage()
        }
    }

    fun clearHistory() {
        unsavedActiveSeconds = 0L
        _activeSeconds.value = 0L
        _uiState.update {
            it.copy(
                recentRuns = emptyList(),
                toolUsageCounts = emptyMap(),
                totalExecutions = 0,
                aiChatCount = 0,
                lastActiveAtMillis = 0L
            )
        }
        viewModelScope.launch {
            preferences.clearActivityHistory()
        }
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

    fun selectServer(toolId: ApiToolId, serverId: String) {
        _uiState.update { state ->
            state.copy(selectedServers = state.selectedServers + (toolId to serverId))
        }
        viewModelScope.launch {
            preferences.setSelectedServer(toolId, serverId)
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
        val selectedServerId = _uiState.value.selectedServers[toolId] ?: ApiServerCatalog.AUTO_SERVER_ID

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
            val result = repository.executeTool(toolId, input, extraParam, selectedServerId)
            result.fold(
                onSuccess = { response ->
                    val recent = RecentRunItem(
                        id = System.currentTimeMillis(),
                        toolId = toolId,
                        inputPreview = input.take(48),
                        statusLabel = response.badgeStatus ?: "OK",
                        isSuccess = response.httpStatus in 200..299
                    )
                    _uiState.update { state ->
                        val updatedCounts = state.toolUsageCounts.toMutableMap().apply {
                            this[toolId] = (this[toolId] ?: 0) + 1
                        }
                        state.copy(
                            toolStates = state.toolStates + (toolId to ToolExecutionState.Success(response)),
                            recentRuns = (listOf(recent) + state.recentRuns).take(25),
                            toolUsageCounts = updatedCounts,
                            totalExecutions = state.totalExecutions + 1,
                            lastActiveAtMillis = recent.id
                        )
                    }
                    preferences.recordToolRun(recent)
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
                        val updatedCounts = state.toolUsageCounts.toMutableMap().apply {
                            this[toolId] = (this[toolId] ?: 0) + 1
                        }
                        state.copy(
                            toolStates = state.toolStates + (
                                toolId to ToolExecutionState.Error(
                                    message = err.localizedMessage ?: "Request failed. Please try again."
                                )
                            ),
                            recentRuns = (listOf(recent) + state.recentRuns).take(25),
                            toolUsageCounts = updatedCounts,
                            totalExecutions = state.totalExecutions + 1,
                            lastActiveAtMillis = recent.id
                        )
                    }
                    preferences.recordToolRun(recent)
                }
            )
        }
    }

    fun openDeveloperDialog() {
        _uiState.update { it.copy(showDeveloperDialog = true, expandAiSetupInDialog = false) }
    }

    fun openAiSetupDialog() {
        _uiState.update { it.copy(showDeveloperDialog = true, expandAiSetupInDialog = true) }
    }

    fun closeDeveloperDialog() {
        _uiState.update { it.copy(showDeveloperDialog = false, expandAiSetupInDialog = false) }
    }

    fun toggleDarkMode() {
        val next = !isDarkMode.value
        viewModelScope.launch {
            preferences.setDarkMode(next)
        }
    }

    override fun onCleared() {
        flushActiveTime()
        super.onCleared()
    }
}
