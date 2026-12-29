package com.azzz.spw.listenbrainz

import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * ListenBrainz HTTP 客户端。使用兼容范围更广的 [HttpURLConnection]，不依赖 `java.net.http.HttpClient`，
 * 也不引入第三方 JSON 或网络库。
 */
class ListenBrainzClient {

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
            val connection = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 15_000
                useCaches = false
                setRequestProperty("Authorization", "Token $token")
                setRequestProperty("Accept", "application/json")
            }

            try {
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    val payload = body.toByteArray(StandardCharsets.UTF_8)
                    connection.outputStream.use { stream ->
                        stream.write(payload)
                    }
                }

                val success = connection.responseCode in 200..299
                val responseStream = if (success) connection.inputStream else connection.errorStream
                responseStream?.use { it.readBytes() }
                success
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            println("[ListenBrainz] 请求失败: ${e.message}")
            false
        }
    }

    fun close() = Unit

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
