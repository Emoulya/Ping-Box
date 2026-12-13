package com.pingbox.app.ui.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pingbox.app.domain.model.SourceApp
import com.pingbox.app.domain.repository.SettingsRepository
import com.pingbox.app.domain.repository.SourceAppRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SourceFilterTab(val label: String) {
    ALL("Semua"),
    ALLOWED("Diizinkan"),
    DISABLED("Nonaktif")
}

data class SourcesUiState(
    val query: String = "",
    val selectedTab: SourceFilterTab = SourceFilterTab.ALL,
    val showSystemApps: Boolean = false,
    val apps: List<SourceApp> = emptyList(),
    val allowedCount: Int = 0,
    val isSyncing: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SourcesViewModel @Inject constructor(
    private val sourceAppRepository: SourceAppRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val queryState = MutableStateFlow("")
    private val selectedTabState = MutableStateFlow(SourceFilterTab.ALL)
    private val syncingState = MutableStateFlow(false)

    private val allowedPackagesFlow = sourceAppRepository.observeAllowedPackages()

    private val showSystemFlow = settingsRepository.userSettings.map { it.showSystemApps }

    private val appsFlow = combine(showSystemFlow, queryState) { showSystem, query ->
        showSystem to query
    }.flatMapLatest { (showSystem, query) ->
        sourceAppRepository.observeSourceApps(showSystemApps = showSystem, query = query)
    }

    val uiState: StateFlow<SourcesUiState> = combine(
        combine(queryState, selectedTabState, showSystemFlow) { query, tab, showSystem ->
            Triple(query, tab, showSystem)
        },
        appsFlow,
        allowedPackagesFlow,
        syncingState
    ) { (query, tab, showSystem), apps, allowedPackages, syncing ->
        val filtered = when (tab) {
            SourceFilterTab.ALL -> apps
            SourceFilterTab.ALLOWED -> apps.filter { it.isAllowed }
            SourceFilterTab.DISABLED -> apps.filter { !it.isAllowed }
        }
        SourcesUiState(
            query = query,
            selectedTab = tab,
            showSystemApps = showSystem,
            apps = filtered,
            allowedCount = allowedPackages.size,
            isSyncing = syncing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SourcesUiState()
    )

    init {
        refreshInstalledApps()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            syncingState.value = true
            runCatching { sourceAppRepository.syncInstalledApps() }
            syncingState.value = false
        }
    }

    fun onQueryChange(query: String) {
        queryState.value = query
    }

    fun onSelectTab(tab: SourceFilterTab) {
        selectedTabState.value = tab
    }

    fun onToggleShowSystemApps(show: Boolean) {
        viewModelScope.launch {
            settingsRepository.setShowSystemApps(show)
        }
    }

    fun onToggleAppAllowed(app: SourceApp, allowed: Boolean) {
        viewModelScope.launch {
            sourceAppRepository.setAppAllowed(
                packageName = app.packageName,
                appName = app.appName,
                isSystemApp = app.isSystemApp,
                allowed = allowed
            )
        }
    }

    fun onDisableAllAllowed() {
        viewModelScope.launch {
            val allAllowedPackages = sourceAppRepository.observeAllowedPackages().first().toList()
            if (allAllowedPackages.isEmpty()) return@launch
            sourceAppRepository.setAllAllowed(allAllowedPackages, allowed = false)
        }
    }
}
