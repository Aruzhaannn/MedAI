package com.medai.assist.ui.symptom

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.google.gson.Gson
import com.medai.assist.data.model.SymptomCheck
import com.medai.assist.ui.components.MedAIBottomNavBar
import kotlinx.coroutines.delay

// ── Enums ─────────────────────────────────────────────────────────────────────

enum class MorphCategory(
    val ruLabel: String,
    val enLabel: String,
    val symbol: String,
    val description: String,
    val colorHex: Long
) {
    MACULES("Макулы", "Macules", "◉", "Плоские пятна без рельефа на коже", 0xFFE53935),
    PAPULES("Папулы", "Papules", "●", "Плотные выпуклые образования до 1 см", 0xFFFF7043),
    PUSTULES("Пустулы", "Pustules", "○", "Полости с гнойным или жидким содержимым", 0xFFFFA726),
    NODULES("Узлы", "Nodules", "▲", "Глубокие плотные болезненные образования", 0xFF7B1FA2),
    SCALING("Шелушение", "Scaling / Squames", "❄", "Отшелушивание верхнего слоя кожи", 0xFF29B6F6),
    CRACKS("Трещины", "Fissures", "⚡", "Линейные разрывы кожи, часто болезненные", 0xFF78909C)
}

enum class UrgencyLevel(val label: String, val colorHex: Long) {
    LOW("Низкая", 0xFF4CAF50),
    MODERATE("Умеренная", 0xFFFF9800),
    HIGH("Высокая", 0xFFE53935),
    URGENT("Срочно!", 0xFFB71C1C)
}


// ── Data classes ──────────────────────────────────────────────────────────────

private data class SkinSymptom(
    val id: String,
    val ru: String,
    val en: String,
    val category: MorphCategory,
    val weights: Map<String, Int>
)

private data class DermDisease(
    val id: String,
    val ru: String,
    val en: String,
    val icd: String,
    val desc: String,
    val descPro: String,
    val specialist: String,
    val urgency: UrgencyLevel,
    val colorHex: Long,
    val recs: List<String>
)

private data class QuizStep(
    val ru: String,
    val en: String,
    val options: List<String>,
    val weights: Map<String, Map<String, Int>>
)

// ── Disease Database ──────────────────────────────────────────────────────────

