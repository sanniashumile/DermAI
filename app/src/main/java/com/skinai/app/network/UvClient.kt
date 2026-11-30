package com.skinai.app.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** A city the user can pick for the daily UV level. No location permission is needed. */
enum class City(val displayName: String, val lat: Double, val lon: Double) {
    ISLAMABAD("Islamabad", 33.684, 73.048),
    RAWALPINDI("Rawalpindi", 33.565, 73.017),
    LAHORE("Lahore", 31.520, 74.359),
    KARACHI("Karachi", 24.861, 67.001),
    PESHAWAR("Peshawar", 34.015, 71.525),
    QUETTA("Quetta", 30.180, 66.975),
    MULTAN("Multan", 30.158, 71.525),
    FAISALABAD("Faisalabad", 31.450, 73.135),
    HYDERABAD("Hyderabad", 25.396, 68.358),
    SIALKOT("Sialkot", 32.495, 74.523),
    GUJRANWALA("Gujranwala", 32.188, 74.195),
    ABBOTTABAD("Abbottabad", 34.169, 73.222),
    MANSEHRA("Mansehra", 34.333, 73.197),
    GILGIT("Gilgit", 35.921, 74.314)
}

/** WHO UV index bands. */
enum class UvLevel { LOW, MODERATE, HIGH, VERY_HIGH, EXTREME;
    companion object {
        fun of(uv: Double) = when {
            uv < 3 -> LOW
            uv < 6 -> MODERATE
            uv < 8 -> HIGH
            uv < 11 -> VERY_HIGH
            else -> EXTREME
        }
    }
}

/**
 * Today's maximum UV index from Open-Meteo (free, no key, for non-commercial use).
 * Only the city's coordinates are sent; nothing about the user.
 */
object UvClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun todayMaxUv(city: City): Result<Double> = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
                "&daily=uv_index_max&timezone=auto&forecast_days=1"
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) return@withContext Result.failure(Exception("UV service error ${response.code}"))
                val root = json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
                val uv = root["daily"]!!.jsonObject["uv_index_max"]!!.jsonArray[0].jsonPrimitive.doubleOrNull
                    ?: return@withContext Result.failure(Exception("No UV value"))
                Result.success(uv)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
