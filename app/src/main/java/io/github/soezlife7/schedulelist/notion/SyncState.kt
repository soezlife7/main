package io.github.soezlife7.schedulelist.notion

import io.github.soezlife7.schedulelist.schedule.LocalDateSerializer
import io.github.soezlife7.schedulelist.schedule.Memo
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleStatus
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** 앱에서 완료한 일정. 그날 안에는 체크를 풀어 [previous] 상태로 되돌릴 수 있다. */
@Serializable
data class Completed(
    val previous: ScheduleStatus,
    @Serializable(with = LocalDateSerializer::class)
    val on: LocalDate,
)

/** 휴대폰에 저장하는 마지막 노션 내용과 아직 보내지 못한 변경 */
@Serializable
data class SyncState(
    val items: List<ScheduleItem> = emptyList(),
    /** 아직 노션에 보내지 못한 상태. 화면에는 이미 반영해서 보여준다. */
    val pending: Map<String, ScheduleStatus> = emptyMap(),
    /** 아직 노션에 보내지 못한 우선순위. null은 비운다는 뜻이다. */
    val pendingPriority: Map<String, String?> = emptyMap(),
    val completed: Map<String, Completed> = emptyMap(),
    val memos: List<Memo> = emptyList(),
    /** 노션 "메모" 데이터베이스. 연결에 공유되지 않았거나 아직 찾지 못했으면 null이다. */
    val memoSourceId: String? = null,
    val syncedAt: Long? = null,
    val error: String? = null,
) {
    val visibleItems: List<ScheduleItem>
        get() = items.map { item ->
            item.copy(
                status = pending[item.id] ?: item.status,
                priority = if (item.id in pendingPriority) pendingPriority[item.id] else item.priority,
            )
        }

    /** 아직 노션에 보내지 못한 변경이 있는 일정 */
    val unsentIds: Set<String> get() = pending.keys + pendingPriority.keys
}

class SyncStateFile(private val file: File) {
    fun read(): SyncState = try {
        Json.decodeFromString(file.readText())
    } catch (_: IOException) {
        SyncState()
    } catch (_: SerializationException) {
        SyncState()
    }

    /** 쓰는 도중 앱이 꺼져도 이전 내용이 남도록 새 파일에 쓰고 바꿔치기한다. */
    fun write(state: SyncState) {
        val temporary = File(file.path + ".tmp")
        temporary.writeText(Json.encodeToString(state))
        if (!temporary.renameTo(file)) throw IOException("일정을 휴대폰에 저장하지 못했습니다.")
    }

    fun delete() {
        file.delete()
    }
}
