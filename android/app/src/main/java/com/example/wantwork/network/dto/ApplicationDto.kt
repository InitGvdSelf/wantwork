package com.example.wantwork.network.dto

data class ApplicationDto(
    val id: String,
    val vacancyId: String,
    val candidateId: String,
    val resumeId: String?,
    val status: String,
    val message: String?,
    val createdAt: String,
    val chatId: String? = null, // ID созданного чата
    val initiatorRole: String? = null // "candidate" or "employer"
)

data class CreateApplicationRequest(
    val vacancyId: String,
    val resumeId: String, // Теперь обязательное поле
    val message: String? = null
)

data class UpdateApplicationStatusRequest(
    val status: String // "sent", "in_review", "accepted", "rejected"
)
