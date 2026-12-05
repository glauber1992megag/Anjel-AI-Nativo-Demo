package com.anjel.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class GeminiClient {
    sealed class Result {
        data class Ok(val text: String) : Result()
        data class Error(val message: String) : Result()
    }

    suspend fun generate(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userText: String,
        history: List<Pair<String, String>> = emptyList()
    ): Result = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.connectTimeout = 60_000
            connection.readTimeout = 60_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", apiKey)

            val contents = JSONArray()
            for ((role, text) in history) {
                contents.put(
                    JSONObject().put("role", role)
                        .put("parts", JSONArray().put(JSONObject().put("text", text)))
                )
            }
            contents.put(
                JSONObject().put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", userText)))
            )

            val body = JSONObject()
                .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                .put("contents", contents)
                .put("generationConfig", JSONObject().put("temperature", 0.7).put("maxOutputTokens", 4096))

            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val raw = if (code in 200..299) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            }
            if (code !in 200..299) return@withContext Result.Error(explainError(code, raw))

            val answer = JSONObject(raw)
                .optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts")
                ?.let { parts -> buildString {
                    for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text").orEmpty())
                } }?.trim().orEmpty()

            if (answer.isEmpty()) Result.Error("A Gemini retornou uma resposta vazia. Tente novamente.")
            else Result.Ok(answer)
        } catch (_: IOException) {
            Result.Error("Sem conexão com a Gemini. Verifique a internet e tente novamente.")
        } catch (e: Exception) {
            Result.Error("Não consegui falar com a Gemini: ${e.message ?: "erro desconhecido"}")
        } finally {
            connection?.disconnect()
        }
    }

    private fun explainError(code: Int, raw: String): String {
        val googleMessage = try {
            JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        val detail = if (googleMessage.isNotBlank()) "\n\nMensagem original da Google:\n$googleMessage" else ""
        return when (code) {
            400 -> "Pedido inválido (erro 400). Verifique a chave e o modelo escolhido.$detail"
            403 -> "Sem permissão (erro 403). A chave não tem acesso a este modelo ou à API.$detail"
            404 -> "Modelo não encontrado (erro 404). Verifique o modelo habilitado para sua chave.$detail"
            429 -> "Cota esgotada (erro 429). Espere um pouco e tente de novo.$detail"
            503 -> "Gemini sobrecarregada (erro 503). Tente novamente em alguns minutos.$detail"
            else -> "Erro HTTP $code ao falar com a Gemini.$detail"
        }
    }
}
