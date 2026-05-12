package com.medai.assist.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.medai.assist.data.repository.MedAIApiService
import com.medai.assist.data.repository.MedAIDatabase
import com.medai.assist.data.repository.SkinAnalysisDao
import com.medai.assist.data.repository.SymptomCheckDao
import com.medai.assist.data.repository.ChatMessageDao
import com.medai.assist.ml.AiApiService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    private const val BASE_URL = "http://10.0.2.2:8000/"

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor()
        logging.level = HttpLoggingInterceptor.Level.BODY
        
        val builder = OkHttpClient.Builder()
        builder.addInterceptor(logging)
        builder.connectTimeout(30L, TimeUnit.SECONDS)
        builder.readTimeout(60L, TimeUnit.SECONDS)
        builder.writeTimeout(60L, TimeUnit.SECONDS)
        
        return builder.build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        val builder = Retrofit.Builder()
        builder.baseUrl(BASE_URL)
        builder.client(okHttpClient)
        builder.addConverterFactory(GsonConverterFactory.create())
        return builder.build()
    }

    @Provides
    @Singleton
    fun provideApiService(retrofit: Retrofit): MedAIApiService {
        return retrofit.create(MedAIApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideAiApiService(): AiApiService {
        return AiApiService()
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MedAIDatabase {
        val builder: RoomDatabase.Builder<MedAIDatabase> = Room.databaseBuilder(
            context,
            MedAIDatabase::class.java,
            MedAIDatabase.DATABASE_NAME
        )
        return builder
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideSkinAnalysisDao(database: MedAIDatabase): SkinAnalysisDao {
        return database.skinAnalysisDao()
    }

    @Provides
    @Singleton
    fun provideSymptomCheckDao(database: MedAIDatabase): SymptomCheckDao {
        return database.symptomCheckDao()
    }

    @Provides
    @Singleton
    fun provideChatMessageDao(database: MedAIDatabase): ChatMessageDao {
        return database.chatMessageDao()
    }
}
