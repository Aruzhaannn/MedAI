package com.medai.assist.ml

import com.google.gson.Gson
import com.medai.assist.BuildConfig
import com.medai.assist.data.model.AnalysisResult
import com.medai.assist.data.model.XaiResult
import com.medai.assist.data.model.Detection
import com.medai.assist.data.model.DetectionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AiApiService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val apiKey get() = BuildConfig.CLAUDE_API_KEY
    private val hasKey get() = apiKey.isNotBlank() && !apiKey.startsWith("YOUR_")

    suspend fun getDetailedSkinRecommendation(
        conditions: List<String>,
        skinType: String?,
        severity: String,
        zones: List<String>
    ): String = withContext(Dispatchers.IO) {
        if (!hasKey) return@withContext ""

        val skinTypeAdvice = when (skinType) {
            "Жирная" -> "Тип кожи ЖИРНАЯ: используй только лёгкие некомедогенные средства (oil-free), гели для умывания с салициловой кислотой."
            "Сухая" -> "Тип кожи СУХАЯ: нужно интенсивное увлажнение, избегай спирта, используй кремы с гиалуроновой кислотой."
            "Комбинированная" -> "Тип кожи КОМБИНИРОВАННАЯ: зону Т обрабатывай как жирную кожу, щёки — как сухую."
            "Нормальная" -> "Тип кожи НОРМАЛЬНАЯ: базовый уход — мягкое умывание + увлажнение."
            "Чувствительная" -> "Тип кожи ЧУВСТВИТЕЛЬНАЯ: избегай отдушек и спиртов. Только гипоаллергенные средства."
            else -> ""
        }

        val prompt = buildString {
            append("Дерматологический ИИ-анализ пациента.\n\n")
            if (skinTypeAdvice.isNotEmpty()) append("$skinTypeAdvice\n\n")
            append("Обнаруженные проблемы: ${conditions.joinToString(", ")}.\n")
            append("Степень тяжести: $severity.\n")
            if (zones.isNotEmpty()) append("Проблемные зоны: ${zones.joinToString(", ")}.\n")
            append("\nСоставь персональный план ухода на русском языке СТРОГО в этом формате:\n")
            append("УТРО: [конкретные шаги]\n")
            append("ВЕЧЕР: [конкретные шаги]\n")
            append("ИЗБЕГАТЬ: [что вредит]\n")
            append("ВРАЧ: [нужна ли консультация]\n\n")
            append("Добавь в конце: «Это предварительный ИИ-анализ, не медицинский диагноз.»")
        }

        callAiModel(prompt, 700)
    }

    suspend fun answerMedicalChat(question: String, history: List<Pair<String, String>>): String = withContext(Dispatchers.IO) {
        if (!hasKey) return@withContext ""

        val systemPrompt = "Ты — MedAI, интеллектуальный медицинский помощник. Отвечай на русском языке кратко и понятно."

        try {
            val messagesArray = JSONArray().apply {
                history.forEach { (role, text) ->
                    put(JSONObject().apply {
                        put("role", role)
                        put("content", text)
                    })
                }
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", question)
                })
            }

            val body = JSONObject().apply {
                put("model", "haiku-4-5-20251001")
                put("max_tokens", 512)
                put("system", systemPrompt)
                put("messages", messagesArray)
            }.toString().toRequestBody("application/json".toMediaType())

            val request = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .post(body)
                .addHeader("x-api-key", apiKey.trim())
                .addHeader("anthropic-version", "2023-06-01")
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: return@withContext "Пустой ответ."
            if (!response.isSuccessful) return@withContext LocalMedicalChat.answer(question)
            
            JSONObject(responseBody)
                .getJSONArray("content")
                .getJSONObject(0)
                .getString("text")
        } catch (e: Exception) {
            LocalMedicalChat.answer(question)
        }
    }

    suspend fun answerSkinQuestion(question: String, skinContext: String): String = withContext(Dispatchers.IO) {
        if (!hasKey) return@withContext ""
        val prompt = "Контекст анализа кожи пациента: $skinContext\n\nВопрос: $question\n\nОтветь кратко на русском языке."
        callAiModel(prompt, 350)
    }

    suspend fun analyzeSkinDetections(
        detections: List<Detection>,
        skinType: String?,
        gender: String?,
        age: Int?,
        questionnaireContext: String? = null
    ): Result<AnalysisResult> = withContext(Dispatchers.IO) {
        if (!hasKey) return@withContext Result.success(LocalSkinAnalyzer.analyzeSkinDetections(detections, skinType, gender, age))

        val detectionsArray = JSONArray().apply {
            detections.forEach { det ->
                put(JSONObject().apply {
                    put("class", det.diseaseInfo.code)
                    put("confidence", (det.confidence * 100).toInt())
                })
            }
        }

        val userJson = JSONObject().apply {
            put("detections", detectionsArray)
            if (!skinType.isNullOrBlank()) put("skin_type", skinType)
            if (!questionnaireContext.isNullOrBlank()) put("patient_questionnaire", questionnaireContext)
        }.toString()

        val systemPrompt = "Ты — дерматологический ИИ-ассистент. Анализируй JSON детекции и возвращай ТОЛЬКО JSON в формате AnalysisResult."

        try {
            val body = JSONObject().apply {
                put("model", "sonnet-4-6")
                put("max_tokens", 1200)
                put("system", systemPrompt)
                put("messages", JSONArray().apply {
                    put(JSONObject().apply { put("role", "user"); put("content", userJson) })
                })
            }.toString().toRequestBody("application/json".toMediaType())

            val request = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .post(body)
                .addHeader("x-api-key", apiKey.trim())
                .addHeader("anthropic-version", "2023-06-01")
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response"))
            
            val rawText = JSONObject(responseBody).getJSONArray("content").getJSONObject(0).getString("text")
            val json = rawText.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            Result.success(Gson().fromJson(json, AnalysisResult::class.java))
        } catch (e: Exception) {
            Result.success(LocalSkinAnalyzer.analyzeSkinDetections(detections, skinType, gender, age))
        }
    }

    suspend fun explainDetections(
        detectionResult: DetectionResult,
        skinType: String?,
        gender: String?,
        age: Int?
    ): Result<XaiResult> = withContext(Dispatchers.IO) {
        if (!hasKey) return@withContext Result.success(LocalSkinAnalyzer.explainDetections(detectionResult))
        
        val detectionsArray = JSONArray().apply {
            detectionResult.detections.forEach { det ->
                put(JSONObject().apply {
                    put("label", det.diseaseInfo.name)
                    put("confidence", (det.confidence * 100).toInt())
                })
            }
        }

        val systemPrompt = "Ты — система объяснимого ИИ. Объясни визуальные признаки обнаруженных проблем. Возвращай ТОЛЬКО JSON в формате XaiResult."

        try {
            val body = JSONObject().apply {
                put("model", "claude-sonnet-4-6")
                put("max_tokens", 1000)
                put("system", systemPrompt)
                put("messages", JSONArray().apply {
                    put(JSONObject().apply { put("role", "user"); put("content", detectionsArray.toString()) })
                })
            }.toString().toRequestBody("application/json".toMediaType())

            val request = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .post(body)
                .addHeader("x-api-key", apiKey.trim())
                .addHeader("anthropic-version", "2023-06-01")
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: return@withContext Result.failure(Exception("Empty"))
            
            val rawText = JSONObject(responseBody).getJSONArray("content").getJSONObject(0).getString("text")
            val json = rawText.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            Result.success(Gson().fromJson(json, XaiResult::class.java))
        } catch (e: Exception) {
            Result.success(LocalSkinAnalyzer.explainDetections(detectionResult))
        }
    }

    private suspend fun callAiModel(prompt: String, maxTokens: Int): String = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().apply {
                put("model", "claude-sonnet-4-6")
                put("max_tokens", maxTokens)
                put("messages", JSONArray().apply {
                    put(JSONObject().apply { put("role", "user"); put("content", prompt) })
                })
            }.toString().toRequestBody("application/json".toMediaType())

            val request = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .post(body)
                .addHeader("x-api-key", apiKey.trim())
                .addHeader("anthropic-version", "2023-06-01")
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: return@withContext "Ошибка ответа от сервера."
            if (!response.isSuccessful) return@withContext "Ошибка API: ${response.code}"
            
            JSONObject(responseBody).getJSONArray("content").getJSONObject(0).getString("text")
        } catch (e: Exception) {
            "Не удалось получить ответ. Проверьте соединение с интернетом."
        }
    }
}
