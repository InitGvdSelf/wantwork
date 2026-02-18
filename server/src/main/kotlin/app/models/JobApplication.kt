package app.models

import kotlinx.serialization.Serializable

@Serializable
data class JobApplicationDto(
    val id: String,
    val vacancyId: String,
    val candidateId: String,
    val resumeId: String? = null,
    val status: String,
    val message: String? = null,
    val createdAt: String,
    val chatId: String? = null, // ID созданного чата
    val initiatorRole: String? = null // "candidate" or "employer"; null трактуется как "candidate"
)

@Serializable
data class CreateApplicationRequest(
    val vacancyId: String,
    val resumeId: String, // Теперь обязательное поле
    val message: String? = null
)

@Serializable
data class UpdateApplicationStatusRequest(
    val status: String // "sent", "in_review", "accepted", "rejected"
)
