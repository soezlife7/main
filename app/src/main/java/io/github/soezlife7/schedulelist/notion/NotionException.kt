package io.github.soezlife7.schedulelist.notion

/** 메시지에는 토큰이나 일정 내용을 넣지 않는다. */
class NotionException(val kind: Kind, message: String) : Exception(message) {
    enum class Kind {
        /** 토큰이 틀렸거나 취소됨 */
        UNAUTHORIZED,

        /** 연결에 읽기, 수정, 추가 권한 중 하나가 없음 */
        FORBIDDEN,

        /** 데이터베이스나 항목이 없거나 연결에 공유되지 않음 */
        NOT_FOUND,

        /** 속성 이름이나 상태 이름이 바뀌어 노션이 거절함 */
        INVALID,

        /** 요청이 많거나 노션이 일시적으로 응답하지 않음 */
        TEMPORARY,
    }

    /** 나중에 같은 요청을 다시 보내면 성공할 수 있는지 */
    val retryable: Boolean get() = kind == Kind.TEMPORARY
}
