package app.models

import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    val role: String,
    val company: String? = null // for employer
)

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val role: String, // "employer" or "candidate"
    val company: String? = null // required for employer
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class AuthResponse(
    val token: String,
    val user: UserDto
)

@Serializable
data class ProfileDto(
    val id: String,
    val email: String,
    val role: String,
    val fullName: String? = null,
    val companyName: String? = null,
    val about: String? = null,
    val contacts: String? = null
)

@Serializable
data class UpdateProfileRequest(
    val fullName: String? = null,
    val companyName: String? = null,
    val about: String? = null,
    val contacts: String? = null
)
