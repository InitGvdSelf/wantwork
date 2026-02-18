package com.example.wantwork.model

data class Resume(
    val id: String,
    val userName: String,
    val desiredPosition: String,
    val about: String,
    val skills: String,          // строкой через запятую (для простоты)
    val desiredSalary: String?,
    val experience: String,
    val education: String
)