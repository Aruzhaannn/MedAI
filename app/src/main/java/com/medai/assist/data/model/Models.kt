package com.medai.assist.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.annotations.SerializedName

// ── User ──────────────────────────────────────────────────────────────────────
data class User(
    val id: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val dateOfBirth: String = "",
    val gender: String = "",
    val profileImageUrl: String = ""
)

// ── Skin Analysis ─────────────────────────────────────────────────────────────
@Entity(tableName = "skin_analyses")
data class SkinAnalysis(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val imageUri: String,
    val predictedDisease: String,
    val confidence: Float,
    val description: String,
    val timestamp: Long = System.currentTimeMillis(),
    val severityLabel: String = "",
    val skinType: String = "",
    val age: String = "",
    val gender: String = "",
    val detectionsJson: String = "",
    val detectionsCount: Int = 0
)

// ── Symptom Check ─────────────────────────────────────────────────────────────
@Entity(tableName = "symptom_checks")
data class SymptomCheck(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val symptoms: String, // JSON string of symptom list
    val diagnosisJson: String, // JSON string of diagnosis results
    val timestamp: Long = System.currentTimeMillis()
)

// ── Chat Message (DB) ─────────────────────────────────────────────────────────
@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val text: String,
    val sender: String, // "USER" or "BOT"
    val timestamp: Long = System.currentTimeMillis()
)

// ── API Response Models ───────────────────────────────────────────────────────
data class ApiResponse<T>(
    val success: Boolean,
    val data: T?,
    val message: String = ""
)

data class SkinAnalysisRequest(
    val imageBase64: String
)

data class SkinAnalysisResponse(
    val diseaseIndex: Int,
    val diseaseName: String,
    val confidence: Float,
    val description: String,
    val recommendation: String
)

data class SymptomCheckRequest(
    val symptoms: List<String>
)

data class SymptomCheckResponse(
    val conditions: List<ConditionResult>
)

data class ConditionResult(
    val name: String,
    val probability: Int,
    val description: String,
    val recommendedSpecialist: String,
    val urgency: String
)

data class ChatRequest(
    val message: String,
    val conversationHistory: List<ConversationMessage> = emptyList()
)

data class ConversationMessage(
    val role: String,
    val content: String
)

data class ChatResponse(
    val reply: String,
    val suggestions: List<String> = emptyList()
)

// ── YOLO MedAI Label Map (Russian) ──────────────────────────────────────────
object SkinDiseaseLabels {
    val labels = mapOf(
        0 to SkinDiseaseInfo(
            code = "acne",
            name = "Акне",
            description = "Прыщи, возникающие из-за закупорки кожных пор."
        ),
        1 to SkinDiseaseInfo(
            code = "blackheads",
            name = "Черные точки",
            description = "Открытые комедоны — вид закупорки пор."
        ),
        2 to SkinDiseaseInfo(
            code = "dark_spots",
            name = "Темные пятна",
            description = "Гиперпигментация, вызванная избытком меланина."
        ),
        3 to SkinDiseaseInfo(
            code = "dry_skin",
            name = "Сухая кожа",
            description = "Состояние кожи, вызванное недостатком увлажнения."
        ),
        4 to SkinDiseaseInfo(
            code = "enlarged_pores",
            name = "Расширенные поры",
            description = "Часто встречаются на жирной коже из-за избытка кожного сала."
        ),
        5 to SkinDiseaseInfo(
            code = "eyebags",
            name = "Мешки под глазами",
            description = "Отечность или припухлость под глазами."
        ),
        6 to SkinDiseaseInfo(
            code = "oily_skin",
            name = "Жирная кожа",
            description = "Кожа с повышенной активностью сальных желез."
        ),
        7 to SkinDiseaseInfo(
            code = "skin_redness",
            name = "Покраснение кожи",
            description = "Может быть признаком раздражения или розацеа."
        ),
        8 to SkinDiseaseInfo(
            code = "whiteheads",
            name = "Белые угри",
            description = "Закрытые комедоны — забитые поры под слоем кожи."
        ),
        9 to SkinDiseaseInfo(
            code = "wrinkles",
            name = "Морщины",
            description = "Складки кожи, появляющиеся из-за потери эластичности."
        )
    )
}

data class SkinDiseaseInfo(
    val code: String,
    val name: String,
    val description: String
)

data class Detection(
    val classIndex: Int,
    val confidence: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val diseaseInfo: SkinDiseaseInfo
)

data class DetectionResult(
    val detections: List<Detection>,
    val imageWidth: Int,
    val imageHeight: Int
) {
    val isEmpty: Boolean get() = detections.isEmpty()
    val primaryDetection: Detection? get() = detections.maxByOrNull { it.confidence }
}

// ── Skin AI Enums ─────────────────────────────────────────────────────────────

enum class SkinType(val label: String) {
    OILY("Жирная"),
    DRY("Сухая"),
    COMBINATION("Комбинированная"),
    NORMAL("Нормальная"),
    SENSITIVE("Чувствительная")
}

enum class Severity(val label: String, val emoji: String) {
    MILD("Лёгкая", "🟢"),
    MODERATE("Средняя", "🟡"),
    SEVERE("Тяжёлая", "🔴")
}

