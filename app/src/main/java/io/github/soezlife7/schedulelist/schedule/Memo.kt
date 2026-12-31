package io.github.soezlife7.schedulelist.schedule

import java.time.LocalDate
import kotlinx.serialization.Serializable

/** 노션 "메모" 데이터베이스의 페이지 하나 */
@Serializable
data class Memo(
    val id: String,
    val title: String,
    @Serializable(with = LocalDateSerializer::class)
    val created: LocalDate,
    /** 노션에서 여는 주소. 예시 메모에는 없다. */
    val url: String? = null,
    /** 메모를 열 때 받아온다. 아직 받지 않았으면 null이다. */
    val body: String? = null,
)

/** 첫 줄은 제목, 나머지는 본문이 된다. */
data class NewMemo(val title: String, val body: String) {
    companion object {
        /** 적은 내용이 없으면 null */
        fun from(text: String): NewMemo? {
            val lines = text.trim().lines()
            val title = lines.first().trim().ifEmpty { return null }
            return NewMemo(title, lines.drop(1).joinToString("\n").trim('\n'))
        }
    }
}
