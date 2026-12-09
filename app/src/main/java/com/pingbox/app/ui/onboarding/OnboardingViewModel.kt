package com.pingbox.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pingbox.app.domain.model.ListenerHealth
import com.pingbox.app.domain.model.SourceApp
import com.pingbox.app.domain.repository.SettingsRepository
import com.pingbox.app.domain.repository.SourceAppRepository
import com.pingbox.app.service.ListenerHealthMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val stepIndex: Int = 0,
    val health: ListenerHealth = ListenerHealth(),
    val searchQuery: String = "",
    val apps: List<SourceApp> = emptyList(),
    val isCompleting: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val sourceAppRepository: SourceAppRepository,
    private val settingsRepository: SettingsRepository,
    val healthMonitor: ListenerHealthMonitor
) : ViewModel() {

    private val stepIndex = MutableStateFlow(0)
    private val searchQuery = MutableStateFlow("")
    private val isCompleting = MutableStateFlow(false)

    private val appsFlow = searchQuery.flatMapLatest { query ->
        sourceAppRepository.observeSourceApps(showSystemApps = false, query = query)
    }

    val uiState: StateFlow<OnboardingUiState> = combine(
        stepIndex,
        healthMonitor.health,
        searchQuery,
        appsFlow,
        isCompleting
    ) { step, health, query, apps, completing ->
        OnboardingUiState(
            stepIndex = step,
            health = health,
            searchQuery = query,
            apps = apps,
            isCompleting = completing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OnboardingUiState(health = healthMonitor.health.value)
    )

    init {
        viewModelScope.launch {
            sourceAppRepository.syncInstalledApps()
        }
    }

    fun onNextStep() {
        stepIndex.value = 1
    }

    fun onPreviousStep() {
        stepIndex.value = 0
    }

    fun onQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onToggleApp(app: SourceApp, allowed: Boolean) {
        viewModelScope.launch {
            sourceAppRepository.setAppAllowed(
                packageName = app.packageName,
                appName = app.appName,
                isSystemApp = app.isSystemApp,
                allowed = allowed
            )
        }
    }

    fun onCompleteOnboarding() {
        if (isCompleting.value) return
        isCompleting.value = true
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(true)
        }
    }
}
