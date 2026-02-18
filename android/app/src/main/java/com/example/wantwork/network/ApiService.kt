package com.example.wantwork.network

import android.content.Context
import com.example.wantwork.network.dto.*
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

interface ApiService {
    // Auth
    @POST("register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @POST("login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    // Profile
    @GET("profile/me")
    suspend fun getProfile(): Response<ProfileDto>

    @PUT("profile/me")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): Response<ProfileDto>

    // Vacancies
    @GET("vacancies/all")
    suspend fun getAllVacancies(): Response<List<VacancyDto>>

    @GET("vacancies/my")
    suspend fun getMyVacancies(): Response<List<VacancyDto>>

    @GET("vacancies/{id}")
    suspend fun getVacancy(@Path("id") id: String): Response<VacancyDto>

    @POST("vacancies")
    suspend fun createVacancy(@Body request: CreateVacancyRequest): Response<VacancyDto>

    @PUT("vacancies/{id}")
    suspend fun updateVacancy(@Path("id") id: String, @Body request: UpdateVacancyRequest): Response<VacancyDto>

    @DELETE("vacancies/{id}")
    suspend fun deleteVacancy(@Path("id") id: String): Response<Unit>

    @GET("vacancies/search")
    suspend fun searchVacancies(@Query("query") query: String): Response<List<VacancyDto>>

    // Resumes
    @GET("resumes/my")
    suspend fun getMyResume(): Response<List<ResumeDto>>

    @GET("resumes/all")
    suspend fun getAllResumes(): Response<List<ResumeDto>>

    @GET("resumes/search")
    suspend fun searchResumes(@Query("query") query: String): Response<List<ResumeDto>>

    @GET("resumes/{id}")
    suspend fun getResume(@Path("id") id: String): Response<ResumeDto>

    @POST("resumes")
    suspend fun createResume(@Body request: CreateResumeRequest): Response<ResumeDto>

    @PUT("resumes/{id}")
    suspend fun updateResume(@Path("id") id: String, @Body request: UpdateResumeRequest): Response<ResumeDto>

    @DELETE("resumes/{id}")
    suspend fun deleteResume(@Path("id") id: String): Response<Unit>

    @POST("resumes/{resumeId}/respond")
    suspend fun respondToResume(@Path("resumeId") resumeId: String, @Body body: RespondToResumeBody): Response<RespondToResumeResponse>

    // Applications
    @POST("applications")
    suspend fun createApplication(@Body request: CreateApplicationRequest): Response<ApplicationDto>

    @GET("applications/my")
    suspend fun getMyApplications(): Response<List<ApplicationDto>>

    @GET("applications/vacancy/{vacancyId}")
    suspend fun getApplicationsByVacancy(@Path("vacancyId") vacancyId: String): Response<List<ApplicationDto>>

    @PUT("applications/{id}/status")
    suspend fun updateApplicationStatus(@Path("id") id: String, @Body request: UpdateApplicationStatusRequest): Response<ApplicationDto>

    // Chats
    @GET("chats/my")
    suspend fun getMyChats(): Response<List<ChatDto>>

    @GET("chats/{chatId}/messages")
    suspend fun getChatMessages(@Path("chatId") chatId: String): Response<List<MessageDto>>

    @POST("chats/{chatId}/messages/send")
    suspend fun sendMessage(@Path("chatId") chatId: String, @Body request: SendMessageRequest): Response<MessageDto>

    @GET("chats/{chatId}/application")
    suspend fun getChatApplication(@Path("chatId") chatId: String): Response<ApplicationDto>

    @PUT("chats/{chatId}/application/status")
    suspend fun updateChatApplicationStatus(
        @Path("chatId") chatId: String,
        @Body request: UpdateApplicationStatusRequest
    ): Response<ApplicationDto>
}

object ApiClient {
    fun create(context: Context): ApiService {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
        
        val okHttp = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(context))
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(ApiConfig.BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .client(okHttp)
            .build()
            .create(ApiService::class.java)
    }
}