enum class FaceZone(val label: String, val possibleCause: String) {
    FOREHEAD("Лоб", "стресс, питание"),
    CHEEKS("Щёки", "гигиена, экология"),
    NOSE("Нос", "расширенные поры"),
    CHIN("Подбородок", "гормональный дисбаланс"),
    GENERAL("Общая зона", "")
}

fun Detection.faceZone(): FaceZone {
    val cy = (top + bottom) / 2f
    val cx = (left + right) / 2f
    return when {
        cy < 0.33f -> FaceZone.FOREHEAD
        cy > 0.67f -> FaceZone.CHIN
        cx in 0.38f..0.62f -> FaceZone.NOSE
        else -> FaceZone.CHEEKS
    }
}

fun DetectionResult.severity(): Severity {
    if (detections.isEmpty()) return Severity.MILD
    val uniqueCount = detections.map { it.classIndex }.distinct().size
    val totalCount  = detections.size
    val maxConf     = detections.maxOf { it.confidence }
    return when {
        uniqueCount >= 3 || maxConf >= 0.75f || totalCount >= 6 -> Severity.SEVERE
        uniqueCount >= 2 || maxConf >= 0.50f || totalCount >= 3 -> Severity.MODERATE
        else -> Severity.MILD
    }
}

data class ParsedRecommendation(
    val morning: String?,
    val evening: String?,
    val avoid: String?,
    val doctor: String?,
    val raw: String
)

// ── AI Structured Analysis ────────────────────────────────────────────
data class AcneDetails(
    @SerializedName("papules") val papules: Int = 0,
    @SerializedName("pustules") val pustules: Int = 0,
    @SerializedName("blackheads") val blackheads: Int = 0,
    @SerializedName("whiteheads") val whiteheads: Int = 0,
    @SerializedName("cystic") val cystic: Int = 0
)

data class AcneAnalysis(
    @SerializedName("type") val type: String = "",
    @SerializedName("severity") val severity: String = "",
    @SerializedName("comedones_count") val compedones_count: Int = 0,
    @SerializedName("inflammatory_count") val inflammatoryCount: Int = 0,
    @SerializedName("details") val details: AcneDetails = AcneDetails()
) {
    val hasAcne: Boolean get() = compedones_count > 0 || inflammatoryCount > 0 || details.cystic > 0
}

data class ZoneDetail(
    @SerializedName("issue") val issue: Boolean = false,
    @SerializedName("main_cause") val mainCause: String = ""
)

data class ZonesResult(
    @SerializedName("forehead") val forehead: ZoneDetail = ZoneDetail(),
    @SerializedName("left_cheek") val leftCheek: ZoneDetail = ZoneDetail(),
    @SerializedName("right_cheek") val rightCheek: ZoneDetail = ZoneDetail(),
    @SerializedName("nose") val nose: ZoneDetail = ZoneDetail(),
    @SerializedName("chin") val chin: ZoneDetail = ZoneDetail()
)

data class RoutineRecommendations(
    @SerializedName("morning_routine") val morningRoutine: List<String> = emptyList(),
    @SerializedName("evening_routine") val eveningRoutine: List<String> = emptyList(),
    @SerializedName("avoid") val avoid: List<String> = emptyList()
)

data class AnalysisResult(
    @SerializedName("acne") val acne: AcneAnalysis = AcneAnalysis(),
    @SerializedName("zones") val zones: ZonesResult = ZonesResult(),
    @SerializedName("severity") val severity: String = "",
    @SerializedName("skin_score") val skinScore: Int = 0,
    @SerializedName("other_issues") val otherIssues: List<String> = emptyList(),
    @SerializedName("explanation") val explanation: String = "",
    @SerializedName("recommendations") val recommendations: RoutineRecommendations = RoutineRecommendations(),
    @SerializedName("see_doctor") val seeDoctor: Boolean = false
)

// ── XAI (Explainable AI) ───────────────────────────────────────────────
data class XaiHeatmap(
    @SerializedName("focus_area") val focusArea: List<Int> = emptyList(),
    @SerializedName("intensity") val intensity: String = "medium"
)

data class XaiDetection(
    @SerializedName("label") val label: String = "",
    @SerializedName("subtype") val subtype: String = "",
    @SerializedName("confidence") val confidence: Float = 0f,
    @SerializedName("bbox") val bbox: List<Int> = emptyList(),
    @SerializedName("explanation") val explanation: String = "",
    @SerializedName("heatmap") val heatmap: XaiHeatmap = XaiHeatmap()
)

data class XaiResult(
    @SerializedName("detections") val detections: List<XaiDetection> = emptyList(),
    @SerializedName("summary") val summary: String = ""
)

fun parseRecommendation(text: String): ParsedRecommendation {
    val markers = listOf("УТРО:", "ВЕЧЕР:", "ИЗБЕГАТЬ:", "ВРАЧ:")
    fun extract(marker: String): String? {
        val idx = text.indexOf(marker)
        if (idx < 0) return null
        val start = idx + marker.length
        val end = markers.map { text.indexOf(it, start + 1) }.filter { it > start }.minOrNull() ?: text.length
        return text.substring(start, end).trim().takeIf { it.isNotEmpty() }
    }
    return ParsedRecommendation(
        morning = extract("УТРО:"),
        evening = extract("ВЕЧЕР:"),
        avoid = extract("ИЗБЕГАТЬ:"),
        doctor = extract("ВРАЧ:"),
        raw = text
    )
}
