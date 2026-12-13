package com.pingbox.app.ui.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pingbox.app.domain.model.ArchiveFilter
import com.pingbox.app.domain.model.DailySummary
import com.pingbox.app.domain.model.ListenerHealth
import com.pingbox.app.domain.model.NotificationRecord
import com.pingbox.app.domain.model.SearchResultsPage
import com.pingbox.app.domain.repository.NotificationRepository
import com.pingbox.app.domain.repository.SettingsRepository
import com.pingbox.app.service.ListenerHealthMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ArchiveUiState(
    val filter: ArchiveFilter = ArchiveFilter(),
    val dailySummaries: List<DailySummary> = emptyList(),
    val searchResults: List<NotificationRecord> = emptyList(),
    val hasMoreSearchResults: Boolean = false,
    val recordedApps: List<Pair<String, String>> = emptyList(),
    val health: ListenerHealth = ListenerHealth(),
    val showArchiveResetNotice: Boolean = false,
    val isLoading: Boolean = true
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class ArchiveViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val settingsRepository: SettingsRepository,
    val healthMonitor: ListenerHealthMonitor
) : ViewModel() {

    private val filterState = MutableStateFlow(ArchiveFilter())

    private val debouncedFilter = filterState.debounce { filter ->
        if (filter.query.isBlank()) 0L else 180L
    }

    private val summariesFlow = debouncedFilter.flatMapLatest { filter ->
        if (filter.hasActiveFilter) {
            flowOf(emptyList())
        } else {
            notificationRepository.observeDailySummaries(filter)
        }
    }

    private val searchResultsFlow = debouncedFilter.flatMapLatest { filter ->
        if (filter.hasActiveFilter) {
            notificationRepository.observeSearchResults(filter)
        } else {
            flowOf(SearchResultsPage())
        }
    }

    val uiState: StateFlow<ArchiveUiState> = combine(
        combine(filterState, summariesFlow, searchResultsFlow) { filter, summaries, searchPage ->
            Triple(filter, summaries, searchPage)
        },
        notificationRepository.observeRecordedApps(),
        healthMonitor.health,
        settingsRepository.archiveResetNotice
    ) { (filter, summaries, searchPage), apps, health, resetNotice ->
        ArchiveUiState(
            filter = filter,
            dailySummaries = summaries,
            searchResults = searchPage.records,
            hasMoreSearchResults = searchPage.hasMore,
            recordedApps = apps,
            health = health,
            showArchiveResetNotice = resetNotice,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ArchiveUiState(health = healthMonitor.health.value)
    )

    fun onQueryChange(query: String) {
        filterState.value = filterState.value.copy(query = query)
    }

    fun onTogglePinnedOnly() {
        val current = filterState.value
        filterState.value = current.copy(pinnedOnly = !current.pinnedOnly)
    }

    fun onTogglePackageFilter(packageName: String) {
        val current = filterState.value
        val updated = if (packageName in current.selectedPackages) {
            current.selectedPackages - packageName
        } else {
            current.selectedPackages + packageName
        }
        filterState.value = current.copy(selectedPackages = updated)
    }

    fun onSetDateRange(startEpochDay: Long?, endEpochDay: Long?) {
        filterState.value = filterState.value.copy(
            startEpochDay = startEpochDay,
            endEpochDay = endEpochDay
        )
    }

    fun onClearFilters() {
        filterState.value = ArchiveFilter()
    }

    fun onTogglePin(recordId: Long) {
        viewModelScope.launch {
            notificationRepository.togglePin(recordId)
        }
    }

    fun onDismissArchiveResetNotice() {
        viewModelScope.launch {
            settingsRepository.clearArchiveResetNotice()
        }
    }
}
