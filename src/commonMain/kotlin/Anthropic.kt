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
 *
 * This version rejects, with HTTP 400, requests specifying `temperature`, `topK` or `topP`.
 * To keep using them, or to call an API-compatible provider which does not
 * support this version, set [Anthropic.Config.anthropicVersion]
 * to [LEGACY_ANTHROPIC_VERSION].
 */
const val DEFAULT_ANTHROPIC_VERSION: String = "2026-10-21"

/**
 * The previous version of the Anthropic API, still accepting the sampling parameters
 * (`temperature`, `topK`, `topP`) and commonly implemented by API-compatible providers.
 */
const val LEGACY_ANTHROPIC_VERSION: String = "2023-06-01"

/**
 * The `max_tokens` used by default for a model specified only by its id,
 * so that its actual output limit is not known to the SDK.
 *
 * @see Anthropic.Config.defaultMaxTokens
 */
const val UNKNOWN_MODEL_DEFAULT_MAX_TOKENS: Int = 64000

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

        private var explicitDefaultMaxTokens: Int? = null

        /**
         * The `max_tokens` of a request which does not specify it.
         *
         * Unless set explicitly, it is the max output of [Model.DEFAULT], as long as
         * the [defaultModel] is not changed, and [UNKNOWN_MODEL_DEFAULT_MAX_TOKENS]
         * for a [defaultModel] specified only by its id, because the output limit
         * of such a model is not known. The [defaultModel] function taking
         * a [Model] sets it to the max output of this model.
         */
        var defaultMaxTokens: Int
            get() = explicitDefaultMaxTokens ?: if (defaultModel == Model.DEFAULT.id) {
                Model.DEFAULT.maxOutput
            } else {
                UNKNOWN_MODEL_DEFAULT_MAX_TOKENS
            }
            set(value) {
                explicitDefaultMaxTokens = value
            }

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

        /**
         * Sends the API key as `Authorization: Bearer <key>`, which is the default.
         * Disable it when the key has to be sent only in another header,
         * e.g. `x-api-key`, added by the [defaultRequest] of the [httpClient].
         */
        var useAuthorizationBearerHeader: Boolean = true

        /**
         * The ktor [HttpClient] to use as a base for API calls. When `null` (the default),
         * the SDK creates its own client with the platform-default engine. When provided,
         * the SDK derives its actual client from it via [HttpClient.config], adding the
         * required plugins (`SSE`, `ContentNegotiation`, response validation) and
         * its defaults — the provided instance itself is not mutated.
         *
         * Use it to select a specific engine (e.g. `MockEngine` in tests), install custom
         * plugins like `HttpTimeout`, or add a [defaultRequest] block with extra headers,
         * such as `Authorization: Bearer ...` when routing through a gateway.
         *
         * The settings of the provided client take precedence over the SDK defaults:
         *
         * - A header set by the provided client (`Authorization`,
         *   `anthropic-version`) is not replaced by the SDK. The headers which
         *   are not set are added, as [defaultRequest] blocks accumulate.
         * - If the provided client installs `HttpRequestRetry`, this retry policy
         *   is used as it is, instead of the SDK one.
         *
         * Do not install `ContentNegotiation` in the provided client, as it would
         * take precedence over the JSON format required by the Anthropic API.
         */
        var httpClient: HttpClient? = null

        operator fun Beta.unaryPlus() {
            anthropicBeta += this.id
        }

        /**
         * Additional configuration applied to the underlying ktor [HttpClient]
         * after all the SDK defaults.
         */
        @Deprecated("Provide a preconfigured HttpClient via the httpClient property instead")
        var httpClientConfig: HttpClientConfig<*>.() -> Unit = {}

        /**
         * Creates the [HttpClient] configured for the Anthropic API according to this config.
         *
         * @throws AnthropicConfigException if the API key is neither specified, nor provided by the environment.
         */
        @Suppress("DEPRECATION")
        fun httpClient(): HttpClient {
            val base = httpClient
            val extraConfig = httpClientConfig
            return base?.config {
                installAnthropic(this@Config, base)
                extraConfig()
            }
                ?: HttpClient {
                    installAnthropic(this@Config, base = null)
                    extraConfig()
                }
        }

        internal fun resolveApiKey(): String = apiKey
            ?: envApiKey
            ?: throw AnthropicConfigException(missingApiKeyMessage)

    }

    @Suppress("unused")
    enum class Beta(val id: String) {
        OUTPUT_128K_2025_02_19("output-128k-2025-02-19"),
        OUTPUT_300K_2026_03_24("output-300k-2026-03-24"),
        COMPUTER_USE_2025_01_24("computer-use-2025-01-24"),
        COMPUTER_USE_2024_10_22("computer-use-2024-10-22"),
        WEB_SEARCH_2025_03_05("web-search-2025-03-05"),
        WEB_FETCH_2025_09_10("web-fetch-2025-09-10")
    }

    val apiKey: String = config.resolveApiKey()
    val anthropicVersion: String = config.anthropicVersion
    val anthropicBeta: String? = config.anthropicBeta.toBetaHeader()
    val baseUrl: String = config.baseUrl
    val defaultModel: String = config.defaultModel
    val defaultMaxTokens: Int = config.defaultMaxTokens
    val defaultTools: List<Tool>? = config.defaultTools
    val directBrowserAccess: Boolean = config.directBrowserAccess
    val logLevel: LogLevel = config.logLevel
    val useAuthorizationBearerHeader: Boolean = config.useAuthorizationBearerHeader

    // built with URLBuilder, so that the path, the query and the fragment of the baseUrl are preserved
    private val messagesUrl: String = URLBuilder(baseUrl)
        .appendPathSegments("v1", "messages")
        .buildString()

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

