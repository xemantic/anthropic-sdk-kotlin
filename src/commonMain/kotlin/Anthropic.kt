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
import com.xemantic.ai.anthropic.error.Error
import com.xemantic.ai.anthropic.error.ErrorResponse
import com.xemantic.ai.anthropic.event.Event
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.ai.anthropic.message.MessageCountTokensRequest
import com.xemantic.ai.anthropic.message.MessageRequest
import com.xemantic.ai.anthropic.message.MessageResponse
import com.xemantic.ai.anthropic.message.MessageTokensCount
import com.xemantic.ai.anthropic.tool.Tool
import io.ktor.client.*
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
import kotlinx.serialization.SerializationException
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
 * if this id is not the one of a predefined [Model], so that the actual
 * output limit is not known to the SDK.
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

        // the max output of the Model passed to the defaultModel function
        private var defaultModelMaxOutput: Int? = null

        var defaultModel: String = Model.DEFAULT.id
            set(value) {
                field = value
                defaultModelMaxOutput = null
            }

        internal var explicitDefaultMaxTokens: Int? = null
            private set

        /**
         * The `max_tokens` of a request which does not specify it.
         *
         * Unless set explicitly, it is the max output of the [defaultModel]:
         * the one of the [Model] passed to the [defaultModel] function, or the one
         * of the predefined [Model] with the same id. For a [defaultModel] specified
         * by an id which is not known to the SDK, it is [UNKNOWN_MODEL_DEFAULT_MAX_TOKENS],
         * because the output limit of such a model is not known.
         *
         * A request which changes the model without specifying `maxTokens`,
         * uses the value set here explicitly, and otherwise the max output
         * resolved in the same way for the model of this request.
         *
         * The value set explicitly is retained when the [defaultModel] changes,
         * no matter if it is specified by an id or as a [Model].
         */
        var defaultMaxTokens: Int
            get() = explicitDefaultMaxTokens
                ?: defaultModelMaxOutput
                ?: knownMaxOutput(defaultModel)
            set(value) {
                explicitDefaultMaxTokens = value
            }

        var logLevel: LogLevel = LogLevel.NONE

        fun defaultModel(model: Model) {
            defaultModel = model.id
            defaultModelMaxOutput = model.maxOutput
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
         * The requests and the responses of the Anthropic API are always
         * serialized by the SDK itself, so a `ContentNegotiation` installed
         * in the provided client does not affect them.
         *
         * If the provided client installs `Logging`, the SDK adds to it
         * the sanitizing of the headers carrying the API key.
         */
        var httpClient: HttpClient? = null

        operator fun Beta.unaryPlus() {
            anthropicBeta += this.id
        }

        /**
         * Additional configuration applied to the underlying ktor [HttpClient]
         * after the plugins installed by the SDK. The headers it sets in
         * a [defaultRequest] block (`Authorization`, `anthropic-version`)
         * are not replaced by the SDK.
         *
         * Note: the headers carrying the API key are not sanitized in the output
         * of a `Logging` plugin installed here, unless the [logLevel] is set,
         * or the plugin is also installed in the provided [httpClient].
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
                installAnthropic(this@Config, base, extraConfig)
            }
                ?: HttpClient {
                    installAnthropic(this@Config, base = null, extraConfig)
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
    private val explicitDefaultMaxTokens: Int? = config.explicitDefaultMaxTokens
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
                resolveMaxTokens()
            }.build()
        )

        private suspend fun create(
            request: MessageRequest
        ): MessageResponse {
            val apiResponse = httpClient.post(messagesUrl) {
                contentType(ContentType.Application.Json)
                setBody(request.toJson())
            }
            if (apiResponse.status != HttpStatusCode.OK) {
                // an error which the validator let through, so that it can be retried
                throw apiResponse.toAnthropicApiException()
            }
            // decoded here, and not with body<Response>(), for the same reason as in toJson()
            val body = apiResponse.bodyAsText()
            return when (val response = anthropicJson.decodeFromString<Response>(body)) {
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

        suspend fun countTokens(
            block: MessageRequest.Builder.() -> Unit
        ): MessageTokensCount {
            val messageRequest = MessageRequest.Builder().apply {
                model = defaultModel
                maxTokens = 1 // Dummy value, won't be sent to API
                if (defaultTools != null) {
                    tools = defaultTools
                }
                block(this)
            }.build()

            val countTokensRequest = MessageCountTokensRequest(
                model = messageRequest.model,
                messages = messageRequest.messages,
                system = messageRequest.system,
                toolChoice = messageRequest.toolChoice,
                tools = messageRequest.tools
            )

            val apiResponse = client.post("/v1/messages/count_tokens") {
                contentType(ContentType.Application.Json)
                setBody(countTokensRequest)
            }
            return apiResponse.body<MessageTokensCount>()
        }

        fun stream(
            block: MessageRequest.Builder.() -> Unit
        ): Flow<Event> = flow {

            val request = MessageRequest.Builder().apply {
                applyDefaults()
                block()
                resolveMaxTokens()
                stream = true
            }.build()

            try {
                httpClient.sse(
                    urlString = messagesUrl,
                    request = {
                        method = HttpMethod.Post
                        contentType(ContentType.Application.Json)
                        setBody(request.toJson())
                    }
                ) {
                    incoming
                        .mapNotNull { it.data }
                        .map { anthropicJson.decodeFromString<Event>(it) }
                        .collect { event -> emit(event) }
                }
            } catch (e: SSEClientException) {
                val cause = e.cause
                if (cause is AnthropicApiException) throw cause
                val response = e.response
                if (response != null && response.status != HttpStatusCode.OK) {
                    // an error which the validator let through, so that it can be retried
                    throw response.toAnthropicApiException()
                }
                throw e
            }
        }

        private fun MessageRequest.Builder.applyDefaults() {
            model = defaultModel
            if (defaultTools != null) {
                tools = defaultTools
            }
        }

        // maxTokens depends on the model, which can be changed by the request
        private fun MessageRequest.Builder.resolveMaxTokens() {
            if (maxTokens != null) return
            val model = model ?: return
            maxTokens = explicitDefaultMaxTokens
                ?: modelMaxOutput // the request specified the model as a Model
                        ?: if (model == defaultModel) defaultMaxTokens else knownMaxOutput(model)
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
 * @param extraConfig the additional configuration, applied after the plugins of the SDK,
 *   but before its default headers, so that the headers it sets take precedence.
 */
internal fun HttpClientConfig<*>.installAnthropic(
    config: Anthropic.Config,
    base: HttpClient?,
    extraConfig: HttpClientConfig<*>.() -> Unit = {}
) {

    // the config is mutable, therefore everything is read up front
    val apiKey = config.resolveApiKey()
    val useAuthorizationBearerHeader = config.useAuthorizationBearerHeader
    val anthropicVersion = config.anthropicVersion
    val anthropicBeta = config.anthropicBeta.toBetaHeader()
    val directBrowserAccess = config.directBrowserAccess
    val logLevel = config.logLevel

    // API errors are reported as AnthropicApiException by the validator below. With expectSuccess
    // enabled in the base client, the default validator of ktor would throw its own exceptions first.
    expectSuccess = false

    // declaration order matters :(
    install(SSE)

    HttpResponseValidator {
        validateResponse { response ->
            if (response.status != HttpStatusCode.OK
                && !(response.status in retriableStatusCodes || response.status.value >= 500)) {
                throw response.toAnthropicApiException()
            }
        }
    }

    install(ContentNegotiation) {
        json(anthropicJson)
    }

    // config blocks of a plugin accumulate, so the Logging
    // of the base client keeps its settings and gets sanitized too
    if (logLevel != LogLevel.NONE || base?.pluginOrNull(Logging) != null) {
        install(Logging) {
            if (logLevel != LogLevel.NONE) {
                level = logLevel
            }
            // the API key must not end up in the logs
            sanitizeHeader { header ->
                header.equals(HttpHeaders.Authorization, ignoreCase = true)
                        || header.equals("x-api-key", ignoreCase = true)
            }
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

    // has to precede the default headers of the SDK, so that they can yield to the ones set here
    extraConfig()

    defaultRequest {
        // at this point the headers of the request, of the base client
        // and of the extraConfig are already set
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

/**
 * The [Error.type] of an error response which is not an Anthropic API error,
 * e.g. an HTML page returned by a proxy or a gateway.
 * The [Error.message] is the body of such a response.
 */
const val UNRECOGNIZED_ERROR_TYPE: String = "unrecognized_error"

// Serialized here, and not by the ContentNegotiation plugin, as the HttpClient provided
// by the user might have this plugin installed already, with another JSON format.
private fun MessageRequest.toJson(): String = anthropicJson.encodeToString(this)

private suspend fun HttpResponse.toAnthropicApiException(): AnthropicApiException {
    val body = readRawBytes().decodeToString()
    val error = try {
        anthropicJson.decodeFromString<ErrorResponse>(body).error
    } catch (_: SerializationException) {
        // not an Anthropic API error, e.g. an HTML page returned by a gateway
        Error(
            type = UNRECOGNIZED_ERROR_TYPE,
            message = body.ifBlank { status.description }
        )
    }
    return AnthropicApiException(
        error = error,
        httpStatusCode = status
    )
}

private fun knownMaxOutput(
    model: String
): Int = Model.predefined(model)?.maxOutput ?: UNKNOWN_MODEL_DEFAULT_MAX_TOKENS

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
