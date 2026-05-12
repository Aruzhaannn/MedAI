package com.medai.assist.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.medai.assist.data.firebase.FirebaseService
import com.medai.assist.data.repository.SkinAnalysisDao
import com.medai.assist.data.repository.SymptomCheckDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val symptomDao: SymptomCheckDao,
    private val skinDao: SkinAnalysisDao,
    private val firebaseService: FirebaseService
) : ViewModel() {

    private val _appointmentsCount = MutableStateFlow(0)
    val appointmentsCount: StateFlow<Int> = _appointmentsCount

    private val _doctorsCount = MutableStateFlow(0)
    val doctorsCount: StateFlow<Int> = _doctorsCount

    val analysesCount: StateFlow<Int> = combine(
        symptomDao.getAllChecks(),
        skinDao.getAllAnalyses()
    ) { symptoms, skin -> symptoms.size + skin.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    init {
        loadAppointments()
    }

    private fun loadAppointments() = viewModelScope.launch {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@launch
        try {
            val all = firebaseService.getUserAppointments(uid)
            _appointmentsCount.value = all.count { it.status == "Upcoming" }
            _doctorsCount.value = all.map { it.doctorName }.distinct().size
        } catch (_: Exception) {}
    }
}