/**
 * Configures the ktor [HttpClient] for the Anthropic API: the required plugins,
 * the retry policy and the default headers.
 *
 * The [config] is read once, when this function is called, so later changes
 * to it do not affect the client.
 *
 * Note: the SDK settings are applied on top of what is already configured in
 * this [HttpClientConfig]. To let the settings of an existing client take precedence,
 * pass it as [Anthropic.Config.httpClient] instead.
 *
 * @throws AnthropicConfigException if the API key is neither specified, nor provided by the environment.
 */
fun HttpClientConfig<*>.installAnthropic(
    config: Anthropic.Config
) {
    installAnthropic(config, base = null)
}

/**
 * @param base the client provided by the user, which the configured client
 *   is derived from. Its settings take precedence over the SDK defaults.
 */
internal fun HttpClientConfig<*>.installAnthropic(
    config: Anthropic.Config,
    base: HttpClient?
) {

    // the config is mutable, therefore everything is read up front
    val apiKey = config.resolveApiKey()
    val useAuthorizationBearerHeader = config.useAuthorizationBearerHeader
    val anthropicVersion = config.anthropicVersion
    val anthropicBeta = config.anthropicBeta.toBetaHeader()
    val directBrowserAccess = config.directBrowserAccess
    val logLevel = config.logLevel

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

    if (logLevel != LogLevel.NONE) {
        install(Logging) {
            level = logLevel
        }
    }

    // a config block added here runs after the one of the base client and would
    // override it, so the retry policy of the base client is left as it is
    if (base?.pluginOrNull(HttpRequestRetry) == null) {
        install(HttpRequestRetry) {
            exponentialDelay()
            maxRetries = 5
            retryIf { _, response ->
                response.status in retriableStatusCodes || response.status.value >= 500
            }
        }
    }

    defaultRequest {
        // at this point the headers of the request and of the base client are already set
        if (useAuthorizationBearerHeader) {
            headers.appendIfAbsent(HttpHeaders.Authorization, "Bearer $apiKey")
        }
        headers.appendIfAbsent("anthropic-version", anthropicVersion)
        if (anthropicBeta != null) {
            header("anthropic-beta", anthropicBeta)
        }
        if (directBrowserAccess) {
            header("anthropic-dangerous-direct-browser-access", true)
        }
    }

}

private fun HeadersBuilder.appendIfAbsent(name: String, value: String) {
    if (!contains(name)) {
        append(name, value)
    }
}

private fun List<String>.toBetaHeader(): String? = if (isEmpty()) null else joinToString(",")

private val retriableStatusCodes = setOf<HttpStatusCode>(
    RequestTimeout,
    Conflict,
    TooManyRequests,
    InternalServerError
)
