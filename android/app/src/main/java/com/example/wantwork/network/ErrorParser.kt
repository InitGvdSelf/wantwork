package com.example.wantwork.network

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * Sealed class для представления результата операции
 */
sealed class UiResult<out T> {
    data class Success<T>(val data: T) : UiResult<T>()
    data class Error(val message: String, val code: Int? = null) : UiResult<Nothing>()
    data object Loading : UiResult<Nothing>()
}

/**
 * Утилита для парсинга ошибок из Retrofit Response
 */
object ErrorParser {
    private const val TAG = "ErrorParser"
    private val gson = Gson()

    /**
     * Парсит ошибку из Response
     */
    fun <T> parseError(response: Response<T>): String {
        return try {
            val errorBody = response.errorBody()?.string()
            if (errorBody != null) {
                // Пытаемся извлечь message из JSON
                try {
                    val json = gson.fromJson(errorBody, JsonObject::class.java)
                    json.get("message")?.asString
                        ?: json.get("error")?.asString
                        ?: "HTTP ${response.code()}: ${response.message()}"
                } catch (e: Exception) {
                    // Если не JSON, возвращаем как есть или стандартное сообщение
                    errorBody.takeIf { it.isNotBlank() } 
                        ?: "HTTP ${response.code()}: ${response.message()}"
                }
            } else {
                "HTTP ${response.code()}: ${response.message()}"
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing error body", e)
            "HTTP ${response.code()}: ${response.message()}"
        }
    }

    /**
     * Парсит ошибку из Exception
     */
    fun parseException(e: Exception): String {
        return when (e) {
            is HttpException -> {
                try {
                    val errorBody = e.response()?.errorBody()?.string()
                    if (errorBody != null) {
                        try {
                            val json = gson.fromJson(errorBody, JsonObject::class.java)
                            json.get("message")?.asString
                                ?: json.get("error")?.asString
                                ?: "HTTP ${e.code()}: ${e.message()}"
                        } catch (e2: Exception) {
                            errorBody.takeIf { it.isNotBlank() } 
                                ?: "HTTP ${e.code()}: ${e.message()}"
                        }
                    } else {
                        "HTTP ${e.code()}: ${e.message()}"
                    }
                } catch (e2: Exception) {
                    Log.e(TAG, "Error parsing HttpException", e2)
                    "HTTP ${e.code()}: ${e.message()}"
                }
            }
            is IOException -> {
                "Нет соединения с сервером. Проверьте интернет."
            }
            else -> {
                Log.e(TAG, "Unexpected error", e)
                e.message ?: "Неизвестная ошибка"
            }
        }
    }

    /**
     * Обрабатывает Response и возвращает UiResult
     */
    fun <T> handleResponse(response: Response<T>): UiResult<T> {
        return if (response.isSuccessful && response.body() != null) {
            UiResult.Success(response.body()!!)
        } else {
            UiResult.Error(parseError(response), response.code())
        }
    }

    /**
     * Обрабатывает Exception и возвращает UiResult.Error
     */
    fun <T> handleException(e: Exception): UiResult<T> {
        return UiResult.Error(parseException(e))
    }
}
