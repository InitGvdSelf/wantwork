package com.example.wantwork.network.dto

data class ResumeDto(
    val id: String,
    val candidateId: String,
    val fullName: String,
    val position: String,
    val skills: String,
    val experience: String,
    val education: String,
    val contacts: String,
    val updatedAt: String
)

data class CreateResumeRequest(
    val fullName: String,
    val position: String,
    val skills: String,
    val experience: String,
    val education: String,
    val contacts: String
)

data class UpdateResumeRequest(
    val fullName: String? = null,
    val position: String? = null,
    val skills: String? = null,
    val experience: String? = null,
    val education: String? = null,
    val contacts: String? = null
)

data class RespondToResumeBody(
    val vacancyId: String
)

data class RespondToResumeResponse(
    val chatId: String
)
