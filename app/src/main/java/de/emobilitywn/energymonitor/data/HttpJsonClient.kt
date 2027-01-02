package de.emobilitywn.energymonitor.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json

interface JsonClient {
    fun <T> get(url: String, deserializer: DeserializationStrategy<T>): T
}

class HttpJsonClient : JsonClient {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    override fun <T> get(url: String, deserializer: DeserializationStrategy<T>): T {
        val connection = URI.create(url).toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Cache-Control", "no-cache")
            connection.setRequestProperty("User-Agent", "EnergyMonitor/0.2 Android")

            val status = connection.responseCode
            if (status !in 200..299) {
                connection.errorStream?.close()
                throw IOException("HTTP $status")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
            return json.decodeFromString(deserializer, body)
        } finally {
            connection.disconnect()
        }
    }
}
