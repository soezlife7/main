package io.github.soezlife7.schedulelist.notion

import io.github.soezlife7.schedulelist.schedule.NewSchedule
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** 앱이 쓰는 노션 속성 이름. 노션에서 이름을 바꾸면 여기도 바꿔야 한다. */
object Props {
    const val TITLE = "할 일"
    const val DONE = "완료"
    const val STATUS = "상태"
    const val DATE = "일정"
    const val PRIORITY = "우선순위"
    const val PROJECT = "사업"
    const val STEP = "단계"
    const val MEMO = "메모"
    const val ASSIGNEE = "담당"

    /** 이 이름과 유형을 모두 가진 데이터베이스만 일정 데이터베이스로 본다. */
    val REQUIRED = mapOf(TITLE to "title", DONE to "checkbox", STATUS to "status", DATE to "date")
}

data class ScheduleSource(val id: String, val title: String)

/** 모든 함수는 네트워크를 기다리므로 메인 스레드에서 부르지 않는다. */
class NotionClient(
    private val token: String,
    private val transport: HttpTransport,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
) {
    /** 연결에 공유된 것 중 일정 데이터베이스의 모양을 갖춘 것을 찾는다. */
    fun findScheduleSources(): List<ScheduleSource> {
        val found = pages("POST", "search") {
            putJsonObject("filter") {
                put("property", "object")
                put("value", "data_source")
            }
        }
        return found.filter(::looksLikeSchedule).map {
            ScheduleSource(it.string("id")!!, richText(it["title"]).ifBlank { "(제목 없음)" })
        }
    }

    /** 체크도 안 되고 상태도 완료가 아닌 일정 전체. 노션의 "남은 할 일" 보기와 같은 조건이다. */
    fun openItems(sourceId: String): List<ScheduleItem> =
        pages("POST", "data_sources/$sourceId/query") {
            putJsonObject("filter") {
                putJsonArray("and") {
                    addJsonObject {
                        put("property", Props.DONE)
                        putJsonObject("checkbox") { put("equals", false) }
                    }
                    addJsonObject {
                        put("property", Props.STATUS)
                        putJsonObject("status") { put("does_not_equal", ScheduleStatus.DONE.label) }
                    }
                }
            }
            putJsonArray("sorts") {
                addJsonObject {
                    put("property", Props.DATE)
                    put("direction", "ascending")
                }
            }
        }.map(::toItem)

    /** 완료 체크와 상태를 한 요청으로 함께 바꾼다. 하나만 바뀌는 일이 없다. */
    fun setStatus(pageId: String, status: ScheduleStatus) {
        request("PATCH", "pages/$pageId", buildJsonObject {
            putJsonObject("properties") {
                putJsonObject(Props.DONE) { put("checkbox", status == ScheduleStatus.DONE) }
                putStatus(status)
            }
        })
    }

    /** null이면 우선순위를 비운다. */
    fun setPriority(pageId: String, priority: String?) {
        request("PATCH", "pages/$pageId", buildJsonObject {
            putJsonObject("properties") { putPriority(priority) }
        })
    }

    fun add(sourceId: String, new: NewSchedule): ScheduleItem {
        require(new.isValid) { "할 일 이름이나 날짜가 올바르지 않습니다." }
        val created = request("POST", "pages", buildJsonObject {
            putJsonObject("parent") {
                put("type", "data_source_id")
                put("data_source_id", sourceId)
            }
            putJsonObject("properties") {
                putJsonObject(Props.TITLE) {
                    putJsonArray("title") {
                        addJsonObject { putJsonObject("text") { put("content", new.title.trim()) } }
                    }
                }
                putJsonObject(Props.DONE) { put("checkbox", false) }
                putStatus(ScheduleStatus.TODO)
                if (new.start != null) {
                    putJsonObject(Props.DATE) {
                        putJsonObject("date") {
                            put("start", new.start.toString())
                            if (new.end != null && new.end != new.start) put("end", new.end.toString())
                        }
                    }
                }
                if (new.priority != null) putPriority(new.priority)
            }
        }, retryServerErrors = false)
        return toItem(created)
    }

    private fun JsonObjectBuilder.putStatus(status: ScheduleStatus) {
        putJsonObject(Props.STATUS) { putJsonObject("status") { put("name", status.label) } }
    }

    private fun JsonObjectBuilder.putPriority(priority: String?) {
        putJsonObject(Props.PRIORITY) {
            if (priority == null) put("select", JsonNull) else putJsonObject("select") { put("name", priority) }
        }
    }

    private fun looksLikeSchedule(source: JsonObject): Boolean {
        val properties = source["properties"] as? JsonObject ?: return false
        return Props.REQUIRED.all { (name, type) ->
            (properties[name] as? JsonObject)?.string("type") == type
        }
    }

    /** next_cursor를 끝까지 따라가 모든 결과를 모은다. */
    private fun pages(
        method: String,
        path: String,
        body: JsonObjectBuilder.() -> Unit,
    ): List<JsonObject> {
        val all = mutableListOf<JsonObject>()
        var cursor: String? = null
        do {
            val response = request(method, path, buildJsonObject {
                body()
                put("page_size", PAGE_SIZE)
                cursor?.let { put("start_cursor", it) }
            })
            (response["results"] as? JsonArray)?.filterIsInstance<JsonObject>()?.let(all::addAll)
            val more = (response["has_more"] as? JsonPrimitive)?.booleanOrNull == true
            cursor = if (more) response.string("next_cursor") else null
        } while (cursor != null)
        return all
    }

    /**
     * 429는 노션이 처리하지 않은 요청이라 언제나 다시 보낸다.
     * 5xx는 이미 처리됐을 수 있어, 두 번 보내면 중복이 생기는 추가 요청에서는 다시 보내지 않는다.
     */
    private fun request(
        method: String,
        path: String,
        body: JsonObject?,
        retryServerErrors: Boolean = true,
    ): JsonObject {
        var attempt = 0
        while (true) {
            val response = transport.send(method, "$BASE_URL/$path", headers(), body?.toString())
            if (response.code in 200..299) return parse(response.body)
            val retry = response.code == 429 || (retryServerErrors && response.code >= 500)
            if (!retry || attempt >= MAX_RETRIES) throw error(response)
            attempt++
            sleep((response.retryAfterSeconds ?: attempt.toLong()).coerceIn(1, MAX_WAIT_SECONDS) * 1000)
        }
    }

    private fun headers() = mapOf(
        "Authorization" to "Bearer $token",
        "Notion-Version" to API_VERSION,
        "Content-Type" to "application/json",
    )

    private fun parse(text: String): JsonObject = try {
        Json.parseToJsonElement(text) as? JsonObject
    } catch (_: SerializationException) {
        null
    } ?: throw NotionException(NotionException.Kind.TEMPORARY, "노션 응답을 읽지 못했습니다.")

    private fun error(response: HttpResponse): NotionException {
        val (kind, message) = when (response.code) {
            401 -> NotionException.Kind.UNAUTHORIZED to "노션 토큰이 올바르지 않습니다."
            403 -> NotionException.Kind.FORBIDDEN to "노션 연결에 필요한 권한이 없습니다."
            404 -> NotionException.Kind.NOT_FOUND to "노션에서 찾을 수 없습니다. 연결에 공유했는지 확인해 주세요."
            408, 409, 429, in 500..599 ->
                NotionException.Kind.TEMPORARY to "노션이 잠시 응답하지 않습니다."
            else -> NotionException.Kind.INVALID to "노션이 요청을 거절했습니다. 속성 이름이 바뀌었는지 확인해 주세요."
        }
        return NotionException(kind, message)
    }

    private fun toItem(page: JsonObject): ScheduleItem {
        val properties = page["properties"] as? JsonObject ?: JsonObject(emptyMap())
        fun value(name: String, type: String): JsonElement? =
            (properties[name] as? JsonObject)?.get(type)?.takeUnless { it is JsonNull }

        val date = value(Props.DATE, "date") as? JsonObject
        return ScheduleItem(
            id = page.string("id") ?: throw NotionException(
                NotionException.Kind.TEMPORARY, "노션 응답을 읽지 못했습니다.",
            ),
            title = richText(value(Props.TITLE, "title")).ifBlank { "(제목 없음)" },
            start = date?.string("start")?.let(::toLocalDate),
            end = date?.string("end")?.let(::toLocalDate),
            status = if ((value(Props.DONE, "checkbox") as? JsonPrimitive)?.booleanOrNull == true) {
                ScheduleStatus.DONE
            } else {
                ScheduleStatus.fromLabel((value(Props.STATUS, "status") as? JsonObject)?.string("name"))
            },
            priority = (value(Props.PRIORITY, "select") as? JsonObject)?.string("name"),
            memo = richText(value(Props.MEMO, "rich_text")),
            project = (value(Props.PROJECT, "formula") as? JsonObject)?.string("string"),
            step = (value(Props.STEP, "select") as? JsonObject)?.string("name"),
            assignee = richText(value(Props.ASSIGNEE, "rich_text")).ifBlank { null },
        )
    }

    /** 날짜만 있으면 그대로, 시간이 있으면 휴대폰 시간대의 날짜로 바꾼다. */
    private fun toLocalDate(text: String): LocalDate = when {
        text.length == 10 -> LocalDate.parse(text)
        else -> runCatching { OffsetDateTime.parse(text).atZoneSameInstant(zone).toLocalDate() }
            .getOrElse { LocalDateTime.parse(text).toLocalDate() }
    }

    private fun richText(value: JsonElement?): String =
        (value as? JsonArray).orEmpty().joinToString("") { (it as? JsonObject)?.string("plain_text").orEmpty() }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    companion object {
        private const val BASE_URL = "https://api.notion.com/v1"

        /**
         * 2026-12-01부터는 조회 결과에 제목만 기본으로 들어온다.
         * 올릴 때는 filter_properties를 함께 보내야 한다.
         */
        const val API_VERSION = "2026-03-11"
        private const val PAGE_SIZE = 100
        private const val MAX_RETRIES = 2
        private const val MAX_WAIT_SECONDS = 10L
    }
}
