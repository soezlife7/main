package io.github.soezlife7.schedulelist.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.soezlife7.schedulelist.schedule.SampleScheduleRepository
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ScheduleViewModel : ViewModel() {
    private val repository: ScheduleRepository = SampleScheduleRepository()

    val items: StateFlow<List<ScheduleItem>> =
        repository.items.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setDone(id: String, done: Boolean) {
        viewModelScope.launch { repository.setDone(id, done) }
    }
}
