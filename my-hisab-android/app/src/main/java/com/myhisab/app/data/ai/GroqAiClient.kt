package com.myhisab.app.data.ai

import com.myhisab.app.domain.model.CategoryType
import com.myhisab.app.domain.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

enum class AiActionType {
    ANSWER,
    CONFIRM_ACTION,
    UNCLEAR
}

data class AiNewCategoryProposal(
    val name: String,
    val nameBn: String,
    val type: CategoryType
)

data class AiTransactionProposal(
    val transactionType: TransactionType,
    val amount: String,
    val dateDdMmYyyy: String,
    val description: String,
    val accountName: String = "",
    val fromAccountName: String = "",
    val toAccountName: String = "",
    val existingCategoryName: String = "",
    val newCategory: AiNewCategoryProposal? = null,
    val personName: String = "",
    val fundName: String = "",
    val notes: String = ""
)

data class AiParsedResponse(
    val action: AiActionType,
    val reply: String,
    val proposal: AiTransactionProposal? = null
)

data class AiChatExecutionResult(
    val response: AiParsedResponse,
    val usedModel: String
)

data class AiChatTurn(
    val role: String,
    val content: String
)

object GroqAiClient {
    private const val CHAT_URL = "https://api.groq.com/openai/v1/chat/completions"
    private const val TRANSCRIBE_URL = "https://api.groq.com/openai/v1/audio/transcriptions"
    private const val MODELS_URL = "https://api.groq.com/openai/v1/models"
    const val DEFAULT_MODEL = "openai/gpt-oss-120b"
    const val WHISPER_MODEL = "whisper-large-v3-turbo"

    private val PREFERRED_MODELS = listOf(
        "openai/gpt-oss-120b",
        "openai/gpt-oss-20b",
        "qwen/qwen3.8-27b",
        "qwen/qwen3-32b",
        "meta-llama/llama-4-scout-17b-16e-instruct",
        "meta-llama/llama-4-maverick-17b-128e-instruct"
    )

