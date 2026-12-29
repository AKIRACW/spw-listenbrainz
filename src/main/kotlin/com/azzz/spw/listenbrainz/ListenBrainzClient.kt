package com.azzz.spw.listenbrainz

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse.BodyHandlers
import java.nio.charset.StandardCharsets
import java.time.Duration

/**
 * ListenBrainz HTTP 客户端。仅使用 JDK 自带的 [HttpClient]，不引入第三方 JSON 或网络库。
 */
class ListenBrainzClient {

    private val http: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    /** 校验当前 User Token 是否可用。 */
    fun validateToken(token: String): Boolean {
        return request("GET", "/1/validate-token", token, body = null)
    }

    /**
     * 提交一条或多条监听记录。
     *
     * @param listenType `playing_now`、`single` 或 `import`
     * @param payloadJson ListenBrainz `payload` 数组内的单个记录对象 JSON
     */
    fun submit(token: String, listenType: String, payloadJson: String): Boolean {
        val body = """{"listen_type":${json(listenType)},"payload":[$payloadJson]}"""
        return request("POST", "/1/submit-listens", token, body)
    }

    private fun request(
        method: String,
        path: String,
        token: String,
        body: String?
    ): Boolean {
        return try {
            val builder = HttpRequest.newBuilder(URI.create(BASE_URL + path))
                .header("Authorization", "Token $token")
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(15))

            val request = if (body == null) {
                builder.GET()
            } else {
                builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            }.build()

            val response = http.send(request, BodyHandlers.ofString(StandardCharsets.UTF_8))
            response.statusCode() in 200..299
        } catch (e: Exception) {
            println("[ListenBrainz] 请求失败: ${e.message}")
            false
        }
    }

    fun close() {
        http.close()
    }

    private fun json(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "")
            .replace("\t", "\\t")
        return "\"$escaped\""
    }

    companion object {
        private const val BASE_URL = "https://api.listenbrainz.org"
    }
}
