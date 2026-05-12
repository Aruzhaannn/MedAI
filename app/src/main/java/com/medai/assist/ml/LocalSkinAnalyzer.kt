package com.medai.assist.ml

import com.medai.assist.data.model.*

object LocalSkinAnalyzer {

    private val acneCodes = setOf("acne", "papules", "pustules", "nodules", "cysts", "acne_vulgaris", "inflammatory")

    fun analyzeSkinDetections(
        detections: List<Detection>,
        skinType: String?,
        gender: String?,
        age: Int?
    ): AnalysisResult {
        if (detections.isEmpty()) {
            return AnalysisResult(
                explanation = "Кожных проблем не обнаружено. Кожа выглядит здоровой.",
                skinScore = 92
            )
        }

        val acneDetections = detections.filter { it.diseaseInfo.code in acneCodes }
        val hasBlackheads = detections.any { it.diseaseInfo.code == "blackheads" }
        val hasWhiteheads = detections.any { it.diseaseInfo.code == "whiteheads" }
        val hasAnyAcne = acneDetections.isNotEmpty() || hasBlackheads || hasWhiteheads
        val hasPapules = detections.any { it.diseaseInfo.code == "papules" }
        val hasPustules = detections.any { it.diseaseInfo.code == "pustules" }
        val hasCysts = detections.any { it.diseaseInfo.code == "cysts" }

        val acneType = when {
            hasCysts -> "кистозное"
            hasPapules && hasPustules && (hasBlackheads || hasWhiteheads) -> "смешанное"
            hasPapules && hasPustules -> "папуло-пустулёзное"
            hasPapules -> "папулёзное"
            hasPustules -> "пустулёзное"
            hasBlackheads && hasWhiteheads -> "комедональное смешанное"
            hasBlackheads -> "с открытыми комедонами"
            hasWhiteheads -> "с закрытыми комедонами"
            acneDetections.isNotEmpty() -> "воспалительное"
            else -> ""
        }

        val acneConfs = (acneDetections + detections.filter { it.diseaseInfo.code in setOf("blackheads", "whiteheads") })
        val maxAcneConf = acneConfs.maxOfOrNull { it.confidence } ?: 0f
        val acneSev = when {
            hasCysts || maxAcneConf >= 0.75f -> "тяжёлая"
            maxAcneConf >= 0.50f -> "средняя"
            maxAcneConf > 0f -> "лёгкая"
            else -> ""
        }

        val base = (maxAcneConf * 10).toInt().coerceIn(1, 10)
        val papulesCount  = if (hasPapules)    base.coerceIn(1, 8) else 0
        val pustulesCount = if (hasPustules)   (base / 2).coerceIn(1, 5) else 0
        val blackheadsCount = if (hasBlackheads) (base + 2).coerceIn(2, 12) else 0
        val whiteheadsCount = if (hasWhiteheads) base.coerceIn(1, 8) else 0
        val cysticCount   = if (hasCysts)      (base / 3).coerceIn(1, 3) else 0

        val acneResult = if (hasAnyAcne) AcneAnalysis(
            type = acneType,
            severity = acneSev,
            compedones_count = blackheadsCount + whiteheadsCount,
            inflammatoryCount = papulesCount + pustulesCount + cysticCount,
            details = AcneDetails(
                papules = papulesCount,
                pustules = pustulesCount,
                blackheads = blackheadsCount,
                whiteheads = whiteheadsCount,
                cystic = cysticCount
            )
        ) else AcneAnalysis()

        // Zone mapping
        val byZone = detections.groupBy { det ->
            val cy = (det.top + det.bottom) / 2f
            val cx = (det.left + det.right) / 2f
            when {
                cy < 0.33f -> "forehead"
                cy > 0.67f -> "chin"
                cy in 0.33f..0.67f && cx in 0.38f..0.62f -> "nose"
                cx < 0.5f -> "left_cheek"
                else -> "right_cheek"
            }
        }

        fun cause(zone: String): String = when (zone) {
            "forehead"   -> "стресс, гормоны, жирность Т-зоны"
            "chin"       -> "гормональный дисбаланс"
            "nose"       -> "расширенные поры, избыток сала"
            else         -> "гигиена, телефон, подушка, экология"
        }

        val zones = ZonesResult(
            forehead  = byZone["forehead"]?.let   { ZoneDetail(true, cause("forehead"))   } ?: ZoneDetail(),
            leftCheek = byZone["left_cheek"]?.let { ZoneDetail(true, cause("left_cheek")) } ?: ZoneDetail(),
            rightCheek= byZone["right_cheek"]?.let{ ZoneDetail(true, cause("right_cheek"))} ?: ZoneDetail(),
            nose      = byZone["nose"]?.let       { ZoneDetail(true, cause("nose"))        } ?: ZoneDetail(),
            chin      = byZone["chin"]?.let       { ZoneDetail(true, cause("chin"))        } ?: ZoneDetail()
        )

        val maxConf    = detections.maxOf { it.confidence }
        val totalCount = detections.size
        val overallSev = when {
            maxConf >= 0.75f || totalCount >= 6 || hasCysts -> "severe"
            maxConf >= 0.50f || totalCount >= 3              -> "moderate"
            else                                             -> "mild"
        }

        val skinScore = (100 - (maxConf * 50).toInt() - totalCount * 3).coerceIn(30, 92)

        val otherIssues = detections
            .filter { it.diseaseInfo.code !in acneCodes + setOf("blackheads", "whiteheads") }
            .map { it.diseaseInfo.name }.distinct()

        val condNames = detections.map { it.diseaseInfo.name }.distinct()
        val explanation = buildString {
            append("Обнаружены: ${condNames.joinToString(", ")}. ")
            if (hasAnyAcne && acneType.isNotEmpty()) append("Тип акне: $acneType. ")
            append("Степень: ${when(overallSev) { "severe" -> "тяжёлая" "moderate" -> "средняя" else -> "лёгкая" }}. ")
            if (skinScore < 60) append("Рекомендуется консультация дерматолога.")
            else append("Регулярный домашний уход улучшит состояние кожи.")
        }

        val conditionNames = detections.map { it.diseaseInfo.name }
        val recommendations = RoutineRecommendations(
            morningRoutine = buildMorningSteps(conditionNames, skinType),
            eveningRoutine = buildEveningSteps(conditionNames, skinType),
            avoid          = buildAvoidList(conditionNames, skinType)
        )

        return AnalysisResult(
            acne         = acneResult,
            zones        = zones,
            severity     = overallSev,
            skinScore    = skinScore,
            otherIssues  = otherIssues,
            explanation  = explanation,
            recommendations = recommendations,
            seeDoctor    = overallSev == "severe" || cysticCount > 0
        )
    }

