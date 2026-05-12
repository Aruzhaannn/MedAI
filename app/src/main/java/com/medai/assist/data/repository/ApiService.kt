package com.medai.assist.data.repository

import com.medai.assist.data.model.*
import retrofit2.Response
import retrofit2.http.*

interface MedAIApiService {
    @POST("api/skin/analyze")
    suspend fun analyzeSkin(@Body request: SkinAnalysisRequest): Response<ApiResponse<SkinAnalysisResponse>>

    @POST("api/symptoms/check")
    suspend fun checkSymptoms(@Body request: SymptomCheckRequest): Response<ApiResponse<SymptomCheckResponse>>

    @POST("api/chat/message")
    suspend fun sendChatMessage(@Body request: ChatRequest): Response<ApiResponse<ChatResponse>>
}