    fun parseChatModelsFromJson(jsonStr: String): List<String> {
        val data = JSONObject(jsonStr).optJSONArray("data") ?: return emptyList()
        val raw = mutableListOf<String>()
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").trim()
            if (id.isEmpty()) continue
            val active = obj.optBoolean("active", true)
            if (!active) continue
            val lower = id.lowercase()
            if (lower.contains("whisper") ||
                lower.contains("orpheus") ||
                lower.contains("guard") ||
                lower.contains("safeguard") ||
                lower.contains("tts") ||
                lower.contains("embed")
            ) {
                continue
            }
            raw.add(id)
        }
        val preferred = PREFERRED_MODELS.filter { it in raw }
        val others = raw.filter { it !in preferred }.sorted()
        return preferred + others
    }

    fun fetchAvailableChatModels(apiKey: String): List<String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalStateException("Groq API key is missing.")
        }
        val conn = (URL(MODELS_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $cleanKey")
            setRequestProperty("Content-Type", "application/json")
        }
        return try {
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() }.orEmpty()
            if (status !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Groq HTTP $status"
                throw IllegalStateException(errMsg)
            }
            parseChatModelsFromJson(body)
        } finally {
            conn.disconnect()
        }
    }

    fun sendChatCompletion(
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<AiChatTurn>,
        userMessage: String
    ): AiChatExecutionResult {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalStateException("Groq API key is missing. Add your Groq API key first.")
        }

        val initialModel = model.trim().ifEmpty { DEFAULT_MODEL }
        return try {
            val parsed = executeSingleChatRequest(cleanKey, initialModel, systemPrompt, history, userMessage, useJsonFormat = true)
            AiChatExecutionResult(parsed, initialModel)
        } catch (e: IllegalStateException) {
            val msgLower = (e.message ?: "").lowercase()
            val isModelError = msgLower.contains("does not exist") ||
                msgLower.contains("do not have access") ||
                msgLower.contains("model_not_found") ||
                msgLower.contains("decommissioned")
            val isJsonModeError = msgLower.contains("response_format") || msgLower.contains("json_object")

            if (isJsonModeError) {
                val parsed = executeSingleChatRequest(cleanKey, initialModel, systemPrompt, history, userMessage, useJsonFormat = false)
                return AiChatExecutionResult(parsed, initialModel)
            }

            if (isModelError) {
                val available = runCatching { fetchAvailableChatModels(cleanKey) }.getOrDefault(emptyList())
                val candidateModels = (available.filter { it != initialModel } + PREFERRED_MODELS.filter { it != initialModel }).distinct()
                for (candidate in candidateModels.take(4)) {
                    val attempt = runCatching {
                        executeSingleChatRequest(cleanKey, candidate, systemPrompt, history, userMessage, useJsonFormat = true)
                    }.recoverCatching { err ->
                        val lower = (err.message ?: "").lowercase()
                        if (lower.contains("response_format") || lower.contains("json_object")) {
                            executeSingleChatRequest(cleanKey, candidate, systemPrompt, history, userMessage, useJsonFormat = false)
                        } else {
                            throw err
                        }
                    }
                    if (attempt.isSuccess) {
                        return AiChatExecutionResult(attempt.getOrThrow(), candidate)
                    }
                }
            }
            throw e
        }
    }

    private fun executeSingleChatRequest(
        cleanKey: String,
        model: String,
        systemPrompt: String,
        history: List<AiChatTurn>,
        userMessage: String,
        useJsonFormat: Boolean
    ): AiParsedResponse {
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            history.takeLast(8).forEach { turn ->
                put(JSONObject().put("role", turn.role).put("content", turn.content))
            }
            put(JSONObject().put("role", "user").put("content", userMessage))
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.15)
            put("max_tokens", 2500)
            if (useJsonFormat) {
                put("response_format", JSONObject().put("type", "json_object"))
            }
        }

        val conn = (URL(CHAT_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $cleanKey")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }

        return try {
            conn.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() }.orEmpty()

            if (status !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Groq HTTP $status"
                throw IllegalStateException(errMsg)
            }

            val root = JSONObject(body)
            val content = root
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .optString("content", "")

            parseAiResponseJson(content)
        } finally {
            conn.disconnect()
        }
    }

    fun transcribeAudio(apiKey: String, audioFile: File): String {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalStateException("Groq API key is missing. Add your Groq API key first.")
        }
        if (!audioFile.exists() || audioFile.length() <= 0L) {
            throw IllegalStateException("Recorded audio is empty.")
        }

        val boundary = "----MyHisabBoundary${UUID.randomUUID().toString().replace("-", "")}"
        val lineEnd = "\r\n"
        val twoHyphens = "--"

        val bodyBytes = ByteArrayOutputStream().apply {
            val dos = DataOutputStream(this)

            fun writeTextPart(name: String, value: String) {
                dos.writeBytes("$twoHyphens$boundary$lineEnd")
                dos.writeBytes("Content-Disposition: form-data; name=\"$name\"$lineEnd$lineEnd")
                dos.write(value.toByteArray(Charsets.UTF_8))
                dos.writeBytes(lineEnd)
            }

            writeTextPart("model", WHISPER_MODEL)
            writeTextPart("response_format", "json")
            writeTextPart(
                "prompt",
                "Bangla, Banglish and English personal accounting: টাকা, খরচ, আয়, বিক্রি, কেনা, নতুন ক্যাটাগরি, ব্যাংক, ক্যাশ, ধার, পরিশোধ।"
            )

            dos.writeBytes("$twoHyphens$boundary$lineEnd")
            dos.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"${audioFile.name}\"$lineEnd")
            dos.writeBytes("Content-Type: audio/mp4$lineEnd$lineEnd")
            dos.write(audioFile.readBytes())
            dos.writeBytes(lineEnd)
            dos.writeBytes("$twoHyphens$boundary$twoHyphens$lineEnd")
            dos.flush()
        }.toByteArray()

        val conn = (URL(TRANSCRIBE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $cleanKey")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }

        return try {
            conn.outputStream.use { it.write(bodyBytes) }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() }.orEmpty()
            if (status !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Groq Whisper HTTP $status"
                throw IllegalStateException(errMsg)
            }
            JSONObject(body).optString("text", "").trim()
        } finally {
            conn.disconnect()
        }
    }

    fun parseAiResponseJson(rawContent: String): AiParsedResponse {
        val cleaned = rawContent.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val jsonStart = cleaned.indexOf('{')
        val jsonEnd = cleaned.lastIndexOf('}')
        val jsonStr = if (jsonStart >= 0 && jsonEnd > jsonStart) {
            cleaned.substring(jsonStart, jsonEnd + 1)
        } else {
            return AiParsedResponse(
                action = AiActionType.UNCLEAR,
                reply = rawContent.ifBlank { "দুঃখিত, আমি বুঝতে পারিনি। দয়া করে আবার পরিষ্কারভাবে বলুন।" },
                proposal = null
            )
        }

        val obj = JSONObject(jsonStr)
        val actionRaw = obj.optString("action", "answer").trim().lowercase()
        val action = when (actionRaw) {
            "confirm_action" -> AiActionType.CONFIRM_ACTION
            "unclear" -> AiActionType.UNCLEAR
            else -> AiActionType.ANSWER
        }
        val reply = obj.optString("reply", "").trim().ifEmpty {
            "দুঃখিত, আমি বুঝতে পারিনি। দয়া করে বিস্তারিত বলুন।"
        }

        val proposalObj = obj.optJSONObject("proposal")
        val proposal = if (action == AiActionType.CONFIRM_ACTION && proposalObj != null) {
            val typeStr = proposalObj.optString("transactionType", "EXPENSE").trim().uppercase()
            val txType = runCatching { TransactionType.valueOf(typeStr) }.getOrNull()
            val amount = proposalObj.optString("amount", "").trim()
            if (txType == null || amount.isBlank()) {
                null
            } else {
                val newCatObj = proposalObj.optJSONObject("newCategory")
                val newCategory = if (newCatObj != null && !newCatObj.optString("name").isNullOrBlank()) {
                    val catTypeStr = newCatObj.optString("type", "EXPENSE").trim().uppercase()
                    val catType = if (catTypeStr == "INCOME") CategoryType.INCOME else CategoryType.EXPENSE
                    val enName = newCatObj.optString("name", "").trim()
                    val bnName = newCatObj.optString("nameBn", "").trim().ifEmpty { enName }
                    AiNewCategoryProposal(name = enName, nameBn = bnName, type = catType)
                } else null

                AiTransactionProposal(
                    transactionType = txType,
                    amount = amount,
                    dateDdMmYyyy = proposalObj.optString("date", "").trim(),
                    description = proposalObj.optString("description", "").trim(),
                    accountName = proposalObj.optString("accountName", "").trim(),
                    fromAccountName = proposalObj.optString("fromAccountName", "").trim(),
                    toAccountName = proposalObj.optString("toAccountName", "").trim(),
                    existingCategoryName = proposalObj.optString("existingCategoryName", "").trim(),
                    newCategory = newCategory,
                    personName = proposalObj.optString("personName", "").trim(),
                    fundName = proposalObj.optString("fundName", "").trim(),
                    notes = proposalObj.optString("notes", "").trim()
                )
            }
        } else null

        val finalAction = if (action == AiActionType.CONFIRM_ACTION && proposal == null) {
            AiActionType.UNCLEAR
        } else action

        return AiParsedResponse(
            action = finalAction,
            reply = reply,
            proposal = proposal
        )
    }
}
