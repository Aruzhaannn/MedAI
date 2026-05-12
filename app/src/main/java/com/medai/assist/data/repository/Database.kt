package com.medai.assist.data.repository

import android.content.Context
import androidx.room.*
import com.medai.assist.data.model.ChatMessageEntity
import com.medai.assist.data.model.SkinAnalysis
import com.medai.assist.data.model.SymptomCheck
import kotlinx.coroutines.flow.Flow

// ── DAOs ──────────────────────────────────────────────────────────────────────
@Dao
interface SkinAnalysisDao {
    @Query("SELECT * FROM skin_analyses ORDER BY timestamp DESC")
    fun getAllAnalyses(): Flow<List<SkinAnalysis>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalysis(analysis: SkinAnalysis)

    @Delete
    suspend fun deleteAnalysis(analysis: SkinAnalysis)

    @Query("DELETE FROM skin_analyses")
    suspend fun deleteAll()
}

@Dao
interface SymptomCheckDao {
    @Query("SELECT * FROM symptom_checks ORDER BY timestamp DESC")
    fun getAllChecks(): Flow<List<SymptomCheck>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCheck(check: SymptomCheck)

    @Delete
    suspend fun deleteCheck(check: SymptomCheck)

    @Query("DELETE FROM symptom_checks")
    suspend fun deleteAll()
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun getAllMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearChat()
}

// ── Database ──────────────────────────────────────────────────────────────────
@Database(
    entities = [SkinAnalysis::class, SymptomCheck::class, ChatMessageEntity::class],
    version = 2,
    exportSchema = false
)
abstract class MedAIDatabase : RoomDatabase() {
    abstract fun skinAnalysisDao(): SkinAnalysisDao
    abstract fun symptomCheckDao(): SymptomCheckDao
    abstract fun chatMessageDao(): ChatMessageDao

    companion object {
        const val DATABASE_NAME = "medai_database"
    }
}
