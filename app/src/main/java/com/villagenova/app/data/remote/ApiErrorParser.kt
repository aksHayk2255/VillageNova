package com.villagenova.app.data.remote

import com.google.gson.Gson
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import retrofit2.HttpException

/**
 * Extracts clear user-facing error messages from Retrofit HTTP errors and network failures.
 */
object ApiErrorParser {

    private val gson = Gson()

    fun extractMessage(throwable: Throwable, fallback: String = "Something went wrong."): String {
        return when (throwable) {
            is HttpException -> {
                val rawBody = runCatching { throwable.response()?.errorBody()?.string() }.getOrNull()
                val parsed = rawBody?.let {
                    runCatching { gson.fromJson(it, ApiResponse::class.java) }.getOrNull()
                }
                parsed?.message?.takeIf { it.isNotBlank() }
                    ?: "Server error (${throwable.code()})."
            }
            is SocketTimeoutException ->
                "Request timed out. Please check your connection to the VillageNova server."
            is ConnectException, is IOException ->
                "Unable to reach the VillageNova server. Ensure the backend is running."
            else -> throwable.message?.takeIf { it.isNotBlank() } ?: fallback
        }
    }
}
