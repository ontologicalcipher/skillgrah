package com.example.data.repository

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T, val message: String? = null) : ApiResult<T>
    data class QueuedOffline(val summary: String, val outboxId: Long) : ApiResult<Nothing>
    data class ServerRequired(val reason: String) : ApiResult<Nothing>
    data class Error(val message: String, val httpCode: Int? = null) : ApiResult<Nothing>
}
