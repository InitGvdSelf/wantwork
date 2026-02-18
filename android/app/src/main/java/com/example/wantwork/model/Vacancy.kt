package com.example.wantwork.model

data class Vacancy(
    val id: String,
    val title: String,
    val company: String,
    val salary: String?,
    val schedule: String?,
    val description: String? = null   // <-- добавили описание
)