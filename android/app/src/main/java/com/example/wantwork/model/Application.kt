package com.example.wantwork.model

data class Application(
    val id: String,
    val vacancyId: String,
    val candidateId: String,
    val resumeId: String?,
    val status: String,
    val message: String?
)
