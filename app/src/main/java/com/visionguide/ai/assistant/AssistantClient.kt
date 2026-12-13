package com.visionguide.ai.assistant

import com.visionguide.ai.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object AssistantClient {
    val isConfigured: Boolean get() = BuildConfig.ASSISTANT_BASE_URL.isNotBlank()

    suspend fun describeScene(sceneContext: String): String = withContext(Dispatchers.IO) {
        val baseUrl = BuildConfig.ASSISTANT_BASE_URL.trimEnd('/')
        if (baseUrl.isBlank()) {
            throw IllegalStateException("Cloud assistant is not configured. Local detection and speech still work.")
        }
        val connection = URL("$baseUrl/v1/describe").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 5_000
            connection.readTimeout = 20_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(JSONObject().put("scene_context", sceneContext).toString())
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = runCatching { JSONObject(body).optString("detail") }.getOrDefault("")
                throw IOException(detail.ifBlank { "Assistant backend returned HTTP $code." })
            }
            JSONObject(body).optString("text").takeIf { it.isNotBlank() }
                ?: throw IOException("The assistant returned an empty response.")
        } finally {
            connection.disconnect()
        }
    }
}