private val DISEASES = listOf(
    DermDisease(
        id = "acne",
        ru = "Акне",
        en = "Acne vulgaris",
        icd = "МКБ-10: L70",
        desc = "Воспаление сальных желёз и волосяных фолликулов. Чаще всего на лице, груди и спине. Проявляется в виде прыщей, угрей и гнойников.",
        descPro = "Хроническое воспаление пилосебацейного аппарата. Патогенез: фолликулярный гиперкератоз, гиперсекреция себума, колонизация C. acnes, воспалительная реакция с IL-1α, TNF-α. Классификация: комедональное, папуло-пустулёзное, узловато-кистозное.",
        specialist = "Дерматолог",
        urgency = UrgencyLevel.LOW,
        colorHex = 0xFFFF7043,
        recs = listOf("Очищение кожи 2×/день мягким гелем", "Не выдавливать элементы", "Некомедогенный SPF-крем", "При тяжёлой форме — к дерматологу")
    ),
    DermDisease(
        id = "atopic_dermatitis",
        ru = "Атопический дерматит",
        en = "Atopic Dermatitis",
        icd = "МКБ-10: L20",
        desc = "Хроническое воспаление кожи с сильным зудом, сухостью и шелушением. Часто связано ...",
        descPro = "Хронический рецидивирующий дерматоз с нарушением барьерной функции (мутации FLG), Th2-доминантным иммунным ответом, повышенным IgE. Ось IL-4/IL-13. Критерии Ханифина-Райки. Индексы тяжести: SCORAD, EASI.",
        specialist = "Дерматолог / Аллерголог",
        urgency = UrgencyLevel.MODERATE,
        colorHex = 0xFF7B1FA2,
        recs = listOf("Регулярное нанесение эмолентов", "Избегать триггеров (аллергены, стресс)", "Мягкие средства без отдушек", "Консультация аллерголога")
    ),
    DermDisease(
        id = "contact_dermatitis",
        ru = "Контактный дерматит",
        en = "Contact Dermatitis",
        icd = "МКБ-10: L25",
        desc = "Воспаление кожи в ответ на контакт с раздражителем или аллергеном. Появляется строго в зоне контакта.",
        descPro = "Ирритантный КД (прямое повреждение барьера) или аллергический КД (ГЗТ IV типа, T-клеточный ответ через антиген-презентирующие клетки). Диагностика: аппликационные тесты (патч-тест).",
        specialist = "Дерматолог / Аллерголог",
        urgency = UrgencyLevel.MODERATE,
        colorHex = 0xFFE53935,
        recs = listOf("Немедленно устранить контакт с раздражителем", "Промыть зону холодной водой", "Нанести увлажняющий крем", "При выраженных симптомах — к врачу")
    ),
    DermDisease(
        id = "urticaria",
        ru = "Крапивница",
        en = "Urticaria",
        icd = "МКБ-10: L50",
        desc = "Аллергическая реакция с внезапными волдырями и сильным зудом. Элементы появляются и исчезают в течение 24 часов.",
        descPro = "Дегрануляция тучных клеток → выброс гистамина, простагландинов, лейкотриенов → уртикарные элементы, возможен ангиоотёк. IgE-зависимый и независимый механизм. Острая (<6 нед.) / хроническая (≥6 нед.).",
        specialist = "Аллерголог / Дерматолог",
        urgency = UrgencyLevel.HIGH,
        colorHex = 0xFFFF5722,
        recs = listOf("Антигистаминный препарат (неседативный)", "Избегать известных аллергенов", "При отёке Квинке — немедленно вызвать скорую!", "Обследование у аллерголога")
    ),
    DermDisease(
        id = "psoriasis",
        ru = "Псориаз",
        en = "Psoriasis",
        icd = "МКБ-10: L40",
        desc = "Хроническое аутоиммунное заболевание с серебристыми чешуйками на коже. Чаще на локтях, коленях и голове.",
        descPro = "Иммуноопосредованный дерматоз с гиперпролиферацией кератиноцитов (3–4 дня вместо 28). Th17, Th1. Цитокины: IL-17, IL-23, TNF-α. Симптом Ауспитца, феномен Кёбнера. Индекс PASI.",
        specialist = "Дерматолог",
        urgency = UrgencyLevel.MODERATE,
        colorHex = 0xFF29B6F6,
        recs = listOf("Регулярное нанесение эмолентов", "Избегать травм кожи (феномен Кёбнера)", "Аккуратная дозированная инсоляция", "Системное лечение — только по назначению врача")
    ),
    DermDisease(
        id = "rosacea",
        ru = "Розацеа",
        en = "Rosacea",
        icd = "МКБ-10: L71",
        desc = "Хроническое заболевание лица с покраснением, сосудистой сеточкой и воспалительными папулами.",
        descPro = "Нейроваскулярная дисрегуляция, гиперэкспрессия катхелицидина LL-37, нейтрофильная и лимфоцитарная инфильтрация. Стадии I–IV по Plewig. Триггеры: УФ, температура, алкоголь.",
        specialist = "Дерматолог",
        urgency = UrgencyLevel.LOW,
        colorHex = 0xFFE91E63,
        recs = listOf("SPF 30+ каждый день", "Избегать триггеров: острая пища, алкоголь, стресс", "Мягкий уход без спирта и абразивов", "Лечение назначает дерматолог")
    ),
    DermDisease(
        id = "fungal",
        ru = "Грибковая инфекция",
        en = "Dermatophytosis",
        icd = "МКБ-10: B35",
        desc = "Поражение кожи грибком с зудом, шелушением и характерной кольцевидной формой очагов.",
        descPro = "Микоз, вызванный дерматофитами (Trichophyton spp., Microsporum, Epidermophyton). Поражение рогового слоя эпидермиса. Диагноз: КОН-тест, люминесцентная микроскопия, культуральный метод.",
        specialist = "Дерматолог / Миколог",
        urgency = UrgencyLevel.MODERATE,
        colorHex = 0xFF8BC34A,
        recs = listOf("Местные антимикотики по назначению врача", "Держать поражённые зоны сухими", "Не использовать чужие полотенца и обувь", "Обработать одежду и обувь")
    )
)

// ── Symptom Database ──────────────────────────────────────────────────────────

