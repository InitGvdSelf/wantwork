package com.example.wantwork.model

data class User(
    val id: String,
    val name: String,
    val role: String,           // "candidate" | "employer"
    val email: String? = null,
    val company: String? = null // для работодателя
)