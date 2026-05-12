package com.medai.assist.ui.profile

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Environment
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.medai.assist.data.model.SkinAnalysis
import com.medai.assist.data.model.SymptomCheck
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PdfReportGenerator(private val context: Context) {

    private val pageWidth = 595
    private val pageHeight = 842
    private val marginLeft = 48f
    private val marginRight = 547f
    private val lineHeight = 20f

    private val paintTitle = Paint().apply {
        color = Color.parseColor("#1565C0")
        textSize = 18f
        isFakeBoldText = true
        isAntiAlias = true
    }
    private val paintHeader = Paint().apply {
        color = Color.parseColor("#1A1A2E")
        textSize = 13f
        isFakeBoldText = true
        isAntiAlias = true
    }
    private val paintBold = Paint().apply {
        color = Color.parseColor("#1A1A2E")
        textSize = 12f
        isFakeBoldText = true
        isAntiAlias = true
    }
    private val paintBody = Paint().apply {
        color = Color.parseColor("#424242")
        textSize = 12f
        isAntiAlias = true
    }
    private val paintSmall = Paint().apply {
        color = Color.parseColor("#757575")
        textSize = 10f
        isAntiAlias = true
    }
    private val paintBlue = Paint().apply {
        color = Color.parseColor("#1565C0")
        textSize = 12f
        isFakeBoldText = true
        isAntiAlias = true
    }
    private val paintGreen = Paint().apply {
        color = Color.parseColor("#2E7D32")
        textSize = 12f
        isAntiAlias = true
    }
    private val paintLine = Paint().apply {
        color = Color.parseColor("#E0E0E0")
        strokeWidth = 1f
        isAntiAlias = true
    }
    private val paintDisclaimer = Paint().apply {
        color = Color.parseColor("#E65100")
        textSize = 10f
        isAntiAlias = true
    }

    fun generate(symptoms: List<SymptomCheck>, skinAnalyses: List<SkinAnalysis>): File {
        val document = PdfDocument()
        val sdfDate = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        val sdfYear = SimpleDateFormat("yyyy", Locale.getDefault())

        val allEntries: List<Pair<String, Long>> =
            (symptoms.map { "symptom" to it.timestamp } + skinAnalyses.map { "skin" to it.timestamp })
                .sortedByDescending { it.second }
                .take(20)

        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = document.startPage(pageInfo)
        var canvas = page.canvas
        var y = 60f

        fun newPage() {
            document.finishPage(page)
            pageNum++
            pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            page = document.startPage(pageInfo)
            canvas = page.canvas
            y = 60f
        }

        fun checkSpace(needed: Float) {
            if (y + needed > pageHeight - 60f) newPage()
        }

        fun drawLine() {
            checkSpace(20f)
            canvas.drawLine(marginLeft, y, marginRight, y, paintLine)
            y += 12f
        }

        fun drawText(text: String, paint: Paint, indent: Float = 0f) {
            val maxWidth = (marginRight - marginLeft - indent).toInt()
            val words = text.split(" ")
            var line = ""
            for (word in words) {
                val test = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(test) > maxWidth) {
                    checkSpace(lineHeight)
                    canvas.drawText(line, marginLeft + indent, y, paint)
                    y += lineHeight
                    line = word
                } else {
                    line = test
                }
            }
            if (line.isNotEmpty()) {
                checkSpace(lineHeight)
                canvas.drawText(line, marginLeft + indent, y, paint)
                y += lineHeight
            }
        }

        fun drawKeyValue(key: String, value: String) {
            checkSpace(lineHeight)
            canvas.drawText(key, marginLeft, y, paintBold)
            val keyWidth = paintBold.measureText(key) + 6f
            canvas.drawText(value, marginLeft + keyWidth, y, paintBody)
            y += lineHeight
        }

        fun drawBullet(text: String, bulletPaint: Paint = paintBlue) {
            checkSpace(lineHeight)
            canvas.drawText("•", marginLeft + 4f, y, bulletPaint)
            drawText(text, paintBody, 16f)
        }

        // ── Cover header ──────────────────────────────────────────────────────
        canvas.drawText("MEDAI PRO DIAGNOSTICS", marginLeft, y, paintTitle)
        y += 26f
        canvas.drawText(
            "Отчёт сформирован: ${sdfDate.format(Date())}",
            marginLeft, y, paintSmall
        )
        y += 14f
        canvas.drawText(
            "Количество анализов в отчёте: ${allEntries.size} (последние 20)",
            marginLeft, y, paintSmall
        )
        y += 18f
        drawLine()
        y += 4f

        // ── Entries ───────────────────────────────────────────────────────────
        for ((type, ts) in allEntries) {
            if (type == "symptom") {
                val check = symptoms.first { it.timestamp == ts }
                val reportNum = "MDP-${sdfYear.format(Date(ts))}-${(ts % 1_000_000).toString().padStart(6, '0')}"
                val diagnoses = parseDiagnoses(check.diagnosisJson)
                val symptomNames = parseSymptomNames(check.symptoms)
                val top = diagnoses.firstOrNull()

                checkSpace(80f)
                canvas.drawText("АНАЛИЗ СИМПТОМОВ", marginLeft, y, paintHeader)
                y += lineHeight + 2f
                drawKeyValue("Номер отчёта:", reportNum)
                drawKeyValue("Дата:", sdfDate.format(Date(ts)))
                drawKeyValue("Пациент:", "Анонимный пациент")
                if (top?.specialist?.isNotBlank() == true)
                    drawKeyValue("Специалист:", top.specialist)
                y += 6f

                if (top != null) {
                    canvas.drawText(
                        "ДИАГНОЗ: ${top.ru.uppercase()}",
                        marginLeft, y, paintHeader
                    )
                    y += lineHeight
                    if (top.icd.isNotBlank()) {
                        canvas.drawText(top.icd, marginLeft, y, paintSmall)
                        y += lineHeight
                    }
                    drawKeyValue("Уверенность:", "${top.pct}%")
                    if (top.urgency.isNotBlank()) drawKeyValue("Срочность:", top.urgency)
                    if (top.desc.isNotBlank()) {
                        y += 4f
                        drawText(top.desc, paintBody)
                    }
                    y += 6f
                }

                if (symptomNames.isNotEmpty()) {
                    canvas.drawText("СИМПТОМЫ ПАЦИЕНТА:", marginLeft, y, paintBold)
                    y += lineHeight
                    symptomNames.forEach { s -> drawBullet(s) }
                    y += 4f
                }

                if (diagnoses.size > 1) {
                    canvas.drawText("ДРУГИЕ ВОЗМОЖНЫЕ ДИАГНОЗЫ:", marginLeft, y, paintBold)
                    y += lineHeight
                    diagnoses.drop(1).forEach { d -> drawBullet("${d.ru} — ${d.pct}%") }
                    y += 4f
                }

                if (top?.recs?.isNotEmpty() == true) {
                    canvas.drawText("РЕКОМЕНДАЦИИ:", marginLeft, y, paintBold)
                    y += lineHeight
                    top.recs.forEach { r -> drawBullet(r, paintGreen) }
                    y += 4f
                }

                checkSpace(30f)
                drawText(
                    "Данный анализ носит информационный характер и не заменяет консультацию врача.",
                    paintDisclaimer
                )
                y += 8f
                drawLine()
                y += 8f

            } else {
                val analysis = skinAnalyses.first { it.timestamp == ts }
                val reportNum = "MDP-${sdfYear.format(Date(ts))}-${(ts % 1_000_000).toString().padStart(6, '0')}"
                val pct = (analysis.confidence * 100).toInt()

                checkSpace(80f)
                canvas.drawText("АНАЛИЗ КОЖИ", marginLeft, y, paintHeader)
                y += lineHeight + 2f
                drawKeyValue("Номер отчёта:", reportNum)
                drawKeyValue("Дата:", sdfDate.format(Date(ts)))
                drawKeyValue("Пациент:", "Анонимный пациент")
                drawKeyValue("Специалист:", "Дерматолог")
                y += 6f

                canvas.drawText(
                    "ДИАГНОЗ: ${analysis.predictedDisease.uppercase()}",
                    marginLeft, y, paintHeader
                )
                y += lineHeight
                drawKeyValue("Уверенность:", "$pct%")
                if (analysis.severityLabel.isNotBlank()) drawKeyValue("Тяжесть:", analysis.severityLabel)
                if (analysis.skinType.isNotBlank()) drawKeyValue("Тип кожи:", analysis.skinType)
                if (analysis.age.isNotBlank()) drawKeyValue("Возраст:", analysis.age)
                if (analysis.gender.isNotBlank()) drawKeyValue("Пол:", analysis.gender)
                if (analysis.description.isNotBlank()) {
                    y += 4f
                    canvas.drawText("ОПИСАНИЕ:", marginLeft, y, paintBold)
                    y += lineHeight
                    drawText(analysis.description, paintBody)
                }
                y += 6f

                checkSpace(30f)
                drawText(
                    "Данный анализ носит информационный характер и не заменяет консультацию врача.",
                    paintDisclaimer
                )
                y += 8f
                drawLine()
                y += 8f
            }
        }

        if (allEntries.isEmpty()) {
            drawText("Сохранённые анализы отсутствуют.", paintBody)
        }

        document.finishPage(page)

        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: context.filesDir
        val file = File(dir, "MedAI_Report_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { document.writeTo(it) }
        document.close()
        return file
    }

    private data class DiagEntry(
        val ru: String, val pct: Int, val icd: String,
        val desc: String, val specialist: String,
        val urgency: String, val recs: List<String>
    )

    private fun parseDiagnoses(json: String): List<DiagEntry> = try {
        val type = object : TypeToken<List<Map<String, Any>>>() {}.type
        val list: List<Map<String, Any>> = Gson().fromJson(json, type)
        list.map { m ->
            @Suppress("UNCHECKED_CAST")
            DiagEntry(
                ru = m["ru"] as? String ?: "—",
                pct = (m["pct"] as? Double)?.toInt() ?: 0,
                icd = m["icd"] as? String ?: "",
                desc = m["desc"] as? String ?: "",
                specialist = m["specialist"] as? String ?: "",
                urgency = m["urgency"] as? String ?: "",
                recs = (m["recs"] as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            )
        }
    } catch (e: Exception) { emptyList() }

    private fun parseSymptomNames(json: String): List<String> = try {
        val type = object : TypeToken<List<Map<String, Any>>>() {}.type
        val list: List<Map<String, Any>> = Gson().fromJson(json, type)
        list.mapNotNull { it["ru"] as? String }
    } catch (e: Exception) { emptyList() }
}
