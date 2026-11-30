package com.voxrelay.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voxrelay.app.data.local.ActivityEntity
import com.voxrelay.app.data.repository.ActivityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ActivityFilter(val label: String) {
    ALL("All"),
    VOICE("Voice"),
    MANUAL("Manual"),
    ERRORS("Errors")
}

data class ActivityUiState(
    val items: List<ActivityEntity> = emptyList(),
    val selectedFilter: ActivityFilter = ActivityFilter.ALL
)

@HiltViewModel
class ActivityViewModel @Inject constructor(
    private val activityRepository: ActivityRepository
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(ActivityFilter.ALL)

    val uiState: StateFlow<ActivityUiState> = combine(
        activityRepository.observeAll(),
        _selectedFilter
    ) { allItems, filter ->
        val filtered = when (filter) {
            ActivityFilter.ALL -> allItems
            ActivityFilter.VOICE -> allItems.filter { it.source == "VOICE" }
            ActivityFilter.MANUAL -> allItems.filter { it.source == "MANUAL" }
            ActivityFilter.ERRORS -> allItems.filter { it.result != "ACKNOWLEDGED" }
        }
        ActivityUiState(items = filtered, selectedFilter = filter)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ActivityUiState()
    )

    fun setFilter(filter: ActivityFilter) {
        _selectedFilter.value = filter
    }

    fun clearAll() {
        viewModelScope.launch {
            activityRepository.clearAll()
        }
    }

    suspend fun exportCsv(): String {
        return activityRepository.exportToCsv()
    }
}
