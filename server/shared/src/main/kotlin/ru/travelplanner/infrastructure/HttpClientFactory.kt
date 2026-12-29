package ru.travelplanner.infrastructure

import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient

fun createHttpClient(baseUrl: String, connectTimeout: Int, readTimeout: Int): RestClient {
    val requestFactory = SimpleClientHttpRequestFactory().apply {
        setConnectTimeout(connectTimeout)
        setReadTimeout(readTimeout)
    }

    return RestClient.builder()
        .baseUrl(baseUrl)
        .requestFactory(requestFactory)
        .build()
}
