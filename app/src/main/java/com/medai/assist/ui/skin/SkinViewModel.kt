package com.medai.assist.ui.skin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.medai.assist.data.firebase.FirebaseService
import com.medai.assist.data.model.SkinAnalysis
import com.medai.assist.data.repository.SkinAnalysisDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SkinViewModel @Inject constructor(
    private val dao: SkinAnalysisDao,
    private val firebaseService: FirebaseService
) : ViewModel() {

    val history = dao.getAllAnalyses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(analysis: SkinAnalysis) = viewModelScope.launch {
        dao.insertAnalysis(analysis)
        val user = FirebaseAuth.getInstance().currentUser ?: return@launch
        val profile = firebaseService.getUserProfile(user.uid)
        firebaseService.uploadAnalysisForDoctors(
            FirebaseService.PatientAnalysis(
                patientId = user.uid,
                patientName = profile?.name ?: user.email?.substringBefore("@") ?: "",
                patientEmail = user.email ?: "",
                diagnosis = analysis.predictedDisease,
                confidence = analysis.confidence,
                description = analysis.description,
                timestamp = analysis.timestamp,
                analysisType = "skin",
                severityLabel = analysis.severityLabel,
                specialistName = "Дерматолог"
            )
        )
    }

    fun delete(analysis: SkinAnalysis) = viewModelScope.launch { dao.deleteAnalysis(analysis) }
}