    fun explainDetections(detectionResult: DetectionResult): XaiResult {
        val w = detectionResult.imageWidth.takeIf  { it > 0 } ?: 1
        val h = detectionResult.imageHeight.takeIf { it > 0 } ?: 1

        val xaiDets = detectionResult.detections.map { det ->
            val x1 = (det.left   * w).toInt()
            val y1 = (det.top    * h).toInt()
            val x2 = (det.right  * w).toInt()
            val y2 = (det.bottom * h).toInt()

            val padX = ((x2 - x1) * 0.15f).toInt().coerceAtLeast(2)
            val padY = ((y2 - y1) * 0.15f).toInt().coerceAtLeast(2)
            val focusArea = listOf(
                (x1 + padX).coerceAtLeast(0),
                (y1 + padY).coerceAtLeast(0),
                (x2 - padX).coerceAtMost(w),
                (y2 - padY).coerceAtMost(h)
            )
            val intensity = when {
                det.confidence > 0.75f -> "high"
                det.confidence >= 0.50f -> "medium"
                else -> "low"
            }

            XaiDetection(
                label       = det.diseaseInfo.name,
                subtype     = subtypeFor(det.diseaseInfo.code),
                confidence  = det.confidence,
                bbox        = listOf(x1, y1, x2, y2),
                explanation = explanationFor(det.diseaseInfo.code, det.confidence),
                heatmap     = XaiHeatmap(focusArea, intensity)
            )
        }

        val summary = if (detectionResult.detections.isEmpty()) {
            "Кожных проблем не обнаружено."
        } else {
            val names   = detectionResult.detections.map { it.diseaseInfo.name }.distinct()
            val maxConf = (detectionResult.detections.maxOf { it.confidence } * 100).toInt()
            "Обнаружено ${detectionResult.detections.size} объект(ов): ${names.joinToString(", ")}. Максимальная уверенность модели: $maxConf%."
        }

        return XaiResult(xaiDets, summary)
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private fun subtypeFor(code: String): String = when (code) {
        "papules"       -> "папула (воспалённый узелок)"
        "pustules"      -> "пустула (гнойный прыщ)"
        "blackheads"    -> "открытый комедон"
        "whiteheads"    -> "закрытый комедон"
        "nodules"       -> "узловой элемент"
        "cysts"         -> "кистозный элемент"
        "dark_spots"    -> "гиперпигментация"
        "redness", "skin_redness" -> "эритема / воспаление"
        "acne"          -> "воспалительный элемент"
        "dry_skin"      -> "нарушение увлажнения"
        "oily_skin"     -> "гиперсеборея"
        "enlarged_pores"-> "расширенные поры"
        "eyebags"       -> "периорбитальный отёк"
        "wrinkles"      -> "возрастные изменения"
        else            -> "кожное изменение"
    }

    private fun explanationFor(code: String, confidence: Float): String {
        val pct = (confidence * 100).toInt()
        return when (code) {
            "papules"    -> "Воспалённый узелок определён по характерному покраснению и приподнятости над кожей. Уверенность $pct%."
            "pustules"   -> "Пустула выявлена по видимому белому/жёлтому содержимому в центре с воспалённым ободком. Уверенность $pct%."
            "blackheads" -> "Открытый комедон определён по тёмной точке — окисленное сало в поре. Уверенность $pct%."
            "whiteheads" -> "Закрытый комедон — белый бугорок без воспаления, забитая пора под кожей. Уверенность $pct%."
            "cysts"      -> "Кистозный элемент выявлен по значительному размеру и глубине без явной головки. Уверенность $pct%."
            "nodules"    -> "Узловой элемент — крупный плотный узел в глубоких слоях кожи. Уверенность $pct%."
            "dark_spots" -> "Тёмное пятно выявлено по отличию пигментации от окружающей кожи. Уверенность $pct%."
            "redness", "skin_redness" -> "Покраснение определено по изменению цвета кожи — признак воспаления. Уверенность $pct%."
            "oily_skin"  -> "Жирность определена по характерному блеску и расширенным порам. Уверенность $pct%."
            "dry_skin"   -> "Сухость выявлена по матовости и неровной текстуре. Уверенность $pct%."
            "enlarged_pores" -> "Расширенные поры видны по зернистой текстуре, чаще в Т-зоне. Уверенность $pct%."
            "wrinkles"   -> "Морщины определены по линейным складкам, связанным с потерей эластичности. Уверенность $pct%."
            "eyebags"    -> "Мешки под глазами выявлены по припухлости в периорбитальной зоне. Уверенность $pct%."
            else         -> "Изменение кожи обнаружено по отклонению текстуры и цвета от нормы. Уверенность $pct%."
        }
    }

    private fun buildMorningSteps(conditions: List<String>, skinType: String?): List<String> {
        val steps = mutableListOf<String>()
        steps += when (skinType) {
            "Жирная"         -> "Умывание гелем с салициловой кислотой (1-2%)"
            "Сухая"          -> "Мягкое кремовое умывание без мыла"
            "Комбинированная"-> "Мягкий гель, Т-зона тщательнее"
            "Чувствительная" -> "Мицеллярная вода без трения"
            else             -> "Мягкое умывание гелем или пенкой"
        }
        val lower = conditions.map { it.lowercase() }
        if (lower.any { it.containsAny("акне", "прыщ", "комедон", "угр", "папул", "пустул") }) {
            steps += "Сыворотка с ниацинамидом (10%) или азелаиновой кислотой"
        }
        if (lower.any { it.containsAny("пятн", "пигмент", "тёмн") }) {
            steps += "Витамин С сыворотка (10-20%) до крема"
        }
        if (lower.any { it.containsAny("мешк", "отёк") }) {
            steps += "Охлаждённый роллер или патчи под глаза с кофеином"
        }
        steps += when (skinType) {
            "Жирная"         -> "Лёгкий гель-крем oil-free + SPF 30-50"
            "Сухая"          -> "Питательный крем с церамидами + SPF 30"
            "Чувствительная" -> "Минеральный SPF 30+ без ароматизаторов"
            else             -> "Увлажняющий крем + SPF 30"
        }
        return steps
    }

    private fun buildEveningSteps(conditions: List<String>, skinType: String?): List<String> {
        val steps = mutableListOf<String>()
        steps += when (skinType) {
            "Жирная"         -> "Двойное очищение: мицеллярная вода → гель с BHA"
            "Сухая"          -> "Масло или бальзам, затем мягкая пенка"
            "Чувствительная" -> "Мицеллярная вода без спирта"
            else             -> "Двойное очищение"
        }
        val lower = conditions.map { it.lowercase() }
        if (lower.any { it.containsAny("акне", "чёрн", "поры", "папул", "пустул") }) {
            steps += when (skinType) {
                "Жирная", "Комбинированная" -> "BHA/AHA кислоты 2-3 раза в неделю, в остальные дни — ниацинамид"
                "Сухая"                     -> "Молочная кислота (AHA) 1-2 раза в неделю"
                "Чувствительная"            -> "ПНА-кислота 1 раз в неделю"
                else                        -> "Кислотный тонер 2 раза в неделю"
            }
        }
        if (lower.any { it.containsAny("пятн", "морщин", "постакне") }) {
            steps += "Ретинол 0.025-0.1% (2-3 раза в неделю)"
        }
        if (lower.any { it.containsAny("сух", "морщин") }) {
            steps += "Масло-уход или ночной крем с церамидами и пептидами"
        }
        steps += when (skinType) {
            "Жирная"         -> "Лёгкий ночной гель-крем"
            "Сухая"          -> "Питательный ночной крем с церамидами"
            "Чувствительная" -> "Успокаивающий крем с центеллой или пантенолом"
            else             -> "Ночной увлажняющий крем"
        }
        return steps
    }

    private fun buildAvoidList(conditions: List<String>, skinType: String?): List<String> {
        val items = mutableListOf<String>()
        when (skinType) {
            "Жирная"         -> items += "Жирные кремы, кокосовое масло, тяжёлые основы под макияж"
            "Сухая"          -> items += "Мыло, SLS, горячая вода, долгий душ"
            "Чувствительная" -> items += "Отдушки, спирт, агрессивные скрабы"
        }
        val lower = conditions.map { it.lowercase() }
        if (lower.any { it.containsAny("акне", "прыщ", "папул", "пустул") }) {
            items += "Выдавливание прыщей (разносит инфекцию)"
            items += "Комедогенные ингредиенты: кокосовое масло, ланолин, минеральное масло"
        }
        if (lower.any { it.containsAny("пятн", "покрасне") }) {
            items += "Выход на солнце без SPF — пятна темнеют от UV"
        }
        items += "Прикосновения грязными руками к лицу"
        return items.distinct()
    }

    private fun String.containsAny(vararg keywords: String) = keywords.any { this.contains(it) }
}
