package ua.rienquunreve.posylka.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.rienquunreve.posylka.AppContainer
import ua.rienquunreve.posylka.data.prefs.AppSettings
import ua.rienquunreve.posylka.data.prefs.SettingsRepository
import ua.rienquunreve.posylka.data.repo.ParcelsRepository
import ua.rienquunreve.posylka.domain.detect.CarrierDetector
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.domain.model.Parcel
import ua.rienquunreve.posylka.domain.model.ThemeMode

data class ClipboardSuggestion(
    val trackingNumber: String,
    val carrier: Carrier,
)

data class PosylkaUiState(
    val parcels: List<Parcel> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val isRefreshing: Boolean = false,
    val refreshingParcelIds: Set<Long> = emptySet(),
    val errorMessage: String? = null,
    val clipboardSuggestion: ClipboardSuggestion? = null,
) {
    val activeParcels: List<Parcel>
        get() = parcels.filterNot { it.archived }

    val archivedParcels: List<Parcel>
        get() = parcels.filter { it.archived }

    fun parcelById(id: Long): Parcel? = parcels.firstOrNull { it.id == id }

    fun isParcelRefreshing(id: Long): Boolean = isRefreshing &&
        (refreshingParcelIds.isEmpty() || id in refreshingParcelIds)
}

private data class RefreshMeta(
    val isRefreshingAll: Boolean,
    val refreshingIds: Set<Long>,
    val errorMessage: String?,
)

