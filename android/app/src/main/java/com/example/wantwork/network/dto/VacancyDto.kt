package com.example.wantwork.network.dto

data class VacancyDto(
    val id: String,
    val employerId: String,
    val companyName: String? = null,
    val title: String,
    val description: String,
    val location: String?,
    val salaryFrom: Int?,
    val salaryTo: Int?,
    val createdAt: String
)

data class CreateVacancyRequest(
    val title: String,
    val description: String,
    val location: String? = null,
    val salaryFrom: Int? = null,
    val salaryTo: Int? = null
)

data class UpdateVacancyRequest(
    val title: String? = null,
    val description: String? = null,
    val location: String? = null,
    val salaryFrom: Int? = null,
    val salaryTo: Int? = null
)
