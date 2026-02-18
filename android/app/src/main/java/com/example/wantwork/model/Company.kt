package com.example.wantwork.model

data class Company(
    val name: String,
    val description: String,
    val website: String? = null,
    val city: String? = null,
    val phone: String? = null,
    val email: String? = null
)