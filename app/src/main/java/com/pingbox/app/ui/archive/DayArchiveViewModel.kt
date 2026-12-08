package com.pingbox.app.ui.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pingbox.app.domain.model.ArchiveFilter
import com.pingbox.app.domain.model.NotificationRecord
import com.pingbox.app.domain.repository.NotificationRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DayArchiveUiState(
    val epochDay: Long,
    val records: List<NotificationRecord> = emptyList(),
    val isLoading: Boolean = true
)

@HiltViewModel(assistedFactory = DayArchiveViewModel.Factory::class)
class DayArchiveViewModel @AssistedInject constructor(
    @Assisted private val epochDay: Long,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(epochDay: Long): DayArchiveViewModel
    }

    val uiState: StateFlow<DayArchiveUiState> = notificationRepository
        .observeDayRecords(epochDay = epochDay, filter = ArchiveFilter())
        .map { records ->
            DayArchiveUiState(
                epochDay = epochDay,
                records = records,
                isLoading = false
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DayArchiveUiState(epochDay = epochDay)
        )

    fun onTogglePin(recordId: Long) {
        viewModelScope.launch {
            notificationRepository.togglePin(recordId)
        }
    }

    fun onDeleteDay(includePinned: Boolean, onDeletedAllEmpty: () -> Unit) {
        viewModelScope.launch {
            notificationRepository.deleteDay(epochDay = epochDay, includePinned = includePinned)
            if (includePinned) {
                onDeletedAllEmpty()
            }
        }
    }
}
