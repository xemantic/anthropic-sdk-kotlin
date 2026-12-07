/*
 * Copyright 2024-2026 Xemantic contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.xemantic.ai.anthropic

import com.xemantic.ai.anthropic.error.AnthropicApiException
import com.xemantic.ai.anthropic.error.ErrorResponse
import com.xemantic.ai.anthropic.event.Event
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.ai.anthropic.message.MessageRequest
import com.xemantic.ai.anthropic.message.MessageResponse
import com.xemantic.ai.anthropic.tool.Tool
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.plugins.sse.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

/**
 * The default Anthropic API base.
 */
const val ANTHROPIC_API_BASE_URL: String = "https://api.anthropic.com/"

/**
 * The default version to be passed to the `anthropic-version` HTTP header of each API request.
 */
const val DEFAULT_ANTHROPIC_VERSION: String = "2023-06-01"

expect val envApiKey: String?

expect val missingApiKeyMessage: String


/**
 * The public constructor function which for the Anthropic API client.
 *
 * @param block the config block to set up the API access.
 */
@OptIn(ExperimentalContracts::class)
fun Anthropic(
    block: Anthropic.Config.() -> Unit = {}
): Anthropic {

    contract {
        callsInPlace(block, InvocationKind.EXACTLY_ONCE)
    }

    val config = Anthropic.Config().apply(block)
    // the environment is consulted only if the key was not provided explicitly,
    // and the resolved key is written back, as the HTTP client reads it from the config
    config.apiKey = config.apiKey
        ?: envApiKey
        ?: throw AnthropicConfigException(missingApiKeyMessage)

    return Anthropic(
        config = config,
        httpClient = config.httpClient()
    )
}

