package com.voicebudget.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

/**
 * Talks to the free, no-key "Open Access" exchange rate endpoint. Base currency is fixed to USD;
 * cross rates between any two supported currencies are derived from the two USD rates.
 *
 * The response is untrusted input: its size is capped and every rate must be a finite positive
 * number, otherwise it is dropped — a broken or hostile response can't poison conversions with
 * NaN, zero (division) or negative amounts.
 */
class ExchangeRateApiClient @Inject constructor() {

    suspend fun fetchRatesToUsd(): Result<Map<String, Double>> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL(BASE_URL).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = false
            try {
                check(connection.responseCode == HttpURLConnection.HTTP_OK) {
                    "Unexpected response code: ${connection.responseCode}"
                }
                parseRates(readLimited(connection.inputStream, MAX_RESPONSE_BYTES))
            } finally {
                connection.disconnect()
            }
        }
    }

    internal companion object {
        const val BASE_URL = "https://open.er-api.com/v6/latest/USD"
        const val TIMEOUT_MS = 10_000
        const val MAX_RESPONSE_BYTES = 256 * 1024

        private val CURRENCY_CODE = Regex("^[A-Z]{3}$")

        fun readLimited(input: InputStream, maxBytes: Int): String = input.use { stream ->
            val buffer = ByteArray(8 * 1024)
            val out = java.io.ByteArrayOutputStream()
            while (true) {
                val n = stream.read(buffer)
                if (n == -1) break
                out.write(buffer, 0, n)
                check(out.size() <= maxBytes) { "Response larger than $maxBytes bytes" }
            }
            out.toString(Charsets.UTF_8.name())
        }

        /** Keeps only well-formed codes with finite, positive rates; fails if USD itself is missing. */
        fun parseRates(body: String): Map<String, Double> {
            val json = JSONObject(body)
            check(json.optString("result") == "success") { "API reported failure" }
            val ratesJson = json.getJSONObject("rates")
            val rates = buildMap {
                ratesJson.keys().forEach { code ->
                    val rate = ratesJson.optDouble(code, Double.NaN)
                    if (CURRENCY_CODE.matches(code) && rate.isFinite() && rate > 0.0) put(code, rate)
                }
            }
            check(rates["USD"] == 1.0) { "Response is not USD-based" }
            return rates
        }
    }
}
