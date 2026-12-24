package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.FbBatchResponse
import com.example.data.model.FbBatchResultItem
import com.example.data.model.FbErrorReason
import com.example.data.model.FbHealthResult
import com.example.data.model.FbInputValidator
import com.example.data.model.FbProfileResponse
import com.example.data.network.FbProfileApiClient
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.SecureCookieStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface FbLookupState {
    data object Idle : FbLookupState
    data object Loading : FbLookupState
    data class Success(val response: FbProfileResponse) : FbLookupState
    data class Error(val reason: FbErrorReason, val message: String) : FbLookupState
}

sealed interface FbBatchState {
    data object Idle : FbBatchState
    data object Loading : FbBatchState
    data class Success(val response: FbBatchResponse) : FbBatchState
    data class Error(val reason: FbErrorReason, val message: String) : FbBatchState
}

enum class FbViewerMode { SINGLE, BATCH }

data class FbProfileUiState(
    val mode: FbViewerMode = FbViewerMode.SINGLE,
    val singleUrlInput: String = "",
    val batchUrlsInput: String = "",
    val backendBaseUrl: String = "",
    val backendUrlError: String? = null,
    // Session cookie held in RAM; optionally encrypted on-device via Android Keystore when saved.
    val sessionCookieInput: String = "",
    val isCookieSavedOnDevice: Boolean = false,
    val maskedCookiePreview: String = "Guest mode (no cookie)",
    val showCookiePanel: Boolean = false,
    val showServerDialog: Boolean = false,
    val showDisclaimerDialog: Boolean = false,
    val isCheckingHealth: Boolean = false,
    val healthResult: FbHealthResult? = null,
    val singleState: FbLookupState = FbLookupState.Idle,
    val batchState: FbBatchState = FbBatchState.Idle,
    val selectedBatchDetail: FbBatchResultItem? = null,
    val fullscreenPhotoUrl: String? = null,
    val fullscreenPhotoLabel: String = "",
    val statusNotice: String? = null
)

class FbProfileViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = AppPreferences(application.applicationContext)
    private val secureCookieStore = SecureCookieStore(application.applicationContext)
    private val apiClient = FbProfileApiClient()

    private val _uiState = MutableStateFlow(FbProfileUiState())
    val uiState: StateFlow<FbProfileUiState> = _uiState.asStateFlow()

    init {
        val savedCookie = secureCookieStore.loadCookie()
        if (!savedCookie.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    sessionCookieInput = savedCookie,
                    isCookieSavedOnDevice = true,
                    maskedCookiePreview = "Saved (encrypted) • ${FbInputValidator.maskCookieForDisplay(savedCookie)}"
                )
            }
        }
        viewModelScope.launch {
            prefs.fbProfileBackendUrl.collect { savedUrl ->
                _uiState.update { it.copy(backendBaseUrl = savedUrl) }
            }
        }
    }

    fun setMode(mode: FbViewerMode) {
        _uiState.update { it.copy(mode = mode, statusNotice = null) }
    }

    fun updateSingleUrl(input: String) {
        _uiState.update { it.copy(singleUrlInput = input, statusNotice = null) }
    }

    fun updateBatchUrls(input: String) {
        _uiState.update { it.copy(batchUrlsInput = input, statusNotice = null) }
    }

    fun toggleCookiePanel() {
        _uiState.update { it.copy(showCookiePanel = !it.showCookiePanel) }
    }

    fun updateSessionCookie(rawCookie: String) {
        _uiState.update {
            it.copy(
                sessionCookieInput = rawCookie,
                maskedCookiePreview = if (it.isCookieSavedOnDevice && rawCookie.isNotBlank()) {
                    "Unsaved edit • ${FbInputValidator.maskCookieForDisplay(rawCookie)}"
                } else {
                    FbInputValidator.maskCookieForDisplay(rawCookie)
                }
            )
        }
    }

    fun saveCookieOnDevice() {
        val raw = _uiState.value.sessionCookieInput.trim()
        if (raw.isEmpty()) {
            clearSessionCookie()
            return
        }
        val saved = secureCookieStore.saveCookie(raw)
        if (saved) {
            _uiState.update {
                it.copy(
                    sessionCookieInput = raw,
                    isCookieSavedOnDevice = true,
                    maskedCookiePreview = "Saved (encrypted) • ${FbInputValidator.maskCookieForDisplay(raw)}",
                    statusNotice = "Cookie saved securely on this phone (encrypted). You won't need to enter it again."
                )
            }
        } else {
            _uiState.update {
                it.copy(statusNotice = "Could not encrypt cookie on this device. It will stay in memory for this session.")
            }
        }
    }

    fun clearSessionCookie() {
        secureCookieStore.clearCookie()
        _uiState.update {
            it.copy(
                sessionCookieInput = "",
                isCookieSavedOnDevice = false,
                maskedCookiePreview = "Guest mode (no cookie)",
                statusNotice = "Saved cookie cleared. Switched to Guest / Public mode."
            )
        }
    }

    fun openServerDialog() {
        _uiState.update { it.copy(showServerDialog = true, backendUrlError = null) }
    }

    fun closeServerDialog() {
        _uiState.update { it.copy(showServerDialog = false, backendUrlError = null) }
    }

    fun openDisclaimerDialog() {
        _uiState.update { it.copy(showDisclaimerDialog = true) }
    }

    fun closeDisclaimerDialog() {
        _uiState.update { it.copy(showDisclaimerDialog = false) }
    }

    fun saveBackendUrl(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            viewModelScope.launch {
                prefs.setFbProfileBackendUrl("")
                _uiState.update {
                    it.copy(
                        backendBaseUrl = "",
                        backendUrlError = null,
                        healthResult = null,
                        showServerDialog = false,
                        statusNotice = "Backend URL cleared. Using Guest Public Preview fallback."
                    )
                }
            }
            return
        }
        val normalized = FbInputValidator.normalizeHttpsBackendUrl(trimmed)
        if (normalized == null) {
            _uiState.update {
                it.copy(backendUrlError = "Must be a valid HTTPS URL (e.g. https://your-api.example.com).")
            }
            return
        }
        viewModelScope.launch {
            prefs.setFbProfileBackendUrl(normalized)
            _uiState.update {
                it.copy(
                    backendBaseUrl = normalized,
                    backendUrlError = null,
                    showServerDialog = false,
                    statusNotice = "HTTPS backend URL saved."
                )
            }
            checkServerHealth(normalized)
        }
    }

    fun checkServerHealth(overrideUrl: String? = null) {
        val target = (overrideUrl ?: _uiState.value.backendBaseUrl).trim()
        if (target.isEmpty()) {
            _uiState.update {
                it.copy(
                    healthResult = FbHealthResult(
                        isHealthy = false,
                        message = "No backend URL configured (Guest preview available)"
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingHealth = true) }
            val result = apiClient.checkHealth(target)
            _uiState.update { it.copy(isCheckingHealth = false, healthResult = result) }
        }
    }

    fun clearCache() {
        apiClient.clearCache()
        _uiState.update { it.copy(statusNotice = "30-minute in-memory cache cleared.") }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    fun fetchSingleProfile(forceRefresh: Boolean = false) {
        val state = _uiState.value
        val rawUrl = state.singleUrlInput.trim()
        val normalized = FbInputValidator.normalizeProfileUrl(rawUrl)
        if (normalized == null) {
            _uiState.update {
                it.copy(
                    singleState = FbLookupState.Error(
                        reason = FbErrorReason.INVALID_URL,
                        message = FbErrorReason.INVALID_URL.userMessage
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    singleUrlInput = normalized,
                    singleState = FbLookupState.Loading,
                    statusNotice = null
                )
            }

            val response = if (state.backendBaseUrl.isNotBlank()) {
                apiClient.fetchProfile(
                    rawUrl = normalized,
                    backendBaseUrl = state.backendBaseUrl,
                    optionalCookie = state.sessionCookieInput.takeIf { it.isNotBlank() },
                    forceRefresh = forceRefresh
                )
            } else {
                apiClient.fetchPublicOpenGraphFallback(
                    rawUrl = normalized,
                    optionalCookie = state.sessionCookieInput.takeIf { it.isNotBlank() }
                )
            }

            if (response.success && response.data != null) {
                _uiState.update {
                    it.copy(
                        singleState = FbLookupState.Success(response),
                        statusNotice = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        singleState = FbLookupState.Error(
                            reason = response.errorReason ?: FbErrorReason.FETCH_FAILED,
                            message = response.errorMessage ?: FbErrorReason.FETCH_FAILED.userMessage
                        )
                    )
                }
            }
        }
    }

    fun fetchDirectPublicPreview() {
        val state = _uiState.value
        val rawUrl = state.singleUrlInput.trim()
        val normalized = FbInputValidator.normalizeProfileUrl(rawUrl)
        if (normalized == null) {
            _uiState.update {
                it.copy(
                    singleState = FbLookupState.Error(
                        reason = FbErrorReason.INVALID_URL,
                        message = FbErrorReason.INVALID_URL.userMessage
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    singleUrlInput = normalized,
                    singleState = FbLookupState.Loading,
                    statusNotice = null
                )
            }
            val response = apiClient.fetchPublicOpenGraphFallback(
                rawUrl = normalized,
                optionalCookie = state.sessionCookieInput.takeIf { it.isNotBlank() }
            )
            if (response.success && response.data != null) {
                _uiState.update { it.copy(singleState = FbLookupState.Success(response)) }
            } else {
                _uiState.update {
                    it.copy(
                        singleState = FbLookupState.Error(
                            reason = response.errorReason ?: FbErrorReason.FETCH_FAILED,
                            message = response.errorMessage ?: FbErrorReason.FETCH_FAILED.userMessage
                        )
                    )
                }
            }
        }
    }

    fun fetchBatchProfiles() {
        val state = _uiState.value
        val lines = state.batchUrlsInput
            .split('\n', ',', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        if (lines.isEmpty()) {
            _uiState.update {
                it.copy(
                    batchState = FbBatchState.Error(
                        FbErrorReason.INVALID_URL,
                        "Paste up to 20 Facebook profile links (one per line)."
                    )
                )
            }
            return
        }

        if (state.backendBaseUrl.isBlank()) {
            _uiState.update {
                it.copy(
                    batchState = FbBatchState.Error(
                        FbErrorReason.BACKEND_UNCONFIGURED,
                        "Batch extraction (up to 20 URLs) requires your deployed HTTPS FastAPI backend URL. Tap Server Settings to configure it."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(batchState = FbBatchState.Loading, selectedBatchDetail = null) }
            val result = apiClient.fetchBatch(
                rawUrls = lines.take(20),
                backendBaseUrl = state.backendBaseUrl,
                optionalCookie = state.sessionCookieInput.takeIf { it.isNotBlank() }
            )
            if (result.success) {
                _uiState.update {
                    it.copy(
                        batchState = FbBatchState.Success(result),
                        statusNotice = if (lines.size > 20) "Limit is 20 URLs per batch — processed first 20." else null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        batchState = FbBatchState.Error(
                            result.errorReason ?: FbErrorReason.FETCH_FAILED,
                            result.errorMessage ?: FbErrorReason.FETCH_FAILED.userMessage
                        )
                    )
                }
            }
        }
    }

    fun openBatchItemDetail(item: FbBatchResultItem) {
        _uiState.update { it.copy(selectedBatchDetail = item) }
    }

    fun closeBatchItemDetail() {
        _uiState.update { it.copy(selectedBatchDetail = null) }
    }

    fun openFullscreenPhoto(url: String, label: String) {
        if (!FbInputValidator.isSafeDisplayUrl(url)) return
        _uiState.update { it.copy(fullscreenPhotoUrl = url, fullscreenPhotoLabel = label) }
    }

    fun closeFullscreenPhoto() {
        _uiState.update { it.copy(fullscreenPhotoUrl = null, fullscreenPhotoLabel = "") }
    }

    override fun onCleared() {
        super.onCleared()
        // Explicitly clear in-memory cookie reference when ViewModel dies.
        _uiState.update { it.copy(sessionCookieInput = "") }
    }
}