private val SYMPTOMS = listOf(
    SkinSymptom("red_spots", "Красные пятна", "Erythema / Macules", MorphCategory.MACULES,
        mapOf("rosacea" to 3, "contact_dermatitis" to 3, "urticaria" to 2, "atopic_dermatitis" to 2)),
    SkinSymptom("white_spots", "Белые / светлые пятна", "Hypopigmentation", MorphCategory.MACULES,
        mapOf("psoriasis" to 1, "fungal" to 2)),
    SkinSymptom("dark_spots", "Тёмные пятна (пигментация)", "Hyperpigmentation", MorphCategory.MACULES,
        mapOf("acne" to 2, "contact_dermatitis" to 1)),
    SkinSymptom("flush", "Диффузное покраснение лица", "Diffuse erythema / Flush", MorphCategory.MACULES,
        mapOf("rosacea" to 4, "contact_dermatitis" to 2, "atopic_dermatitis" to 2)),

    SkinSymptom("red_papules", "Красные воспалённые бугорки", "Inflammatory papules", MorphCategory.PAPULES,
        mapOf("acne" to 4, "rosacea" to 3, "atopic_dermatitis" to 2)),
    SkinSymptom("comedones", "Чёрные / белые точки", "Comedones (open/closed)", MorphCategory.PAPULES,
        mapOf("acne" to 5)),
    SkinSymptom("wheals", "Волдыри (уртикарные элементы)", "Wheals / Urticae", MorphCategory.PAPULES,
        mapOf("urticaria" to 5, "contact_dermatitis" to 2)),
    SkinSymptom("firm_papules", "Плотные телесные узелки", "Firm papules", MorphCategory.PAPULES,
        mapOf("psoriasis" to 2, "atopic_dermatitis" to 1)),

    SkinSymptom("pustules", "Гнойнички (пустулы)", "Pustules", MorphCategory.PUSTULES,
        mapOf("acne" to 4, "rosacea" to 3)),
    SkinSymptom("cysts", "Крупные болезненные гнойники", "Cystic / nodulocystic lesions", MorphCategory.PUSTULES,
        mapOf("acne" to 5)),
    SkinSymptom("vesicles", "Пузырьки с прозрачной жидкостью", "Vesicles", MorphCategory.PUSTULES,
        mapOf("contact_dermatitis" to 3, "atopic_dermatitis" to 3)),

    SkinSymptom("deep_nodules", "Глубокие болезненные узлы", "Nodules / Cysts", MorphCategory.NODULES,
        mapOf("acne" to 4)),
    SkinSymptom("hard_plaques", "Плотные бляшки", "Plaques / Firm nodules", MorphCategory.NODULES,
        mapOf("psoriasis" to 3)),

    SkinSymptom("silver_scales", "Серебристые чешуйки", "Micaceous / Silver scales", MorphCategory.SCALING,
        mapOf("psoriasis" to 5)),
    SkinSymptom("dry_flaking", "Сухость и шелушение", "Dry scaling / Desquamation", MorphCategory.SCALING,
        mapOf("atopic_dermatitis" to 4, "psoriasis" to 2, "fungal" to 2)),
    SkinSymptom("ring_shape", "Кольцевидные очаги", "Annular / Ring-shaped lesions", MorphCategory.SCALING,
        mapOf("fungal" to 5, "psoriasis" to 1)),
    SkinSymptom("crusts", "Корочки / мокнутие", "Crusts / Weeping eczema", MorphCategory.SCALING,
        mapOf("atopic_dermatitis" to 3, "contact_dermatitis" to 2, "acne" to 1)),

    SkinSymptom("painful_cracks", "Болезненные трещины", "Painful fissures", MorphCategory.CRACKS,
        mapOf("atopic_dermatitis" to 3, "psoriasis" to 2)),
    SkinSymptom("bleeding_cracks", "Трещины с кровоточивостью", "Bleeding fissures", MorphCategory.CRACKS,
        mapOf("psoriasis" to 3, "atopic_dermatitis" to 2))
)

// ── Quiz Steps ────────────────────────────────────────────────────────────────

private val QUIZ_STEPS = listOf(
    QuizStep(
        ru = "Есть ли зуд?",
        en = "Pruritus severity?",
        options = listOf("Нет", "Слабый", "Умеренный", "Сильный / невыносимый"),
        weights = mapOf(
            "Нет" to mapOf(),
            "Слабый" to mapOf("acne" to 1, "rosacea" to 1),
            "Умеренный" to mapOf("atopic_dermatitis" to 2, "contact_dermatitis" to 2, "fungal" to 2),
            "Сильный / невыносимый" to mapOf("urticaria" to 4, "atopic_dermatitis" to 4, "contact_dermatitis" to 3, "psoriasis" to 2)
        )
    ),
    QuizStep(
        ru = "Есть ли боль или жжение?",
        en = "Pain or burning sensation?",
        options = listOf("Нет", "Лёгкое жжение", "Умеренная боль", "Сильная боль"),
        weights = mapOf(
            "Нет" to mapOf(),
            "Лёгкое жжение" to mapOf("rosacea" to 2, "contact_dermatitis" to 1),
            "Умеренная боль" to mapOf("acne" to 2, "atopic_dermatitis" to 1),
            "Сильная боль" to mapOf("acne" to 3, "contact_dermatitis" to 2)
        )
    ),
    QuizStep(
        ru = "Есть ли гной или выделения?",
        en = "Purulent discharge?",
        options = listOf("Нет", "Небольшое количество", "Значительное количество"),
        weights = mapOf(
            "Нет" to mapOf(),
            "Небольшое количество" to mapOf("acne" to 2, "rosacea" to 1),
            "Значительное количество" to mapOf("acne" to 4)
        )
    ),
    QuizStep(
        ru = "Где расположены высыпания?",
        en = "Lesion location / distribution?",
        options = listOf("Лицо", "Туловище", "Руки / Ноги", "Волосистая часть головы", "Несколько зон"),
        weights = mapOf(
            "Лицо" to mapOf("acne" to 3, "rosacea" to 4, "contact_dermatitis" to 1),
            "Туловище" to mapOf("psoriasis" to 2, "atopic_dermatitis" to 2, "urticaria" to 1),
            "Руки / Ноги" to mapOf("psoriasis" to 3, "atopic_dermatitis" to 2, "contact_dermatitis" to 2, "fungal" to 2),
            "Волосистая часть головы" to mapOf("psoriasis" to 3, "fungal" to 2),
            "Несколько зон" to mapOf("atopic_dermatitis" to 3, "psoriasis" to 2, "urticaria" to 2)
        )
    ),
    QuizStep(
        ru = "Как давно появились симптомы?",
        en = "Duration of symptoms?",
        options = listOf("Несколько часов", "2–7 дней", "1–4 недели", "Более месяца / постоянно"),
        weights = mapOf(
            "Несколько часов" to mapOf("urticaria" to 4, "contact_dermatitis" to 2),
            "2–7 дней" to mapOf("contact_dermatitis" to 2, "acne" to 1),
            "1–4 недели" to mapOf("acne" to 2, "atopic_dermatitis" to 1),
            "Более месяца / постоянно" to mapOf("psoriasis" to 4, "atopic_dermatitis" to 4, "rosacea" to 3, "fungal" to 2)
        )
    ),
    QuizStep(
        ru = "Были похожие случаи раньше?",
        en = "Previous similar episodes?",
        options = listOf("Нет, впервые", "Да, периодически", "Да, постоянно рецидивирует"),
        weights = mapOf(
            "Нет, впервые" to mapOf("urticaria" to 1, "contact_dermatitis" to 1),
            "Да, периодически" to mapOf("atopic_dermatitis" to 2, "urticaria" to 2),
            "Да, постоянно рецидивирует" to mapOf("psoriasis" to 3, "rosacea" to 3, "atopic_dermatitis" to 3)
        )
    )
)

