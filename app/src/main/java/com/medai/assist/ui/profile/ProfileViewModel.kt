package com.medai.assist.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medai.assist.data.model.SkinAnalysis
import com.medai.assist.data.model.SymptomCheck
import com.medai.assist.data.repository.SkinAnalysisDao
import com.medai.assist.data.repository.SymptomCheckDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val symptomDao: SymptomCheckDao,
    private val skinDao: SkinAnalysisDao
) : ViewModel() {
    val symptomHistory: Flow<List<SymptomCheck>> = symptomDao.getAllChecks()
    val skinHistory: Flow<List<SkinAnalysis>> = skinDao.getAllAnalyses()

    fun clearAllHistory() = viewModelScope.launch {
        symptomDao.deleteAll()
        skinDao.deleteAll()
    }

}
