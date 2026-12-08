package com.pingbox.app.ui.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pingbox.app.core.util.OtpExtractor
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

data class NotificationDetailUiState(
    val record: NotificationRecord? = null,
    val detectedOtp: String? = null,
    val isLoading: Boolean = true
)

@HiltViewModel(assistedFactory = NotificationDetailViewModel.Factory::class)
class NotificationDetailViewModel @AssistedInject constructor(
    @Assisted private val recordId: Long,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(recordId: Long): NotificationDetailViewModel
    }

    val uiState: StateFlow<NotificationDetailUiState> = notificationRepository
        .observeRecordDetail(recordId)
        .map { record ->
            NotificationDetailUiState(
                record = record,
                detectedOtp = record?.let { OtpExtractor.extract(it.title, it.body) },
                isLoading = false
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = NotificationDetailUiState()
        )

    fun onTogglePin() {
        viewModelScope.launch {
            notificationRepository.togglePin(recordId)
        }
    }

    fun onDeleteRecord(onDeleted: () -> Unit) {
        viewModelScope.launch {
            notificationRepository.deleteRecord(recordId)
            onDeleted()
        }
    }
}
