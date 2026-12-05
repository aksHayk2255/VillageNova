package com.villagenova.app.utils

data class DeliveryCoordinates(
    val latitude: Double,
    val longitude: Double
)

object DeliveryLocationUtils {
    fun validate(latitude: String, longitude: String): String? {
        if (latitude.isBlank() && longitude.isBlank()) return null
        if (latitude.isBlank() || longitude.isBlank()) {
            return "Enter both delivery coordinates."
        }
        val lat = latitude.toDoubleOrNull()
        val lon = longitude.toDoubleOrNull()
        if (lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            return "Enter valid latitude and longitude."
        }
        return null
    }

    fun parse(latitude: String, longitude: String): DeliveryCoordinates? {
        if (validate(latitude, longitude) != null || latitude.isBlank()) return null
        return DeliveryCoordinates(latitude.toDouble(), longitude.toDouble())
    }

    fun distanceKm(from: DeliveryCoordinates, to: DeliveryCoordinates): Double {
        val earthRadiusKm = 6371.0
        val latDelta = Math.toRadians(to.latitude - from.latitude)
        val lonDelta = Math.toRadians(to.longitude - from.longitude)
        val a = Math.sin(latDelta / 2).let { it * it } +
            Math.cos(Math.toRadians(from.latitude)) *
            Math.cos(Math.toRadians(to.latitude)) *
            Math.sin(lonDelta / 2).let { it * it }
        return 2 * earthRadiusKm * Math.asin(kotlin.math.sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun isMapsConfigured(apiKey: String): Boolean = apiKey.isNotBlank()
}
