package com.villagenova.app.utils

import com.villagenova.app.BuildConfig

/**
 * Resolves either an absolute HTTP(S) image URL or a backend-hosted relative `/images/...` path
 * against the configured [BuildConfig.API_BASE_URL] server origin.
 */
fun resolveProductImageUrl(rawPath: String?): String? {
    val trimmed = rawPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        return trimmed
    }
    if (trimmed.startsWith("/images/")) {
        val origin = BuildConfig.API_BASE_URL.substringBeforeLast("api/").trimEnd('/')
        return "$origin$trimmed"
    }
    return null
}

fun isRemoteOrHostedImageRef(rawPath: String?): Boolean {
    val trimmed = rawPath?.trim() ?: return false
    return trimmed.startsWith("http://") ||
        trimmed.startsWith("https://") ||
        trimmed.startsWith("/images/") ||
        trimmed.startsWith("sample://")
}
