package com.example.wantwork.model

data class Message(
    val id: String,
    val chatId: String,
    val from: String,
    val text: String,
    val time: String
)