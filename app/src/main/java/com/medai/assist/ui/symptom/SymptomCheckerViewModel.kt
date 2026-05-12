package com.medai.assist.ui.symptom

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.medai.assist.data.firebase.FirebaseService
import com.medai.assist.data.model.SymptomCheck
import com.medai.assist.data.repository.SymptomCheckDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SymptomCheckerViewModel @Inject constructor(
    private val dao: SymptomCheckDao,
    private val firebaseService: FirebaseService
) : ViewModel() {

    fun save(check: SymptomCheck) = viewModelScope.launch {
        dao.insertCheck(check)
        val user = FirebaseAuth.getInstance().currentUser ?: return@launch
        val profile = firebaseService.getUserProfile(user.uid)
        val topDiagnosis = parseTopDiagnosis(check.diagnosisJson)
        firebaseService.uploadAnalysisForDoctors(
            FirebaseService.PatientAnalysis(
                patientId = user.uid,
                patientName = profile?.name ?: user.email?.substringBefore("@") ?: "",
                patientEmail = user.email ?: "",
                diagnosis = topDiagnosis.first,
                confidence = topDiagnosis.second,
                description = topDiagnosis.third,
                recommendation = topDiagnosis.fourth,
                timestamp = check.timestamp,
                analysisType = "symptom",
                symptomsJson = check.symptoms,
                diagnosisJson = check.diagnosisJson,
                specialistName = topDiagnosis.fifth
            )
        )
    }

    private data class DiagTop(val name: String, val pct: Float, val desc: String, val rec: String, val spec: String)

    private fun parseTopDiagnosis(json: String): Quint {
        return try {
            val list = com.google.gson.Gson().fromJson(json,
                object : com.google.gson.reflect.TypeToken<List<Map<String, Any>>>() {}.type)
                as? List<Map<String, Any>> ?: return Quint()
            val top = list.firstOrNull() ?: return Quint()
            @Suppress("UNCHECKED_CAST")
            val recs = (top["recs"] as? List<*>)?.filterIsInstance<String>()?.joinToString("; ") ?: ""
            Quint(
                first = top["ru"] as? String ?: "",
                second = ((top["pct"] as? Double)?.toFloat() ?: 0f) / 100f,
                third = top["desc"] as? String ?: "",
                fourth = recs,
                fifth = top["specialist"] as? String ?: ""
            )
        } catch (e: Exception) { Quint() }
    }

    private data class Quint(
        val first: String = "",
        val second: Float = 0f,
        val third: String = "",
        val fourth: String = "",
        val fifth: String = ""
    )
}