private val RED_FLAGS = listOf(
    "Быстро растёт или распространяется",
    "Кровоточит без травмы",
    "Сильная боль, не стихающая",
    "Температура тела выше 38°С",
    "Онемение или потеря чувствительности",
    "Асимметрия и неровные края образования",
    "Более 3 оттенков цвета в одном очаге",
    "Размер пятна более 6 мм"
)

// ── Design tokens ─────────────────────────────────────────────────────────────

private val HeaderGradient = Brush.verticalGradient(
    listOf(Color(0xFF0D47A1), Color(0xFF1565C0), Color(0xFF1976D2))
)
private val TealAccent = Color(0xFF90CAF9)
private val SurfaceCard = Color(0xFFF5F7FA)

// ── Analysis Logic ────────────────────────────────────────────────────────────

private fun analyzeAll(
    symptomIds: Set<String>,
    quizAnswers: Map<Int, String>
): List<Pair<DermDisease, Int>> {
    val scores = mutableMapOf<String, Int>()
    symptomIds.forEach { id ->
        SYMPTOMS.find { it.id == id }?.weights?.forEach { (dId, w) ->
            scores[dId] = (scores[dId] ?: 0) + w
        }
    }
    quizAnswers.forEach { (stepIdx, answer) ->
        QUIZ_STEPS.getOrNull(stepIdx)?.weights?.get(answer)?.forEach { (dId, w) ->
            scores[dId] = (scores[dId] ?: 0) + w
        }
    }
    val maxScore = scores.values.maxOrNull()?.takeIf { it > 0 } ?: return emptyList()
    return DISEASES
        .filter { (scores[it.id] ?: 0) > 0 }
        .map { disease ->
            val pct = ((scores[disease.id]!! * 100.0) / maxScore).toInt().coerceIn(15, 92)
            disease to pct
        }
        .sortedByDescending { it.second }
        .take(4)
}

private fun generateTips(symptomIds: Set<String>, quizAnswers: Map<Int, String>): List<String> {
    val tips = mutableListOf<String>()
    val itching = quizAnswers[0] in listOf("Умеренный", "Сильный / невыносимый")
    val pus = quizAnswers[2] in listOf("Небольшое количество", "Значительное количество")
    val pain = quizAnswers[1] in listOf("Умеренная боль", "Сильная боль")
    val longDuration = quizAnswers[4] in listOf("1–4 недели", "Более месяца / постоянно")
    val chronic = quizAnswers[5] == "Да, постоянно рецидивирует"

    if (itching && symptomIds.any { it in listOf("red_spots", "flush", "wheals") })
        tips.add("Зуд + покраснение → чаще аллергия или атопический дерматит")
    if (pain && pus)
        tips.add("Боль + гной → возможна бактериальная инфекция, нужна консультация")
    if (longDuration && symptomIds.any { it in listOf("silver_scales", "dry_flaking") })
        tips.add("Длительное шелушение → рассмотрите псориаз или грибковую инфекцию")
    if (symptomIds.contains("wheals") && !longDuration)
        tips.add("Внезапные волдыри → характерно для крапивницы, нужен антигистамин")
    if (symptomIds.contains("ring_shape"))
        tips.add("Кольцевидный очаг → типичный признак грибкового поражения кожи")
    if (symptomIds.contains("comedones") || (symptomIds.contains("pustules") && quizAnswers[3] == "Лицо"))
        tips.add("Комедоны + гнойники на лице → вероятно акне вульгарис")
    if (chronic && symptomIds.contains("silver_scales"))
        tips.add("Хронический рецидив + серебристые чешуйки → псориаз требует исключения")

    return tips
}

