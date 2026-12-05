package com.villagenova.app.data.remote

import com.villagenova.app.data.local.TokenStorage
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Attaches the stored JWT Bearer token to authenticated API requests and notifies on 401 expiry.
 */
class AuthInterceptor(
    private val tokenStorage: TokenStorage,
    private val onUnauthorized: (() -> Unit)? = null
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenStorage.getToken()
        val attachedToken = !token.isNullOrBlank() && original.header("Authorization") == null

        val request = if (attachedToken) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        val response = chain.proceed(request)
        if (response.code == 401 && attachedToken) {
            val path = original.url.encodedPath
            if (!path.endsWith("/auth/login") && !path.endsWith("/auth/register")) {
                tokenStorage.clearToken()
                onUnauthorized?.invoke()
            }
        }
        return response
    }
}
