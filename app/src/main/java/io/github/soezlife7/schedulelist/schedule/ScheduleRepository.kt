package io.github.soezlife7.schedulelist.schedule

import kotlinx.coroutines.flow.Flow

interface ScheduleRepository {
    val items: Flow<List<ScheduleItem>>

    suspend fun setDone(id: String, done: Boolean)
}