class Anthropic internal constructor(
    config: Config,
    private val httpClient: HttpClient
) {

    class Config {
        /**
         * The API key. If not specified, the `ANTHROPIC_API_KEY`
         * environment variable is used, where the platform has one.
         */
        var apiKey: String? = null
        var anthropicVersion: String = DEFAULT_ANTHROPIC_VERSION
        var anthropicBeta: List<String> = emptyList()
        var baseUrl: String = ANTHROPIC_API_BASE_URL
        var defaultModel: String = Model.DEFAULT.id
        var defaultMaxTokens: Int = Model.DEFAULT.maxOutput
        var logLevel: LogLevel = LogLevel.NONE

        fun defaultModel(model: Model) {
            defaultModel = model.id
            defaultMaxTokens = model.maxOutput
        }

        /**
         * The list of tools used by default for every message request.
         * Can be overridden on per-request basis.
         */
        var defaultTools: List<Tool>? = null

        var directBrowserAccess: Boolean = false

        var useXApiKeyHeader: Boolean = true

        var useAuthorizationBearerHeader: Boolean = false

        /**
         * The ktor [HttpClient] to use as a base for API calls. When `null` (the default),
         * the SDK creates its own client with the platform-default engine. When provided,
         * the SDK derives its actual client from it via [HttpClient.config], layering the
         * required plugins (`SSE`, `ContentNegotiation`, `HttpRequestRetry`, response
         * validation) and default headers on top — the provided instance itself is not mutated.
         *
         * Use it to select a specific engine (e.g. `MockEngine` in tests), install custom
         * plugins like `HttpTimeout`, or add a [defaultRequest] block with extra headers,
         * such as `Authorization: Bearer ...` when routing through a gateway.
         *
         * Multiple [defaultRequest] blocks accumulate in ktor 3.x, so SDK-set
         * headers (`x-api-key`, `anthropic-version`, ...) are preserved rather
         * than replaced. Avoid installing plugins the SDK already configures
         * (`SSE`, `ContentNegotiation`, `Logging`, `HttpRequestRetry`) — doing
         * so will fail at install time or silently override SDK behavior.
         */
        var httpClient: HttpClient? = null

        operator fun Beta.unaryPlus() {
            anthropicBeta += this.id
        }

        fun httpClient(): HttpClient = httpClient?.config {
            installAnthropic(this@Config)
        } ?: HttpClient {
            installAnthropic(this@Config)
        }

    }

    enum class Beta(val id: String) {
        OUTPUT_128K_2025_02_19("output-128k-2025-02-19"),
        OUTPUT_300K_2026_03_24("output-300k-2026-03-24"),
        COMPUTER_USE_2025_01_24("computer-use-2025-01-24"),
        COMPUTER_USE_2024_10_22("computer-use-2024-10-22"),
        WEB_SEARCH_2025_03_05("web-search-2025-03-05"),
        WEB_FETCH_2025_09_10("web-fetch-2025-09-10")
    }

    private val messagesUrl: String = "${config.baseUrl.trimEnd('/')}/v1/messages"

    private val defaultModel = config.defaultModel
    private val defaultMaxTokens = config.defaultMaxTokens
    private val defaultTools = config.defaultTools

    inner class Messages {

        suspend fun create(
            block: MessageRequest.Builder.() -> Unit
        ): MessageResponse = create(
            request = MessageRequest.Builder().apply {
                applyDefaults()
                block(this)
            }.build()
        )

        private suspend fun create(
            request: MessageRequest
        ): MessageResponse {
            val apiResponse = httpClient.post(messagesUrl) {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            return when (val response = apiResponse.body<Response>()) {
                is MessageResponse -> response
                is ErrorResponse -> throw AnthropicApiException( // technically, this should be handled by the validator
                    error = response.error,
                    httpStatusCode = apiResponse.status
                )
                else -> throw RuntimeException(
                    "Unsupported response: $response"
                ) // should never happen
            }
        }

        fun stream(
            block: MessageRequest.Builder.() -> Unit
        ): Flow<Event> = flow {

            val request = MessageRequest.Builder().apply {
                applyDefaults()
                block()
                stream = true
            }.build()

            try {
                httpClient.sse(
                    urlString = messagesUrl,
                    request = {
                        method = HttpMethod.Post
                        contentType(ContentType.Application.Json)
                        setBody(request)
                    }
                ) {
                    incoming
                        .mapNotNull { it.data }
                        .map { anthropicJson.decodeFromString<Event>(it) }
                        .collect { event -> emit(event) }
                }
            } catch (e: SSEClientException) {
                if (e.cause is AnthropicApiException) throw e.cause!!
                throw e
            }
        }

        private fun MessageRequest.Builder.applyDefaults() {
            model = defaultModel
            maxTokens = defaultMaxTokens
            if (defaultTools != null) {
                tools = defaultTools
            }
        }

    }

    val messages = Messages()

}

open class AnthropicException(
    msg: String,
    cause: Throwable? = null
) : RuntimeException(msg, cause)

class AnthropicConfigException(
    msg: String,
    cause: Throwable? = null
) : AnthropicException(
    msg, cause
)

fun HttpClientConfig<*>.installAnthropic(
    config: Anthropic.Config
) {

    //config.validate()

    // declaration order matters :(
    install(SSE)

    HttpResponseValidator {
        validateResponse { response ->
            if (response.status != HttpStatusCode.OK
                && !(response.status in retriableStatusCodes || response.status.value >= 500)) {
                val bytes = response.readRawBytes()
                val errorString = bytes.decodeToString()
                val errorResponse = anthropicJson.decodeFromString<ErrorResponse>(errorString)
                throw AnthropicApiException(
                    error = errorResponse.error,
                    httpStatusCode = response.status
                )
            }
        }
    }

    install(ContentNegotiation) {
        json(anthropicJson)
    }

    if (config.logLevel != LogLevel.NONE) {
        install(Logging) {
            level = config.logLevel
        }
    }

    install(HttpRequestRetry) {
        exponentialDelay()
        maxRetries = 5
        retryIf { _, response ->
            response.status in retriableStatusCodes || response.status.value >= 500
        }
    }

    defaultRequest {
        if (config.useXApiKeyHeader) {
            header("x-api-key", config.apiKey)
        }
        if (config.useAuthorizationBearerHeader) {
            header(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
        }
        header("anthropic-version", config.anthropicVersion)
        if (config.anthropicBeta.isNotEmpty()) {
            header("anthropic-beta", config.anthropicBeta.joinToString(","))
        }
        if (config.directBrowserAccess) {
            header("anthropic-dangerous-direct-browser-access", true)
        }
    }

}

private val retriableStatusCodes = setOf<HttpStatusCode>(
    RequestTimeout,
    Conflict,
    TooManyRequests,
    InternalServerError
)
