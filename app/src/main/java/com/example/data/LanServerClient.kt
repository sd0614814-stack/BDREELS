package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class LanHealthResult(
    val reachable: Boolean,
    val statusCode: Int?,
    val message: String
)

/**
 * Tests connectivity to a user's optional self-hosted D:\ drive LAN server
 * (the Android app cannot directly create a server on a Windows PC's D: drive).
 */
class LanServerClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    suspend fun pingHealth(rawUrl: String): LanHealthResult = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return@withContext LanHealthResult(false, null, "Enter your PC's LAN URL (e.g. http://192.168.1.50:8080).")
        }
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return@withContext LanHealthResult(false, null, "URL must start with http:// or https://")
        }

        val healthUrl = "$trimmed/health"
        try {
            val request = Request.Builder().url(healthUrl).get().build()
            httpClient.newCall(request).execute().use { response ->
                val bodyPreview = response.body?.string()?.take(120).orEmpty()
                if (response.isSuccessful) {
                    LanHealthResult(
                        reachable = true,
                        statusCode = response.code,
                        message = if (bodyPreview.isNotBlank()) "Connected (${response.code}): $bodyPreview" else "Connected (${response.code}) — PC server is online."
                    )
                } else {
                    LanHealthResult(false, response.code, "Server replied HTTP ${response.code} at $healthUrl")
                }
            }
        } catch (e: Exception) {
            LanHealthResult(
                reachable = false,
                statusCode = null,
                message = "Could not reach $healthUrl (${e.localizedMessage ?: "Connection failed"}). Make sure your PC and phone share Wi-Fi."
            )
        }
    }

    companion object {
        fun companionServerSnippet(quotaGb: Int = DEFAULT_SERVER_QUOTA_GB): String = """
            // Save as D:\bd6shorts_server\server.js and run: node server.js
            const http = require("http");
            const fs = require("fs");
            const path = require("path");
            const ROOT = "D:\\bd6shorts_server\\data";
            const MAX_TOTAL_BYTES = $quotaGb * 1024 * 1024 * 1024;
            const MAX_FILE_BYTES = 100 * 1024 * 1024; // 100 MB
            fs.mkdirSync(ROOT, { recursive: true });
            http.createServer((req, res) => {
              if (req.url === "/health") {
                res.writeHead(200, { "Content-Type": "application/json" });
                res.end(JSON.stringify({ ok: true, drive: "D:", quotaGb: $quotaGb }));
                return;
              }
              res.writeHead(404);
              res.end("bd6shorts LAN node ready");
            }).listen(8080, "0.0.0.0", () => console.log("bd6shorts D: node on :8080"));
        """.trimIndent()
    }
}
