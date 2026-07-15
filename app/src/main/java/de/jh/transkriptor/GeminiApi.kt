package de.jh.transkriptor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Schlanker Client für die offizielle Google-Gemini-REST-API:
 *  - Modell-Liste (GET /v1beta/models)
 *  - Datei-Upload über die Files API (resumable upload)
 *  - Transkription über :generateContent
 */
object GeminiApi {

    private const val BASE = "https://generativelanguage.googleapis.com"

    const val TRANSCRIPTION_PROMPT =
        "Transkribiere diese deutsche Audiodatei absolut präzise und wortgetreu. " +
        "Gib ausschließlich das Transkript ohne Einleitung, Anmerkungen oder Formatierungen aus."

    private val json = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    /** Ruft alle Modelle ab, die generateContent unterstützen. */
    suspend fun listModels(apiKey: String): List<String> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$BASE/v1beta/models?key=$apiKey&pageSize=200")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(readError(body, response.code))
            val models = JSONObject(body).optJSONArray("models") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until models.length()) {
                    val m = models.getJSONObject(i)
                    val methods = m.optJSONArray("supportedGenerationMethods")
                    var supported = false
                    if (methods != null) {
                        for (j in 0 until methods.length()) {
                            if (methods.getString(j) == "generateContent") supported = true
                        }
                    }
                    if (supported) add(m.getString("name").removePrefix("models/"))
                }
            }.sorted()
        }
    }

    /** Lädt die Audiodatei hoch und liefert das deutsche Transkript zurück. */
    suspend fun transcribe(
        apiKey: String,
        model: String,
        file: File,
        mimeType: String
    ): String = withContext(Dispatchers.IO) {
        val fileUri = uploadFile(apiKey, file, mimeType)
        generate(apiKey, model, fileUri, mimeType)
    }

    // --- Files API: resumable upload (start -> upload+finalize -> auf ACTIVE warten) ---

    private suspend fun uploadFile(apiKey: String, file: File, mimeType: String): String {
        val startBody = JSONObject()
            .put("file", JSONObject().put("display_name", file.name))
            .toString()
            .toRequestBody(json)

        val startRequest = Request.Builder()
            .url("$BASE/upload/v1beta/files?key=$apiKey")
            .header("X-Goog-Upload-Protocol", "resumable")
            .header("X-Goog-Upload-Command", "start")
            .header("X-Goog-Upload-Header-Content-Length", file.length().toString())
            .header("X-Goog-Upload-Header-Content-Type", mimeType)
            .post(startBody)
            .build()

        val uploadUrl = client.newCall(startRequest).execute().use { response ->
            if (!response.isSuccessful) {
                throw ApiException(readError(response.body?.string().orEmpty(), response.code))
            }
            response.header("X-Goog-Upload-URL")
                ?: throw ApiException("Upload-URL fehlt in der Antwort der Files API.")
        }

        val uploadRequest = Request.Builder()
            .url(uploadUrl)
            .header("X-Goog-Upload-Command", "upload, finalize")
            .header("X-Goog-Upload-Offset", "0")
            .post(file.readBytes().toRequestBody(mimeType.toMediaType()))
            .build()

        var fileJson = client.newCall(uploadRequest).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(readError(body, response.code))
            JSONObject(body).getJSONObject("file")
        }

        // Warten, bis die Datei serverseitig verarbeitet ist
        var attempts = 0
        while (fileJson.optString("state") == "PROCESSING" && attempts < 30) {
            delay(1000)
            attempts++
            val name = fileJson.getString("name") // z. B. "files/abc123"
            val poll = Request.Builder().url("$BASE/v1beta/$name?key=$apiKey").get().build()
            fileJson = client.newCall(poll).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw ApiException(readError(body, response.code))
                JSONObject(body)
            }
        }
        if (fileJson.optString("state") != "ACTIVE") {
            throw ApiException("Die Audiodatei konnte serverseitig nicht verarbeitet werden.")
        }
        return fileJson.getString("uri")
    }

    // --- Transkription über generateContent ---

    private fun generate(apiKey: String, model: String, fileUri: String, mimeType: String): String {
        val payload = JSONObject().put(
            "contents", org.json.JSONArray().put(
                JSONObject().put(
                    "parts", org.json.JSONArray()
                        .put(JSONObject().put("text", TRANSCRIPTION_PROMPT))
                        .put(
                            JSONObject().put(
                                "file_data",
                                JSONObject()
                                    .put("mime_type", mimeType)
                                    .put("file_uri", fileUri)
                            )
                        )
                )
            )
        )

        val request = Request.Builder()
            .url("$BASE/v1beta/models/$model:generateContent?key=$apiKey")
            .post(payload.toString().toRequestBody(json))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(readError(body, response.code))

            val candidates = JSONObject(body).optJSONArray("candidates")
                ?: throw ApiException("Keine Antwort vom Modell erhalten.")
            if (candidates.length() == 0) throw ApiException("Keine Antwort vom Modell erhalten.")

            val parts = candidates.getJSONObject(0)
                .getJSONObject("content")
                .optJSONArray("parts") ?: throw ApiException("Antwort enthält keinen Text.")

            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                sb.append(parts.getJSONObject(i).optString("text"))
            }
            val text = sb.toString().trim()
            if (text.isEmpty()) throw ApiException("Das Modell hat ein leeres Transkript geliefert.")
            return text
        }
    }

    private fun readError(body: String, code: Int): String = try {
        JSONObject(body).getJSONObject("error").getString("message")
    } catch (_: Exception) {
        "HTTP-Fehler $code"
    }

    class ApiException(message: String) : Exception(message)
}
