package app.models

import kotlinx.serialization.Serializable

@Serializable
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

@Serializable
data class CreateResumeRequest(
    val fullName: String,
    val position: String,
    val skills: String,
    val experience: String,
    val education: String,
    val contacts: String
)

@Serializable
data class UpdateResumeRequest(
    val fullName: String? = null,
    val position: String? = null,
    val skills: String? = null,
    val experience: String? = null,
    val education: String? = null,
    val contacts: String? = null
)

@Serializable
data class RespondToResumeRequest(
    val vacancyId: String
)
