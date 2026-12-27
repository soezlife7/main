package io.github.soezlife7.schedulelist.notion

import java.net.HttpURLConnection
import java.net.URL

data class HttpResponse(val code: Int, val body: String, val retryAfterSeconds: Long? = null)

/** 테스트에서 가짜 응답으로 바꿔 끼울 수 있도록 네트워크를 분리한다. */
fun interface HttpTransport {
    /** 연결 자체가 실패하면 [java.io.IOException]을 던진다. */
    fun send(method: String, url: String, headers: Map<String, String>, body: String?): HttpResponse
}

/**
 * 안드로이드의 HttpURLConnection은 PATCH를 지원한다.
 * 데스크톱 JVM은 지원하지 않으므로 이 클래스는 단위 테스트에서 쓰지 않는다.
 */
class UrlConnectionTransport : HttpTransport {
    override fun send(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?,
    ): HttpResponse {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            // 토큰이 다른 주소로 따라가지 않도록 리디렉션을 따르지 않는다.
            connection.instanceFollowRedirects = false
            headers.forEach(connection::setRequestProperty)
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = connection.responseCode
            val stream = if (code < 400) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            return HttpResponse(code, text, connection.getHeaderField("Retry-After")?.toLongOrNull())
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 20_000
    }
}