// ── Main Screen ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SymptomCheckerScreen(
    navController: NavHostController,
    viewModel: SymptomCheckerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(0) }
    var selectedSymptoms by remember { mutableStateOf(setOf<String>()) }
    var expandedCategory by remember { mutableStateOf<MorphCategory?>(null) }
    var quizAnswers by remember { mutableStateOf(mapOf<Int, String>()) }
    var selectedRedFlags by remember { mutableStateOf(setOf<Int>()) }
    var showResults by remember { mutableStateOf(false) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(listOf<Pair<DermDisease, Int>>()) }
    var tips by remember { mutableStateOf(listOf<String>()) }

    val canAnalyze = selectedSymptoms.isNotEmpty() || quizAnswers.size >= 2
    val hasUrgentFlag = selectedRedFlags.isNotEmpty()

    LaunchedEffect(isAnalyzing) {
        if (isAnalyzing) {
            delay(1400)
            results = analyzeAll(selectedSymptoms, quizAnswers)
            tips = generateTips(selectedSymptoms, quizAnswers)
            isAnalyzing = false
            showResults = true
        }
    }

    Scaffold(
        topBar = {
            BeautifulTopBar(
                showResults = showResults,
                symptomCount = selectedSymptoms.size,
                answerCount = quizAnswers.size,
                onBack = {
                    if (showResults) showResults = false
                    else navController.navigate("home") { popUpTo("home") { inclusive = false } }
                }
            )
        },
        bottomBar = { MedAIBottomNavBar(navController) },
        containerColor = Color(0xFFF5F7FA)
    ) { padding ->
        AnimatedContent(
            targetState = showResults,
            transitionSpec = {
                slideInHorizontally(tween(350)) { it / 3 } + fadeIn(tween(350)) togetherWith
                        slideOutHorizontally(tween(350)) { -it / 3 } + fadeOut(tween(350))
            },
            label = "screen_content"
        ) { inResults ->
            if (inResults) {
                ResultsSection(
                    results = results,
                    tips = tips,
                    redFlags = selectedRedFlags,
                    modifier = Modifier.padding(padding),
                    onSave = {
                        val symptomsJson = Gson().toJson(selectedSymptoms.map { id ->
                            val sym = SYMPTOMS.firstOrNull { it.id == id }
                            mapOf("id" to id, "ru" to (sym?.ru ?: id))
                        })
                        val diagnosisJson = Gson().toJson(results.map {
                            mapOf(
                                "id" to it.first.id,
                                "ru" to it.first.ru,
                                "pct" to it.second,
                                "icd" to it.first.icd,
                                "desc" to it.first.desc,
                                "specialist" to it.first.specialist,
                                "urgency" to it.first.urgency.label,
                                "recs" to it.first.recs
                            )
                        })
                        viewModel.save(SymptomCheck(symptoms = symptomsJson, diagnosisJson = diagnosisJson))
                        Toast.makeText(context, "Анализ успешно сохранён", Toast.LENGTH_SHORT).show()
                    },
                    onReset = {
                        showResults = false
                        selectedSymptoms = emptySet()
                        quizAnswers = emptyMap()
                        selectedRedFlags = emptySet()
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    item {
                        BeautifulTabRow(
                            selectedTab = selectedTab,
                            onTabSelected = { selectedTab = it }
                        )
                    }

                    if (selectedTab == 0) {
                        item {
                            SectionLabel(
                                text = "Выберите морфологические элементы, которые вы наблюдаете",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        items(MorphCategory.entries.toTypedArray()) { category ->
                            val isExpanded = expandedCategory == category
                            val catSymptoms = SYMPTOMS.filter { it.category == category }
                            val selectedCount = catSymptoms.count { selectedSymptoms.contains(it.id) }
                            CategoryCard(
                                category = category,
                                symptoms = catSymptoms,
                                selectedSymptoms = selectedSymptoms,
                                isExpanded = isExpanded,
                                selectedCount = selectedCount,
                                onToggle = { expandedCategory = if (isExpanded) null else category },
                                onSymptomToggle = { id ->
                                    selectedSymptoms = if (selectedSymptoms.contains(id))
                                        selectedSymptoms - id else selectedSymptoms + id
                                },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (selectedTab == 1) {
                        item {
                            SectionLabel(
                                text = "Ответьте на вопросы для более точного анализа",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        item {
                            QuizProgressBar(
                                answered = quizAnswers.size,
                                total = QUIZ_STEPS.size,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                        itemsIndexed(QUIZ_STEPS) { idx, step ->
                            QuizStepCard(
                                stepIndex = idx,
                                step = step,
                                selectedAnswer = quizAnswers[idx],
                                totalSteps = QUIZ_STEPS.size,
                                onAnswer = { answer -> quizAnswers = quizAnswers + (idx to answer) },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                            )
                        }
                    }

                    item {
                        RedFlagCard(
                            selectedFlags = selectedRedFlags,
                            onToggle = { idx ->
                                selectedRedFlags = if (selectedRedFlags.contains(idx))
                                    selectedRedFlags - idx else selectedRedFlags + idx
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    if (hasUrgentFlag) {
                        item { UrgentWarningCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                    }

                    if (canAnalyze || hasUrgentFlag) {
                        item {
                            GradientAnalyzeButton(
                                isAnalyzing = isAnalyzing,
                                onClick = { isAnalyzing = true },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Beautiful Top Bar ─────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BeautifulTopBar(
    showResults: Boolean,
    symptomCount: Int,
    answerCount: Int,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(HeaderGradient)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, "Назад", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (showResults) "Результаты анализа" else "Дерматолог-ассистент",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Text(
                        "Анализ симптомов кожи",
                        fontSize = 12.sp,
                        color = TealAccent
                    )
                }
            }

            if (!showResults && (symptomCount > 0 || answerCount > 0)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (symptomCount > 0) {
                        StatPill(label = "Симптомов", value = "$symptomCount")
                    }
                    if (answerCount > 0) {
                        StatPill(label = "Ответов", value = "$answerCount / ${QUIZ_STEPS.size}")
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.18f))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(label, fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(TealAccent)
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(value, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

// ── Section Label ─────────────────────────────────────────────────────────────

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = Color(0xFF546E7A),
        fontWeight = FontWeight.Medium
    )
}


// ── Beautiful Tab Row ─────────────────────────────────────────────────────────

@Composable
private fun BeautifulTabRow(selectedTab: Int, onTabSelected: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White),
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        listOf(
            Icons.Default.Category to "Тип элемента",
            Icons.Default.QuestionAnswer to "Опрос"
        ).forEachIndexed { idx, (icon, label) ->
            val selected = selectedTab == idx
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) Brush.horizontalGradient(
                            listOf(Color(0xFF1565C0), Color(0xFF1976D2))
                        ) else Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.Transparent)
                        )
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onTabSelected(idx) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        icon, null,
                        tint = if (selected) Color.White else Color(0xFF78909C),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) Color.White else Color(0xFF78909C)
                    )
                }
            }
        }
    }
}

// ── Quiz Progress Bar ─────────────────────────────────────────────────────────

@Composable
private fun QuizProgressBar(answered: Int, total: Int, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(
        targetValue = if (total > 0) answered / total.toFloat() else 0f,
        animationSpec = tween(500),
        label = "quiz_progress"
    )
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Прогресс опроса", fontSize = 12.sp, color = Color(0xFF546E7A), fontWeight = FontWeight.Medium)
            Text("$answered / $total", fontSize = 12.sp, color = Color(0xFF1565C0), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFFE3F2FD))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF1565C0), Color(0xFF42A5F5)))
                    )
            )
        }
    }
}

// ── Category Card ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryCard(
    category: MorphCategory,
    symptoms: List<SkinSymptom>,
    selectedSymptoms: Set<String>,
    isExpanded: Boolean,
    selectedCount: Int,
    onToggle: () -> Unit,
    onSymptomToggle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val catColor = Color(category.colorHex)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(if (isExpanded) 8.dp else 2.dp, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        onClick = onToggle
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Colored accent icon box
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(catColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(category.symbol, fontSize = 22.sp, color = catColor)
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        category.ruLabel,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color(0xFF1565C0)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        category.description,
                        fontSize = 12.sp,
                        color = Color(0xFF78909C)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    if (selectedCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(catColor)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("$selectedCount", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    Icon(
                        if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        null,
                        tint = catColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Left accent bar at bottom of header
            if (isExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(listOf(catColor, catColor.copy(alpha = 0f)))
                        )
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(tween(300)) + fadeIn(tween(300)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(200))
            ) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp)
                ) {
                    symptoms.forEach { symptom ->
                        val isSelected = selectedSymptoms.contains(symptom.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) catColor.copy(alpha = 0.08f) else Color(0xFFF0F4FF)
                                )
                                .clickable { onSymptomToggle(symptom.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) catColor else Color(0xFFE3F2FD)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    symptom.ru,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) catColor else Color(0xFF37474F)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Quiz Step Card ────────────────────────────────────────────────────────────

@Composable
private fun QuizStepCard(
    stepIndex: Int,
    step: QuizStep,
    selectedAnswer: String?,
    totalSteps: Int,
    onAnswer: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val answered = selectedAnswer != null
    val accentColor = Color(0xFF1565C0)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(if (answered) 4.dp else 1.dp, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (answered)
                                Brush.radialGradient(listOf(Color(0xFF42A5F5), Color(0xFF1565C0)))
                            else
                                Brush.radialGradient(listOf(Color(0xFFE3F2FD), Color(0xFFE3F2FD)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (answered) {
                        Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    } else {
                        Text(
                            "${stepIndex + 1}",
                            fontSize = 13.sp,
                            color = Color(0xFF78909C),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        step.ru,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color(0xFF1565C0)
                    )
                }
                Text(
                    "${stepIndex + 1}/$totalSteps",
                    fontSize = 11.sp,
                    color = Color(0xFFB0BEC5),
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(12.dp))

            step.options.forEach { option ->
                val isSelected = selectedAnswer == option
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected)
                                Brush.horizontalGradient(listOf(Color(0xFF1565C0).copy(alpha = 0.1f), Color(0xFF42A5F5).copy(alpha = 0.08f)))
                            else Brush.horizontalGradient(listOf(Color(0xFFF0F4FF), Color(0xFFF0F4FF)))
                        )
                        .clickable { onAnswer(option) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) Color.Transparent
                                    else Color.Transparent
                                )
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onAnswer(option) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = accentColor,
                                    unselectedColor = Color(0xFFCFD8DC)
                                ),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        option,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) accentColor else Color(0xFF37474F),
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Icon(
                            Icons.Default.CheckCircle, null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

// ── Red Flag Card ─────────────────────────────────────────────────────────────

@Composable
private fun RedFlagCard(
    selectedFlags: Set<Int>,
    onToggle: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val warningRed = Color(0xFFE53935)
    val selectedCount = selectedFlags.size

    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            // Header with gradient
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFFB71C1C), Color(0xFFE53935)))
                    )
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Warning, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Тревожные симптомы", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                        Text("Отметьте всё, что присутствует", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                    if (selectedCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("$selectedCount", fontSize = 13.sp, color = warningRed, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                RED_FLAGS.forEachIndexed { idx, flag ->
                    val isChecked = selectedFlags.contains(idx)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isChecked) warningRed.copy(alpha = 0.07f) else Color.Transparent)
                            .clickable { onToggle(idx) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { onToggle(idx) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = warningRed,
                                uncheckedColor = Color(0xFFB0BEC5)
                            )
                        )
                        Text(
                            flag,
                            fontSize = 13.sp,
                            color = if (isChecked) warningRed else Color(0xFF37474F),
                            fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

// ── Urgent Warning Card ───────────────────────────────────────────────────────

@Composable
private fun UrgentWarningCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFB71C1C))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.LocalHospital, null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Срочно обратитесь к врачу!", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Выявленные симптомы требуют немедленной медицинской консультации.",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

// ── Gradient Analyze Button ───────────────────────────────────────────────────

@Composable
private fun GradientAnalyzeButton(
    isAnalyzing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (!isAnalyzing)
                    Brush.horizontalGradient(listOf(Color(0xFF1565C0), Color(0xFF1565C0), Color(0xFF42A5F5)))
                else
                    Brush.horizontalGradient(listOf(Color(0xFF78909C), Color(0xFF78909C)))
            )
            .clickable(enabled = !isAnalyzing) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isAnalyzing) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp
                )
                Spacer(Modifier.width(12.dp))
                Text("Анализирую симптомы...", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            } else {
                Icon(Icons.Default.Biotech, null, tint = Color.White, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Анализировать симптомы", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

// ── Results Section ───────────────────────────────────────────────────────────

@Composable
private fun ResultsSection(
    results: List<Pair<DermDisease, Int>>,
    tips: List<String>,
    redFlags: Set<Int>,
    modifier: Modifier = Modifier,
    onSave: () -> Unit,
    onReset: () -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (redFlags.isNotEmpty()) {
            item { UrgentWarningCard() }
        }

        if (tips.isNotEmpty()) {
            item { SmartTipsCard(tips = tips) }
        }

        if (results.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(2.dp, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE3F2FD)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Info, null, tint = Color(0xFF1565C0), modifier = Modifier.size(36.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Недостаточно данных", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFF1565C0))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Выберите больше симптомов или ответьте на вопросы опроса для точного анализа.",
                            textAlign = TextAlign.Center,
                            fontSize = 13.sp,
                            color = Color(0xFF78909C)
                        )
                    }
                }
            }
        }

        items(results) { (disease, probability) ->
            DiseaseResultCard(disease = disease, probability = probability)
        }

        item { GeneralRecommendationsCard() }

        item {
            var isSaved by remember { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSaved) Color(0xFFE8F5E9) else Color.White)
                        .clickable(enabled = !isSaved) {
                            onSave()
                            isSaved = true
                        }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (isSaved) Icons.Default.Check else Icons.Default.Save,
                            null,
                            tint = if (isSaved) Color(0xFF4CAF50) else Color(0xFF1565C0)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isSaved) "Анализ сохранён" else "Сохранить анализ",
                            color = if (isSaved) Color(0xFF4CAF50) else Color(0xFF1565C0),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .clickable { onReset() }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Refresh, null, tint = Color(0xFF1565C0))
                        Spacer(Modifier.width(8.dp))
                        Text("Начать новый анализ", color = Color(0xFF1565C0), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

// ── Smart Tips Card ───────────────────────────────────────────────────────────

@Composable
private fun SmartTipsCard(tips: List<String>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF1565C0), Color(0xFF42A5F5))))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Lightbulb, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("Клинические подсказки", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                }
            }
            Column(modifier = Modifier.padding(14.dp)) {
                tips.forEachIndexed { idx, tip ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFF0F4FF))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1565C0)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${idx + 1}", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(tip, fontSize = 13.sp, color = Color(0xFF37474F), modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