class PosylkaViewModel(
    private val parcelsRepository: ParcelsRepository,
    private val settingsRepository: SettingsRepository,
    private val onSyncScheduleChanged: ((enabled: Boolean, intervalMinutes: Int) -> Unit)? = null,
) : ViewModel() {

    private val _isRefreshingAll = MutableStateFlow(false)
    private val _refreshingIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _rawClipboardSuggestion = MutableStateFlow<ClipboardSuggestion?>(null)
    private val _dismissedClipboardNumbers = MutableStateFlow<Set<String>>(emptySet())

    private val allParcelsFlow: Flow<List<Parcel>> = combine(
        parcelsRepository.activeParcels,
        parcelsRepository.archivedParcels,
    ) { active, archived ->
        active + archived
    }

    private val refreshMetaFlow: Flow<RefreshMeta> = combine(
        _isRefreshingAll,
        _refreshingIds,
        _errorMessage,
    ) { refreshingAll, refreshingIds, errorMessage ->
        RefreshMeta(
            isRefreshingAll = refreshingAll,
            refreshingIds = refreshingIds,
            errorMessage = errorMessage,
        )
    }

    private val activeClipboardFlow: Flow<ClipboardSuggestion?> = combine(
        _rawClipboardSuggestion,
        _dismissedClipboardNumbers,
    ) { suggestion, dismissed ->
        suggestion?.takeUnless { it.trackingNumber in dismissed }
    }

    val uiState: StateFlow<PosylkaUiState> = combine(
        allParcelsFlow,
        settingsRepository.settings,
        refreshMetaFlow,
        activeClipboardFlow,
    ) { parcels, settings, refreshMeta, clipboardCandidate ->
        val existingNumbers = parcels.mapTo(HashSet(parcels.size)) { it.trackingNumber }
        val filteredClipboard = clipboardCandidate?.takeUnless { it.trackingNumber in existingNumbers }

        PosylkaUiState(
            parcels = parcels,
            settings = settings,
            isRefreshing = refreshMeta.isRefreshingAll || refreshMeta.refreshingIds.isNotEmpty(),
            refreshingParcelIds = refreshMeta.refreshingIds,
            errorMessage = refreshMeta.errorMessage,
            clipboardSuggestion = filteredClipboard,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PosylkaUiState(),
    )

    fun observeParcel(id: Long): Flow<Parcel?> = parcelsRepository.observeParcel(id)

    fun addParcel(
        trackingNumber: String,
        title: String = "",
        carrier: Carrier? = null,
        phone: String = "",
        onAdded: ((Long) -> Unit)? = null,
    ) {
        val normalized = CarrierDetector.normalize(trackingNumber)
        if (normalized.isEmpty()) return

        viewModelScope.launch {
            try {
                val existing = parcelsRepository.findByTrackingNumber(normalized)
                val parcelId = if (existing != null) {
                    if (existing.archived) {
                        parcelsRepository.setArchived(existing.id, archived = false)
                    }
                    val resolvedTitle = title.trim().ifBlank { existing.title }
                    val resolvedPhone = phone.trim().ifBlank { existing.phone }
                    val resolvedCarrier = carrier?.takeUnless { it == Carrier.UNKNOWN } ?: existing.carrier
                    parcelsRepository.updateDetails(
                        id = existing.id,
                        title = resolvedTitle,
                        phone = resolvedPhone,
                        carrier = resolvedCarrier,
                    )
                    existing.id
                } else {
                    parcelsRepository.addParcel(
                        trackingNumber = normalized,
                        title = title,
                        carrier = carrier,
                        phone = phone,
                    )
                }

                markClipboardHandled(normalized)
                onAdded?.invoke(parcelId)
                refreshParcelInternal(parcelId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.message?.takeIf(String::isNotBlank) ?: e::class.simpleName
            }
        }
    }

    fun updateParcelDetails(
        parcelId: Long,
        title: String,
        phone: String,
        carrier: Carrier,
    ) {
        viewModelScope.launch {
            try {
                parcelsRepository.updateDetails(
                    id = parcelId,
                    title = title,
                    phone = phone,
                    carrier = carrier,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.message?.takeIf(String::isNotBlank) ?: e::class.simpleName
            }
        }
    }

    fun refreshAll() {
        if (_isRefreshingAll.value) return
        viewModelScope.launch {
            _isRefreshingAll.value = true
            _errorMessage.value = null
            val startedAtMs = System.currentTimeMillis()
            try {
                parcelsRepository.refreshAllActive()
                val firstFailure = parcelsRepository.getActiveParcels()
                    .firstOrNull { parcel ->
                        !parcel.isDemo &&
                            parcel.lastUpdatedMs >= startedAtMs &&
                            isSurfaceableError(parcel.lastError)
                    }
                    ?.lastError
                if (firstFailure != null) {
                    _errorMessage.value = firstFailure
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.message?.takeIf(String::isNotBlank) ?: e::class.simpleName
            } finally {
                _isRefreshingAll.value = false
            }
        }
    }

    fun refreshOne(parcelId: Long) {
        if (parcelId in _refreshingIds.value) return
        viewModelScope.launch {
            refreshParcelInternal(parcelId)
        }
    }

    fun toggleArchive(parcelId: Long) {
        viewModelScope.launch {
            try {
                val existing = parcelsRepository.getParcel(parcelId) ?: return@launch
                parcelsRepository.setArchived(parcelId, archived = !existing.archived)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.message?.takeIf(String::isNotBlank) ?: e::class.simpleName
            }
        }
    }

    fun deleteParcel(parcelId: Long) {
        viewModelScope.launch {
            try {
                parcelsRepository.deleteParcel(parcelId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.message?.takeIf(String::isNotBlank) ?: e::class.simpleName
            }
        }
    }

    fun loadDemoParcels() {
        viewModelScope.launch {
            try {
                parcelsRepository.seedDemoParcels()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.message?.takeIf(String::isNotBlank) ?: e::class.simpleName
            }
        }
    }

    fun clearDemoParcels() {
        viewModelScope.launch {
            try {
                parcelsRepository.clearDemoParcels()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.message?.takeIf(String::isNotBlank) ?: e::class.simpleName
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun setDynamicColors(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDynamicColors(enabled)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setNotificationsEnabled(enabled)
            val updated = settingsRepository.current()
            onSyncScheduleChanged?.invoke(updated.notificationsEnabled, updated.syncIntervalMinutes)
        }
    }

    fun setSyncInterval(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.setSyncIntervalMinutes(minutes)
            val updated = settingsRepository.current()
            onSyncScheduleChanged?.invoke(updated.notificationsEnabled, updated.syncIntervalMinutes)
        }
    }

    fun setNovaPoshtaKey(apiKey: String) {
        viewModelScope.launch {
            settingsRepository.setNovaPoshtaApiKey(apiKey)
        }
    }

    fun setUkrposhtaToken(token: String) {
        viewModelScope.launch {
            settingsRepository.setUkrposhtaToken(token)
        }
    }

    fun setMeestToken(token: String) {
        viewModelScope.launch {
            settingsRepository.setMeestToken(token)
        }
    }

    fun updateClipboardSuggestion(rawClipboardText: String?) {
        if (rawClipboardText.isNullOrBlank()) {
            _rawClipboardSuggestion.value = null
            return
        }
        val extracted = CarrierDetector.extractFromText(rawClipboardText)
        _rawClipboardSuggestion.value = extracted?.let { (trackingNumber, carrier) ->
            ClipboardSuggestion(trackingNumber = trackingNumber, carrier = carrier)
        }
    }

    fun dismissClipboardSuggestion() {
        val current = _rawClipboardSuggestion.value ?: return
        markClipboardHandled(current.trackingNumber)
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private suspend fun refreshParcelInternal(parcelId: Long) {
        if (parcelId in _refreshingIds.value) return
        _refreshingIds.update { it + parcelId }
        _errorMessage.value = null
        try {
            val updated = parcelsRepository.refreshParcel(parcelId)
            if (updated != null && isSurfaceableError(updated.lastError)) {
                _errorMessage.value = updated.lastError
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _errorMessage.value = e.message?.takeIf(String::isNotBlank) ?: e::class.simpleName
        } finally {
            _refreshingIds.update { it - parcelId }
        }
    }

    private fun markClipboardHandled(trackingNumber: String) {
        _dismissedClipboardNumbers.update { it + trackingNumber }
        if (_rawClipboardSuggestion.value?.trackingNumber == trackingNumber) {
            _rawClipboardSuggestion.value = null
        }
    }

    private fun isSurfaceableError(error: String?): Boolean =
        !error.isNullOrBlank() &&
            error != ParcelsRepository.ERROR_TOKEN_REQUIRED &&
            error != ParcelsRepository.ERROR_UNKNOWN_CARRIER

    class Factory(
        private val container: AppContainer,
        private val onSyncScheduleChanged: ((enabled: Boolean, intervalMinutes: Int) -> Unit)? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(PosylkaViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return PosylkaViewModel(
                parcelsRepository = container.parcels,
                settingsRepository = container.settings,
                onSyncScheduleChanged = onSyncScheduleChanged,
            ) as T
        }
    }
}
