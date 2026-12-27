package io.github.soezlife7.schedulelist.settings

import kotlinx.coroutines.flow.StateFlow

/** toString에 토큰이 섞여 로그에 남지 않도록 일반 클래스로 둔다. */
class NotionConnection(val token: String, val sourceId: String, val sourceTitle: String)

interface ConnectionStore {
    val connection: StateFlow<NotionConnection?>
    fun save(connection: NotionConnection)
    fun clear()
}