// ── Disease Result Card ───────────────────────────────────────────────────────

@Composable
private fun DiseaseResultCard(disease: DermDisease, probability: Int) {
    val diseaseColor = Color(disease.colorHex)
    val urgencyColor = Color(disease.urgency.colorHex)
    var expanded by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = probability / 100f,
        animationSpec = tween(900),
        label = "progress_${disease.id}"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Brush.horizontalGradient(listOf(diseaseColor, diseaseColor.copy(alpha = 0.3f))))
            )

            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            disease.ru,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Color(0xFF1565C0)
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Person, null, tint = Color(0xFF78909C), modifier = Modifier.size(14.dp))
                            Text(disease.specialist, fontSize = 12.sp, color = Color(0xFF78909C))
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFE3F2FD))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(disease.icd, fontSize = 11.sp, color = Color(0xFF1565C0), fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "$probability%",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 28.sp,
                            color = diseaseColor
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(urgencyColor.copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(disease.urgency.label, fontSize = 11.sp, color = urgencyColor, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(diseaseColor.copy(alpha = 0.1f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.horizontalGradient(listOf(diseaseColor.copy(alpha = 0.6f), diseaseColor)))
                    )
                }

                Spacer(Modifier.height(12.dp))
                // Простое описание — для всех
                Text(
                    disease.desc,
                    fontSize = 13.sp,
                    color = Color(0xFF546E7A),
                    lineHeight = 20.sp
                )

                Spacer(Modifier.height(10.dp))
                // Клиническое описание — всегда видно, можно свернуть
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF0F4FF))
                        .clickable { expanded = !expanded }
                        .padding(12.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.School, null, tint = Color(0xFF1565C0), modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Клиническое описание",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1565C0),
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                null,
                                tint = Color(0xFF1565C0),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        AnimatedVisibility(visible = expanded) {
                            Column {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    disease.descPro,
                                    fontSize = 12.sp,
                                    color = Color(0xFF37474F),
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }

                if (disease.recs.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(diseaseColor.copy(alpha = 0.05f))
                            .padding(12.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.TaskAlt, null, tint = diseaseColor, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Рекомендации", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = diseaseColor)
                            }
                            Spacer(Modifier.height(6.dp))
                            disease.recs.forEach { rec ->
                                Row(
                                    modifier = Modifier.padding(top = 4.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 5.dp)
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(diseaseColor)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(rec, fontSize = 12.sp, color = Color(0xFF37474F))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── General Recommendations Card ──────────────────────────────────────────────

@Composable
private fun GeneralRecommendationsCard() {
    val items = listOf(
        Icons.Default.WaterDrop to "Регулярно увлажняйте кожу мягкими эмолентами",
        Icons.Default.DoNotTouch to "Не трогайте и не расчёсывайте поражённый участок",
        Icons.Default.CleanHands to "Используйте мягкие средства без отдушек и спирта",
        Icons.Default.WbSunny to "Защищайте кожу от солнца (SPF 30+ каждый день)",
        Icons.Default.Soap to "Соблюдайте гигиену рук и поражённой зоны"
    )
    val accentColor = Color(0xFF42A5F5)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF1565C0), Color(0xFF42A5F5))))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.HealthAndSafety, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("Общие рекомендации", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                }
            }

            Column(modifier = Modifier.padding(14.dp)) {
                items.forEachIndexed { idx, (icon, text) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (idx % 2 == 0) Color(0xFFF0F4FF) else Color.White)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, null, tint = accentColor, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(text, fontSize = 13.sp, color = Color(0xFF37474F))
                    }
                }

                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFFF8E1))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text("⚠️", fontSize = 16.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Данный анализ носит информационный характер и не заменяет консультацию врача. Для точной диагностики обратитесь к дерматологу.",
                            fontSize = 11.sp,
                            color = Color(0xFF795548),
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }
    }
}
