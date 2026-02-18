package app.models

import kotlinx.serialization.Serializable

@Serializable
data class VacancyDto(
    val id: String,
    val employerId: String,
    val companyName: String? = null,
    val title: String,
    val description: String,
    val location: String? = null,
    val salaryFrom: Int? = null,
    val salaryTo: Int? = null,
    val createdAt: String
)

@Serializable
data class CreateVacancyRequest(
    val title: String,
    val description: String,
    val location: String? = null,
    val salaryFrom: Int? = null,
    val salaryTo: Int? = null
)

@Serializable
data class UpdateVacancyRequest(
    val title: String? = null,
    val description: String? = null,
    val location: String? = null,
    val salaryFrom: Int? = null,
    val salaryTo: Int? = null
)
