package com.example.wantwork.network.dto

data class ChatDto(
    val id: String,
    val vacancyId: String,
    val vacancyTitle: String,
    val companyName: String,
    val employerId: String,
    val candidateId: String,
    val lastMessageText: String? = null,
    val createdAt: String
)

data class MessageDto(
    val id: String,
    val chatId: String,
    val senderId: String,
    val text: String,
    val createdAt: String
)

data class SendMessageRequest(
    val text: String
)

data class ErrorResponse(
    val error: String
)
