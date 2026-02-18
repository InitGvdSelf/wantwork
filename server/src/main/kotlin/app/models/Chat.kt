package app.models

import kotlinx.serialization.Serializable

@Serializable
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

@Serializable
data class MessageDto(
    val id: String,
    val chatId: String,
    val senderId: String,
    val text: String,
    val createdAt: String
)

@Serializable
data class SendMessageRequest(
    val text: String
)

@Serializable
data class ErrorResponse(
    val error: String
)
