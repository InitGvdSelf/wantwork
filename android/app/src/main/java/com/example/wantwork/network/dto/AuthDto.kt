package com.example.wantwork.network.dto

data class RegisterRequest(
    val email: String,
    val password: String,
    val role: String, // "employer" or "candidate"
    val company: String? = null // required for employer
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class UserDto(
    val id: String,
    val email: String,
    val role: String,
    val company: String? = null // for employer
)

data class AuthResponse(
    val token: String,
    val user: UserDto
)

data class ProfileDto(
    val id: String,
    val email: String,
    val role: String,
    val fullName: String? = null,
    val companyName: String? = null,
    val about: String? = null,
    val contacts: String? = null
)

data class UpdateProfileRequest(
    val fullName: String? = null,
    val companyName: String? = null,
    val about: String? = null,
    val contacts: String? = null
)
