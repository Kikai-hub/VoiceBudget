package com.voicebudget.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class ExchangeRateApiClientTest {

    @Test
    fun `valid rates are kept, broken ones dropped`() {
        val body = """
            {"result":"success","rates":{
              "USD":1,"EUR":0.92,"RUB":91.5,
              "ZERO":0,"NEG":-3,"BAD":"x","usd":1.0,"XYZ":0,"ABC":-1
            }}
        """.trimIndent()
        val rates = ExchangeRateApiClient.parseRates(body)
        assertEquals(mapOf("USD" to 1.0, "EUR" to 0.92, "RUB" to 91.5), rates)
    }

    @Test
    fun `failure result is rejected`() {
        val result = runCatching { ExchangeRateApiClient.parseRates("""{"result":"error","rates":{}}""") }
        assertTrue(result.isFailure)
    }

    @Test
    fun `response not based on USD is rejected`() {
        val result = runCatching {
            ExchangeRateApiClient.parseRates("""{"result":"success","rates":{"USD":2,"EUR":1}}""")
        }
        assertTrue(result.isFailure)
    }

    @Test
    fun `oversized response is rejected`() {
        val big = ByteArray(10_000) { 'a'.code.toByte() }
        assertTrue(runCatching { ExchangeRateApiClient.readLimited(ByteArrayInputStream(big), 1_000) }.isFailure)
        assertFalse(runCatching { ExchangeRateApiClient.readLimited(ByteArrayInputStream(big), 10_000) }.isFailure)
    }
}
