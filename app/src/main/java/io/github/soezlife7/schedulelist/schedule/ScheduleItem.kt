package io.github.soezlife7.schedulelist.schedule

import java.time.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

enum class ScheduleStatus(val label: String) {
    TODO("할 일"),
    IN_PROGRESS("진행 중"),
    WAITING("대기"),
    DONE("완료"),
    ;

    companion object {
        /** 노션에 모르는 상태가 생겨도 일정이 사라지지 않도록 할 일로 본다. */
        fun fromLabel(label: String?): ScheduleStatus = entries.find { it.label == label } ?: TODO
    }
}

object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

@Serializable
data class ScheduleItem(
    val id: String,
    val title: String,
    val status: ScheduleStatus = ScheduleStatus.TODO,
    @Serializable(with = LocalDateSerializer::class)
    val start: LocalDate? = null,
    /** 기간 일정의 마지막 날. 하루짜리 일정이면 null이다. */
    @Serializable(with = LocalDateSerializer::class)
    val end: LocalDate? = null,
    val priority: String? = null,
    val memo: String = "",
    /** 노션의 "사업" 수식 값. 화면에만 쓰고 앱에서 바꾸지 않는다. */
    val project: String? = null,
    /** 노션의 "단계" */
    val step: String? = null,
    /** 노션의 "담당" */
    val assignee: String? = null,
) {
    val isDone: Boolean get() = status == ScheduleStatus.DONE

    val lastDay: LocalDate? get() = end ?: start
}
