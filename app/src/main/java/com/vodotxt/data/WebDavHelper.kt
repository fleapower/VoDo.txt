package com.vodotxt.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

class WebDavHelper(
    private val serverUrl: String,
    private val username: String,
    private val appPassword: String
) {
    private val authHeader: String by lazy {
        val credentials = "$username:$appPassword"
        "Basic " + Base64.getEncoder().encodeToString(credentials.toByteArray(Charsets.UTF_8))
    }

    suspend fun readFile(fileName: String): String = withContext(Dispatchers.IO) {
        val fullUrl = normalizeUrl(serverUrl) + fileName
        Log.d("WebDavHelper", "Reading file from $fullUrl")
        val url = URL(fullUrl)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", authHeader)
            connectTimeout = 15000
            readTimeout = 15000
        }
        try {
            val code = connection.responseCode
            Log.d("WebDavHelper", "ReadFile response code: $code")
            if (code == 200) {
                connection.inputStream.use { stream ->
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
                }
            } else {
                ""
            }
        } catch (e: Exception) {
            Log.e("WebDavHelper", "ReadFile exception", e)
            ""
        } finally {
            connection.disconnect()
        }
    }

    suspend fun saveFile(fileName: String, content: String): Int = withContext(Dispatchers.IO) {
        val baseUrl = normalizeUrl(serverUrl)
        ensureDirectoryExists(baseUrl)

        val fullUrl = baseUrl + fileName
        Log.d("WebDavHelper", "Saving file to $fullUrl")

        var responseCode = -1
        var attempts = 0
        while (attempts < 3) {
            attempts++
            val url = URL(fullUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                setRequestProperty("Authorization", authHeader)
                setRequestProperty("Content-Type", "text/plain; charset=UTF-8")
                doOutput = true
                connectTimeout = 15000
                readTimeout = 15000
            }
            try {
                connection.outputStream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                responseCode = connection.responseCode
                Log.d("WebDavHelper", "SaveFile attempt $attempts response code: $responseCode")

                if (responseCode == 423) {
                    Log.w("WebDavHelper", "File $fileName is locked by Nextcloud (423). Waiting before retry...")
                    delay(500.milliseconds)
                } else {
                    break
                }
            } catch (e: Exception) {
                Log.e("WebDavHelper", "SaveFile exception on attempt $attempts", e)
                if (attempts >= 3) break
                delay(500.milliseconds)
            } finally {
                connection.disconnect()
            }
        }
        responseCode
    }

    suspend fun getFileETag(fileName: String): String = withContext(Dispatchers.IO) {
        val fullUrl = normalizeUrl(serverUrl) + fileName
        val url = URL(fullUrl)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            setRequestProperty("Authorization", authHeader)
            connectTimeout = 10000
            readTimeout = 10000
        }
        try {
            val code = connection.responseCode
            if (code == 200) {
                connection.getHeaderField("ETag")?.replace("\"", "") ?: connection.lastModified.toString()
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        } finally {
            connection.disconnect()
        }
    }

    suspend fun testConnection(): Boolean = withContext(Dispatchers.IO) {
        val fullUrl = normalizeUrl(serverUrl)
        Log.d("WebDavHelper", "Testing connection to $fullUrl")
        val url = URL(fullUrl)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "OPTIONS"
            setRequestProperty("Authorization", authHeader)
            connectTimeout = 10000
            readTimeout = 10000
        }
        try {
            val code = connection.responseCode
            Log.d("WebDavHelper", "Test connection response code: $code")
            code in 200..299 || code == 405
        } catch (e: Exception) {
            Log.e("WebDavHelper", "Test connection exception", e)
            false
        } finally {
            connection.disconnect()
        }
    }

    private fun ensureDirectoryExists(baseUrl: String) {
        try {
            val url = URL(baseUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "MKCOL"
                setRequestProperty("Authorization", authHeader)
                connectTimeout = 10000
                readTimeout = 10000
            }
            connection.responseCode
            connection.disconnect()
        } catch (_: Exception) {}
    }

    private fun normalizeUrl(url: String): String {
        var trimmed = url.trimEnd('/')
        if (trimmed.isNotBlank() && !trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed = if (trimmed.startsWith("http://", ignoreCase = true)) {
                trimmed.replaceFirst("http://", "https://", ignoreCase = true)
            } else {
                "https://$trimmed"
            }
        }
        return "$trimmed/"
    }
}
