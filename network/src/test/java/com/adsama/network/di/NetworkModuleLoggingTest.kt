package com.adsama.network.di

import com.adsama.network.interceptor.ApiKeyInterceptor
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NetworkModuleLoggingTest {

    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `logs never contain the API key`() {
        val logs = mutableListOf<String>()
        val client = NetworkModule.provideOkHttpClient(
            NetworkModule.createLoggingInterceptor { logs += it },
            ApiKeyInterceptor()
        )
        server.enqueue(MockResponse().setBody("{}"))

        client.newCall(Request.Builder().url(server.url("/forecast.json?q=London")).build())
            .execute().close()

        // The request really carried a key; only the logs are redacted.
        val sentUrl = server.takeRequest().requestUrl!!
        assertTrue(sentUrl.queryParameterNames.contains(ApiKeyInterceptor.API_KEY_PARAM))

        val keyLogLines = logs.filter { "key=" in it }
        assertTrue("expected the response line to mention the key param", keyLogLines.isNotEmpty())
        // OkHttp replaces the value with "██", which appears URL-encoded in the logged URL.
        assertTrue(keyLogLines.all { "key=%E2%96%88%E2%96%88" in it })
        val key = sentUrl.queryParameter(ApiKeyInterceptor.API_KEY_PARAM).orEmpty()
        if (key.isNotEmpty()) assertFalse(logs.any { key in it })
    }
}
