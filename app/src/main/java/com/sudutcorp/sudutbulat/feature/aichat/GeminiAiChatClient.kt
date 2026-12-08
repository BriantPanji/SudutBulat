package com.sudutcorp.sudutbulat.feature.aichat

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val LOG_TAG = "SudutBulatAI"
private const val PRIMARY_MODEL = "gemini-3.5-flash"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val MAX_TOOL_ROUNDS = 4
private const val MAX_HISTORY_TURNS = 6
private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 35_000

/**
 * Gemini Developer API (Google AI Studio) client implementing Structured RAG via Function Calling.
 * Uses Android's built-in [HttpURLConnection] + `kotlinx-serialization-json` (zero extra deps).
 */
class GeminiAiChatClient(
    private val apiKey: String,
    private val snapshotProvider: BusinessSnapshotProvider,
    private val analyticsEngine: AiAnalyticsEngine = AiAnalyticsEngine()
) : AiChatAssistantClient {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun generateReply(
        prompt: String,
        history: List<AiChatMessageUi>
    ): AiAssistantReply {
        if (apiKey.isBlank()) {
            throw IllegalStateException("GEMINI_API_KEY belum dikonfigurasi di local.properties.")
        }

        val contents = mutableListOf<JsonObject>()
        history.takeLast(MAX_HISTORY_TURNS).forEach { msg ->
            val role = if (msg.sender == AiMessageSender.USER) "user" else "model"
            contents += buildJsonObject {
                put("role", role)
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", msg.content) })
                })
            }
        }
        contents += buildJsonObject {
            put("role", "user")
            put("parts", buildJsonArray {
                add(buildJsonObject { put("text", prompt) })
            })
        }

        var latestEvidence: AiEvidenceCardUi? = null
        var snapshotCache: AiBusinessSnapshot? = null

        repeat(MAX_TOOL_ROUNDS) {
            val responseJson = callGenerateContentWithFallback(contents)
            val candidate = responseJson["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                ?: throw IllegalStateException("Respons AI kosong. Silakan coba lagi.")
            val modelContent = candidate["content"]?.jsonObject
                ?: throw IllegalStateException("Konten respons AI tidak tersedia.")
            val parts = modelContent["parts"]?.jsonArray.orEmpty()

            val functionCalls = parts.mapNotNull { it.jsonObject["functionCall"]?.jsonObject }
            if (functionCalls.isEmpty()) {
                val text = parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                    .joinToString("\n")
                    .trim()
                    .ifBlank { "Maaf, saya belum dapat menyusun analisis untuk pertanyaan tersebut." }

                val evidence = latestEvidence ?: AiEvidenceCardUi(
                    periodLabel = "Tanpa Query Data",
                    outletScope = "Umum",
                    confidence = AiConfidenceLevel.LOW,
                    metrics = emptyList(),
                    note = "Respons ini tidak memanggil tool data Firestore secara langsung."
                )
                return AiAssistantReply(content = text, evidence = evidence)
            }

            // Record the model's functionCall turn
            contents += modelContent

            // Execute each requested tool deterministically in Kotlin
            val snapshot = snapshotCache ?: snapshotProvider.getSnapshot().also { snapshotCache = it }
            val responseParts = buildJsonArray {
                functionCalls.forEach { call ->
                    val name = call["name"]?.jsonPrimitive?.content.orEmpty()
                    val callId = call["id"]?.jsonPrimitive?.content
                    val args = call["args"]?.jsonObject ?: JsonObject(emptyMap())
                    logDebug("Executing tool=$name args=$args")
                    val result = analyticsEngine.executeTool(name, args, snapshot)
                    latestEvidence = result.evidence
                    add(buildJsonObject {
                        put("functionResponse", buildJsonObject {
                            if (!callId.isNullOrBlank()) put("id", callId)
                            put("name", name)
                            put("response", result.payload)
                        })
                    })
                }
            }
            contents += buildJsonObject {
                put("role", "user")
                put("parts", responseParts)
            }
        }

        throw IllegalStateException("Proses analisis melebihi batas langkah. Coba persempit pertanyaan Anda.")
    }

    private suspend fun callGenerateContentWithFallback(contents: List<JsonObject>): JsonObject {
        val requestBody = buildRequestBody(contents).toString()
        val primaryResult = executePost(PRIMARY_MODEL, requestBody)
        if (primaryResult.code in 200..299) {
            return json.parseToJsonElement(primaryResult.body).jsonObject
        }
        logError("Gemini $PRIMARY_MODEL failed HTTP ${primaryResult.code}: ${primaryResult.body}")
        if (primaryResult.code == 404 || primaryResult.code == 429 || primaryResult.code == 503) {
            logDebug("Retrying with fallback model $FALLBACK_MODEL")
            val fallbackResult = executePost(FALLBACK_MODEL, requestBody)
            if (fallbackResult.code in 200..299) {
                return json.parseToJsonElement(fallbackResult.body).jsonObject
            }
            logError("Gemini $FALLBACK_MODEL failed HTTP ${fallbackResult.code}: ${fallbackResult.body}")
            throw IOException(friendlyHttpError(fallbackResult.code, fallbackResult.body))
        }
        throw IOException(friendlyHttpError(primaryResult.code, primaryResult.body))
    }

    private suspend fun executePost(model: String, body: String): HttpResult = withContext(Dispatchers.IO) {
        logDebug("POST generateContent model=$model")
        val endpoint = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            logDebug("Response model=$model HTTP $code (${text.length} chars)")
            HttpResult(code, text)
        } catch (e: Exception) {
            logError("Network error calling Gemini $model: ${e.message}", e)
            throw e
        } finally {
            conn.disconnect()
        }
    }

    private fun friendlyHttpError(code: Int, body: String): String {
        val apiMessage = runCatching {
            json.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
        }.getOrNull()?.take(140)

        return when (code) {
            401, 403 -> "Akses Gemini API ditolak ($code). Periksa GEMINI_API_KEY di local.properties."
            429 -> "Kuota gratis Gemini sedang penuh (429). Coba lagi dalam beberapa saat."
            503 -> "Layanan Gemini sedang sibuk (503). Silakan coba lagi."
            else -> apiMessage?.let { "Gagal AI ($code): $it" } ?: "Gagal menghubungi layanan AI (HTTP $code)."
        }
    }

    private fun logDebug(message: String) {
        runCatching { Log.d(LOG_TAG, message) }
    }

    private fun logError(message: String, throwable: Throwable? = null) {
        runCatching {
            if (throwable != null) Log.e(LOG_TAG, message, throwable) else Log.e(LOG_TAG, message)
        }
    }

    private fun buildRequestBody(contents: List<JsonObject>): JsonObject = buildJsonObject {
        put("system_instruction", buildJsonObject {
            put("parts", buildJsonArray {
                add(buildJsonObject { put("text", SYSTEM_PROMPT) })
            })
        })
        put("contents", JsonArray(contents))
        put("tools", buildJsonArray {
            add(buildJsonObject {
                put("functionDeclarations", toolDeclarations())
            })
        })
        put("generationConfig", buildJsonObject {
            put("temperature", 0.15)
            put("maxOutputTokens", 1024)
        })
    }

    private fun toolDeclarations(): JsonArray = buildJsonArray {
        add(
            functionDeclaration(
                name = AiAnalyticsEngine.TOOL_SALES_SUMMARY,
                description = "Ambil ringkasan omzet (Cash & QRIS), total terjual, pengeluaran operasional, dan pencapaian target per outlet.",
                properties = mapOf(
                    "days_lookback" to ("INTEGER" to "Rentang hari ke belakang (1-90, default 30)."),
                    "outlet_query" to ("STRING" to "Opsional: nama atau ID outlet tertentu.")
                )
            )
        )
        add(
            functionDeclaration(
                name = AiAnalyticsEngine.TOOL_PRODUCT_PERFORMANCE,
                description = "Ambil peringkat performa produk terjual (omzet, kuantitas, ekuivalen pcs, kontribusi %) untuk melihat produk paling laris atau paling rendah.",
                properties = mapOf(
                    "days_lookback" to ("INTEGER" to "Rentang hari ke belakang (1-90, default 30)."),
                    "outlet_query" to ("STRING" to "Opsional: nama atau ID outlet tertentu.")
                )
            )
        )
        add(
            functionDeclaration(
                name = AiAnalyticsEngine.TOOL_DAMAGED_MATERIALS,
                description = "Analisis kerugian bahan mentah rusak/basi (kuantitas, estimasi rugi Rupiah, rasio rusak, alasan terbanyak, dan outlet tertinggi).",
                properties = mapOf(
                    "days_lookback" to ("INTEGER" to "Rentang hari ke belakang (1-90, default 30)."),
                    "outlet_query" to ("STRING" to "Opsional: nama atau ID outlet tertentu.")
                )
            )
        )
        add(
            functionDeclaration(
                name = AiAnalyticsEngine.TOOL_SUPPLY_RECOMMENDATIONS,
                description = "Analisis rekomendasi produk/bahan yang perlu diperbanyak di setiap outlet berdasarkan tren 7 hari vs periode, frekuensi request stok tambahan (ADDITIONAL), dan kerugian rusak.",
                properties = mapOf(
                    "days_lookback" to ("INTEGER" to "Rentang hari ke belakang (7-90, default 30)."),
                    "outlet_query" to ("STRING" to "Opsional: nama atau ID outlet tertentu.")
                )
            )
        )
        add(
            functionDeclaration(
                name = AiAnalyticsEngine.TOOL_EVENT_PEAK_ANALYSIS,
                description = "Analisis pola penjualan akhir pekan/hari ramai per outlet untuk saran persiapan event khusus atau akhir pekan.",
                properties = mapOf(
                    "event_name" to ("STRING" to "Opsional: nama event yang ditanyakan owner, misal Ramadan, Lebaran, Natal, Tahun Baru, Akhir Pekan."),
                    "days_lookback" to ("INTEGER" to "Rentang hari ke belakang (30-90, default 60)."),
                    "outlet_query" to ("STRING" to "Opsional: nama atau ID outlet tertentu.")
                )
            )
        )
    }

    private fun functionDeclaration(
        name: String,
        description: String,
        properties: Map<String, Pair<String, String>>
    ): JsonObject = buildJsonObject {
        put("name", name)
        put("description", description)
        put("parameters", buildJsonObject {
            put("type", "OBJECT")
            put("properties", buildJsonObject {
                properties.forEach { (key, typeAndDesc) ->
                    put(key, buildJsonObject {
                        put("type", typeAndDesc.first)
                        put("description", typeAndDesc.second)
                    })
                }
            })
        })
    }

    private data class HttpResult(val code: Int, val body: String)

    companion object {
        private val SYSTEM_PROMPT = """
            Kamu adalah Asisten Analisis Bisnis untuk Owner UMKM Tahu Bulat "SudutBulat".
            ATURAN WAJIB (ANTI-HALUSINASI):
            1. Jawab selalu dalam Bahasa Indonesia yang ringkas, jelas, dan profesional (tanpa markdown berlebihan seperti heading ###).
            2. Untuk SETIAP pertanyaan yang menyangkut angka, penjualan, produk, bahan rusak, stok/distribusi, outlet, atau prediksi event, WAJIB panggil tool yang relevan terlebih dahulu. DILARANG mengarang atau menebak angka.
            3. Jika owner bertanya tentang "produk paling tidak menguntungkan berdasarkan penjualan dan kerusakan", panggil BOTH get_product_performance DAN get_damaged_materials_analysis. Ingat bahwa di database belum ada tabel resep Produk <-> Bahan, sehingga JANGAN mengarang HPP/margin; sajikan omzet produk dan kerugian bahan rusak secara terpisah dan jujur.
            4. Jika data kosong atau confidence = LOW, nyatakan keterbatasan data secara jujur.
            5. Untuk pertanyaan event khusus dengan has_historical_event_data = false, pisahkan jawaban secara jelas antara "Fakta Data Toko (Pola Hari Ramai/Akhir Pekan)" dan "Saran Umum (Bukan Fakta Data Historis Event)".
            6. Gunakan struktur jawaban ringkas:
               - Fakta Data:
               - Analisis:
               - Rekomendasi:
               - Catatan & Keyakinan:
        """.trimIndent()
    }
}
