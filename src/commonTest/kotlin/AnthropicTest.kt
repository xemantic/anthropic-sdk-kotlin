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

import com.xemantic.ai.anthropic.message.model
import com.xemantic.ai.anthropic.message.system
import com.xemantic.ai.anthropic.content.Text
import com.xemantic.ai.anthropic.cost.AnthropicPricing
import com.xemantic.ai.anthropic.cost.Rates
import com.xemantic.ai.anthropic.error.AnthropicApiException
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.ai.anthropic.message.MessageRequest
import com.xemantic.ai.anthropic.message.MessageRequestBuilder
import com.xemantic.ai.anthropic.message.StopReason
import com.xemantic.ai.anthropic.content.unaryPlus
import com.xemantic.ai.anthropic.test.testAnthropic
import com.xemantic.ai.money.Money
import com.xemantic.ai.money.ZERO
import com.xemantic.kotlin.test.*
import io.ktor.client.*
import io.ktor.client.engine.*
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.plugins.sse.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.http.content.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.utils.io.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFailsWith

class AnthropicTest {

    @Test
    fun `should receive an introduction from Claude`() = runTest {
        // given
        val anthropic = testAnthropic()

        // when
        val response = anthropic.messages.create {
            +"Hello World! What's your name?"
        }

        // then
        response should {
            have(role == "assistant")
            have("claude" in model)
            have(stopReason == StopReason.EndTurn)
            have(content.size == 1)
            content[0] should {
                be<Text>()
                have("Claude" in text)
            }
            have(stopSequence == null)
            usage should {
                have(inputTokens == 15)
                have(outputTokens > 0)
            }
        }
    }

    @Test
    fun `should require the model when neither the request nor the config specifies it`() = runTest {
        // given
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            httpClient = HttpClient(MockEngine { respondMessage() })
        }

        // when
        val exception = assertFailsWith<IllegalArgumentException> {
            anthropic.messages.create {
                +"Hi"
            }
        }

        // then
        assert("model" in exception.message!!)
    }

    @Test
    fun `should use topK and temperature`() = runTest {
        // given
        val anthropic = testAnthropic {
            // sampling parameters are rejected by the default API version
            anthropicVersion = LEGACY_ANTHROPIC_VERSION
        }

        // when
        val response = anthropic.messages.create {
            +"Hello World! What's your name?"
            model = Model.CLAUDE_HAIKU_4_5_20251001.id
            topK = 40
            temperature = 0.3 // topP and temperature cannot be set together on current models
        }

        // then
        response should {
            have(role == "assistant")
            have("claude" in model)
            have(stopReason == StopReason.EndTurn)
            have(content.size == 1)
            content[0] should {
                be<Text>()
                have("Claude" in text)
            }
            have(stopSequence == null)
            usage should {
                have(inputTokens == 15)
                have(outputTokens > 0)
            }
        }
    }

    @Test
    fun `should use topK and topP`() = runTest {
        // given
        val anthropic = testAnthropic {
            // sampling parameters are rejected by the default API version
            anthropicVersion = LEGACY_ANTHROPIC_VERSION
        }

        // when
        val response = anthropic.messages.create {
            +"Hello World! What's your name?"
            model = Model.CLAUDE_HAIKU_4_5_20251001.id
            topK = 40
            topP = 0.7 // topP and temperature cannot be set together on current models
        }

        // then
        response should {
            have(role == "assistant")
            have("claude" in model)
            have(stopReason == StopReason.EndTurn)
            have(content.size == 1)
            content[0] should {
                be<Text>()
                have("Claude" in text)
            }
            have(stopSequence == null)
            usage should {
                have(inputTokens == 15)
                have(outputTokens > 0)
            }
        }
    }

    @Test
    fun `should receive Usage and allow Cost calculation from chosen model`() = runTest {
        // given
        val anthropic = testAnthropic()
        val haiku = Model.CLAUDE_HAIKU_4_5_20251001

        // when
        val response = anthropic.messages.create {
            +"Hello Claude! I am testing the amount of input and output tokens."
            model(haiku)
        }
        val cost = haiku.costOf(response.usage)

        // then
        response should {
            have(role == "assistant")
            have(model == haiku.id)
            have(stopReason == StopReason.EndTurn)
            have(content.size == 1)
            have(stopSequence == null)
            usage should {
                have(inputTokens == 21)
                have(outputTokens > 0)
                have(cacheCreationInputTokens == 0)
                have(cacheReadInputTokens == 0)
            }
        }
        cost should {
            have(inputTokens == Money("0.000021"))
            have(outputTokens >= Money.ZERO && outputTokens <= Money("0.001"))
            have(cache5mCreationInputTokens == Money.ZERO)
            have(cache1hCreationInputTokens == Money.ZERO)
            have(cacheReadInputTokens == Money.ZERO)
        }
    }

    @Test
    fun `should use system prompt`() = runTest {
        // given
        val anthropic = testAnthropic()

        // when
        val response = anthropic.messages.create {
            system("This is an integration test of Anthropic API response. Whatever the person (caller) says, answer \"HAHAHA\"")
            +"Hello World! What's your name?"
            maxTokens = 1024
        }

        // then
        response should {
            have(content.size == 1)
            content[0] should {
                be<Text>()
                have(text == "HAHAHA")
            }
        }
    }

    @Test
    fun `should return error when error is expected`() = runTest {
        // given
        val anthropic = testAnthropic()

        // when
        val exception = assertFailsWith<AnthropicApiException> {
            anthropic.messages.create {
                maxTokens = 1000000000
                +"Foo"
            }
        }

        // then
        exception should {
            have(httpStatusCode == HttpStatusCode.BadRequest)
            error should {
                have(type == "invalid_request_error")
                have(message == "max_tokens: 1000000000 > 64000, which is the maximum allowed number of output tokens for claude-haiku-4-5-20251001")
            }
        }
    }

    @Test
    fun `should use external model definition`() = runTest {
        // given
        val anthropic = testAnthropic()
        val otherModel = Model {
            id = "claude-haiku-4-5-20251001"
            contextWindow = 200000
            maxOutput = 64000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "1".dollarsPerMillion
                    outputTokens = "5".dollarsPerMillion
                }
            }
            cacheMinTokens = 4096
        }

        // when
        val response = anthropic.messages.create {
            model(otherModel)
            +"Hello World! What's your name?"
        }

        // then
        response should {
            have(role == "assistant")
            have(model == "claude-haiku-4-5-20251001")
            have(stopReason == StopReason.EndTurn)
            have(content.size == 1)
            content[0] should {
                be<Text>()
                have("Claude" in text)
            }
            have(stopSequence == null)
            usage should {
                have(inputTokens == 15)
                have(outputTokens > 0)
            }
        }
    }

    private val mockMessageResponse = /* language=json */ """
        {
          "type": "message",
          "id": "msg_test",
          "role": "assistant",
          "content": [{"type": "text", "text": "Hello!"}],
          "model": "claude-haiku-4-5-20251001",
          "stop_reason": "end_turn",
          "stop_sequence": null,
          "usage": {"input_tokens": 1, "output_tokens": 1}
        }
    """.trimIndent()

    private fun MockRequestHandleScope.respondMessage() = respond(
        content = mockMessageResponse,
        status = HttpStatusCode.OK,
        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
    )

    @Test
    fun `should use provided HttpClient for API calls`() = runTest {
        // given
        var requestCount = 0
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(MockEngine {
                requestCount++
                respondMessage()
            })
        }

        // when
        val response = anthropic.messages.create { +"Hi" }

        // then
        assert(requestCount == 1)
        response should {
            have(role == "assistant")
            have(content.size == 1)
            content[0] should {
                be<Text>()
                have(text == "Hello!")
            }
        }
    }

    @Test
    fun `should allow customizing HTTP request headers via provided HttpClient`() = runTest {
        // given
        val capturedHeaders = mutableMapOf<String, List<String>>()
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(MockEngine { request ->
                request.headers.entries().forEach { [key, values] ->
                    capturedHeaders[key] = values
                }
                respondMessage()
            }) {
                defaultRequest {
                    header("X-Custom-Header", "custom-value")
                }
            }
        }

        // when
        anthropic.messages.create { +"Hi" }

        // then
        capturedHeaders should {
            have(get("Authorization") == listOf("Bearer test-api-key"))
            have(get("x-api-key") == null)
            have(get("X-Custom-Header") == listOf("custom-value"))
        }
    }

    @Test
    fun `should not replace headers set by provided HttpClient`() = runTest {
        // given
        val capturedHeaders = mutableMapOf<String, List<String>>()
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(MockEngine { request ->
                request.headers.entries().forEach { [key, values] ->
                    capturedHeaders[key] = values
                }
                respondMessage()
            }) {
                defaultRequest {
                    header("Authorization", "Bearer custom-token")
                    header("anthropic-version", "custom-version")
                }
            }
        }

        // when
        anthropic.messages.create { +"Hi" }

        // then
        capturedHeaders should {
            have(get("Authorization") == listOf("Bearer custom-token"))
            have(get("anthropic-version") == listOf("custom-version"))
        }
    }

    @Test
    fun `should send API key only in x-api-key header set by provided HttpClient`() = runTest {
        // given
        val capturedHeaders = mutableMapOf<String, List<String>>()
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            useAuthorizationBearerHeader = false
            httpClient = HttpClient(MockEngine { request ->
                request.headers.entries().forEach { [key, values] ->
                    capturedHeaders[key] = values
                }
                respondMessage()
            }) {
                defaultRequest {
                    header("x-api-key", "test-api-key")
                }
            }
        }

        // when
        anthropic.messages.create { +"Hi" }

        // then
        capturedHeaders should {
            have(get("x-api-key") == listOf("test-api-key"))
            have(get("Authorization") == null)
        }
    }

    @Test
    @Suppress("DEPRECATION")
    fun `should not duplicate Authorization header set via deprecated httpClientConfig`() = runTest {
        // given
        val capturedHeaders = mutableMapOf<String, List<String>>()
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(MockEngine { request ->
                request.headers.entries().forEach { [key, values] ->
                    capturedHeaders[key] = values
                }
                respondMessage()
            })
            httpClientConfig = {
                defaultRequest {
                    header("Authorization", "Bearer gateway-token")
                    header("X-Custom-Header", "custom-value")
                }
            }
        }

        // when
        anthropic.messages.create { +"Hi" }

        // then
        capturedHeaders should {
            have(get("Authorization") == listOf("Bearer gateway-token"))
            have(get("anthropic-version") == listOf(DEFAULT_ANTHROPIC_VERSION))
            have(get("X-Custom-Header") == listOf("custom-value"))
        }
    }

    @Test
    @Suppress("DEPRECATION")
    fun `should let deprecated httpClientConfig override the retry policy`() = runTest {
        // given
        var requestCount = 0
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(MockEngine {
                requestCount++
                respondOverloaded()
            })
            httpClientConfig = {
                install(HttpRequestRetry) {
                    noRetry()
                }
            }
        }

        // when
        val exception = assertFailsWith<AnthropicApiException> {
            anthropic.messages.create { +"Hi" }
        }

        // then
        assert(requestCount == 1)
        assert(exception.httpStatusCode == HttpStatusCode.ServiceUnavailable)
    }

    private suspend fun captureMaxTokens(
        config: Anthropic.Config.() -> Unit = {},
        request: MessageRequestBuilder.() -> Unit = {}
    ): Int? {
        var maxTokens: Int? = null
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            httpClient = HttpClient(MockEngine { httpRequest ->
                val body = (httpRequest.body as TextContent).text
                maxTokens = anthropicJson.decodeFromString<MessageRequest>(body).maxTokens
                respondMessage()
            })
            config()
        }
        anthropic.messages.create {
            +"Hi"
            request()
        }
        return maxTokens
    }

    @Test
    fun `should send max output of the default model as max_tokens`() = runTest {
        // given
        // a request which does not specify the model
        val haiku = Model.CLAUDE_HAIKU_4_5_20251001

        // when
        val maxTokens = captureMaxTokens(
            config = { defaultModel(haiku) }
        )

        // then
        assert(maxTokens == haiku.maxOutput)
    }

    @Test
    fun `should send max output of the predefined model specified by id in the request`() = runTest {
        // given
        val haiku = Model.CLAUDE_HAIKU_4_5_20251001

        // when
        val maxTokens = captureMaxTokens(
            request = { model = haiku.id }
        )

        // then
        assert(maxTokens == haiku.maxOutput)
    }

    @Test
    fun `should send fallback max_tokens for unknown model specified by id in the request`() = runTest {
        // given
        val modelId = "some-model-of-another-provider"

        // when
        val maxTokens = captureMaxTokens(
            request = { model = modelId }
        )

        // then
        assert(maxTokens == UNKNOWN_MODEL_DEFAULT_MAX_TOKENS)
    }

    @Test
    fun `should send explicit default maxTokens when the request changes the model`() = runTest {
        // given
        val haiku = Model.CLAUDE_HAIKU_4_5_20251001

        // when
        val maxTokens = captureMaxTokens(
            config = { defaultMaxTokens = 1000 },
            request = { model = haiku.id }
        )

        // then
        assert(maxTokens == 1000)
    }

    @Test
    fun `should send max output of the Model specified in the request instead of default maxTokens`() = runTest {
        // given
        val haiku = Model.CLAUDE_HAIKU_4_5_20251001

        // when
        val maxTokens = captureMaxTokens(
            config = { defaultMaxTokens = 1000 },
            request = { model(haiku) }
        )

        // then
        assert(maxTokens == haiku.maxOutput)
    }

    @Test
    fun `should send max output of the Model specified in the request`() = runTest {
        // given
        val customModel = Model.CLAUDE_HAIKU_4_5_20251001.copy { maxOutput = 4242 }

        // when
        val maxTokens = captureMaxTokens(
            request = { model(customModel) }
        )

        // then
        assert(maxTokens == 4242)
    }

    @Test
    fun `should overwrite maxTokens specified by the request before the Model`() = runTest {
        // given
        val haiku = Model.CLAUDE_HAIKU_4_5_20251001

        // when
        val maxTokens = captureMaxTokens(
            request = {
                maxTokens = 42
                model(haiku)
            }
        )

        // then
        assert(maxTokens == haiku.maxOutput)
    }

    @Test
    fun `should send maxTokens specified by the request after the Model`() = runTest {
        // given
        val haiku = Model.CLAUDE_HAIKU_4_5_20251001

        // when
        val maxTokens = captureMaxTokens(
            request = {
                model(haiku)
                maxTokens = 42
            }
        )

        // then
        assert(maxTokens == 42)
    }

    @Test
    fun `should send maxTokens specified by the request`() = runTest {
        // given
        val haiku = Model.CLAUDE_HAIKU_4_5_20251001

        // when
        val maxTokens = captureMaxTokens(
            request = {
                model = haiku.id
                maxTokens = 42
            }
        )

        // then
        assert(maxTokens == 42)
    }

    @Test
    fun `should derive default maxTokens from predefined model specified by id`() {
        // given
        val config = Anthropic.Config()

        // when
        config.defaultModel = Model.CLAUDE_OPUS_4_1_20250805.id

        // then
        assert(config.defaultMaxTokens == Model.CLAUDE_OPUS_4_1_20250805.maxOutput)
    }

    @Test
    fun `should throw AnthropicApiException when error response is not JSON`() = runTest {
        // given
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(MockEngine {
                respond(
                    content = "<html>404 Not Found</html>",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Text.Html.toString())
                )
            })
        }

        // when
        val exception = assertFailsWith<AnthropicApiException> {
            anthropic.messages.create { +"Hi" }
        }

        // then
        exception should {
            have(httpStatusCode == HttpStatusCode.NotFound)
            error should {
                have(type == UNRECOGNIZED_ERROR_TYPE)
                have(message == "<html>404 Not Found</html>")
            }
        }
    }

    @Test
    fun `should throw AnthropicApiException when server error response is not JSON`() = runTest {
        // given
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(MockEngine {
                respond(
                    content = "Bad Gateway",
                    status = HttpStatusCode.BadGateway
                )
            }) {
                install(HttpRequestRetry) {
                    noRetry()
                }
            }
        }

        // when
        val exception = assertFailsWith<AnthropicApiException> {
            anthropic.messages.create { +"Hi" }
        }

        // then
        exception should {
            have(httpStatusCode == HttpStatusCode.BadGateway)
            error should {
                have(type == UNRECOGNIZED_ERROR_TYPE)
                have(message == "Bad Gateway")
            }
        }
    }

    @Test
    fun `should not log the API key`() = runTest {
        // given
        val logs = mutableListOf<String>()
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            logLevel = LogLevel.HEADERS
            httpClient = HttpClient(MockEngine { respondMessage() }) {
                install(Logging) {
                    logger = object : Logger {
                        override fun log(message: String) {
                            logs += message
                        }
                    }
                }
                defaultRequest {
                    header("x-api-key", "test-api-key")
                }
            }
        }

        // when
        anthropic.messages.create { +"Hi" }

        // then
        val log = logs.joinToString("\n")
        assert("Authorization" in log)
        assert("x-api-key" in log)
        assert("test-api-key" !in log)
    }

    @Test
    fun `should not log the API key with Logging of provided HttpClient`() = runTest {
        // given
        val logs = mutableListOf<String>()
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            // the logLevel is not set
            httpClient = HttpClient(MockEngine { respondMessage() }) {
                install(Logging) {
                    level = LogLevel.HEADERS
                    logger = object : Logger {
                        override fun log(message: String) {
                            logs += message
                        }
                    }
                }
            }
        }

        // when
        anthropic.messages.create { +"Hi" }

        // then
        val log = logs.joinToString("\n")
        assert("Authorization" in log)
        assert("test-api-key" !in log)
    }

    @Test
    fun `should throw AnthropicApiException when provided HttpClient expects success`() = runTest {
        // given
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(SseCapableMockEngine {
                respond(
                    content = /* language=json */ """
                        {
                          "type": "error",
                          "error": {"type": "invalid_request_error", "message": "Invalid"}
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.BadRequest,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }) {
                expectSuccess = true
            }
        }

        // when
        val createException = assertFailsWith<AnthropicApiException> {
            anthropic.messages.create { +"Hi" }
        }
        val streamException = assertFailsWith<AnthropicApiException> {
            anthropic.messages.stream { +"Hi" }.collect()
        }

        // then
        createException should {
            have(httpStatusCode == HttpStatusCode.BadRequest)
            have(error.type == "invalid_request_error")
        }
        streamException should {
            have(httpStatusCode == HttpStatusCode.BadRequest)
            have(error.type == "invalid_request_error")
        }
    }

    @Test
    fun `should throw AnthropicApiException when stream fails with server error`() = runTest {
        // given
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(SseCapableMockEngine { respondOverloaded() }) {
                install(HttpRequestRetry) {
                    noRetry()
                }
            }
        }

        // when
        val exception = assertFailsWith<AnthropicApiException> {
            anthropic.messages.stream { +"Hi" }.collect()
        }

        // then
        exception should {
            have(httpStatusCode == HttpStatusCode.ServiceUnavailable)
            have(error.type == "overloaded_error")
        }
    }

    @Test
    fun `should use Anthropic JSON format when provided HttpClient installs ContentNegotiation`() = runTest {
        // given
        var requestBody: String? = null
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(MockEngine { request ->
                requestBody = (request.body as TextContent).text
                respond(
                    // a key unknown to the SDK, rejected by the default Json
                    content = mockMessageResponse.replace("\"type\": \"message\",", "\"type\": \"message\", \"future\": 1,"),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }) {
                install(ContentNegotiation) {
                    json() // encodes nulls and skips defaults, unlike the anthropicJson
                }
            }
        }

        // when
        val response = anthropic.messages.create { +"Hi" }

        // then
        assert(response.text == "Hello!")
        requestBody!! should {
            have("null" !in this)
            have("\"type\":\"text\"" in this)
        }
    }

    private fun MockRequestHandleScope.respondOverloaded() = respond(
        content = /* language=json */ """
            {
              "type": "error",
              "error": {"type": "overloaded_error", "message": "Overloaded"}
            }
        """.trimIndent(),
        status = HttpStatusCode.ServiceUnavailable,
        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
    )

    @Test
    fun `should use retry policy of provided HttpClient`() = runTest {
        // given
        var requestCount = 0
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(MockEngine {
                requestCount++
                respondOverloaded()
            }) {
                install(HttpRequestRetry) {
                    noRetry()
                }
            }
        }

        // when
        val exception = assertFailsWith<AnthropicApiException> {
            anthropic.messages.create { +"Hi" }
        }

        // then
        assert(requestCount == 1)
        exception should {
            have(httpStatusCode == HttpStatusCode.ServiceUnavailable)
            have(error.type == "overloaded_error")
        }
    }

    @Test
    fun `should retry server errors when provided HttpClient has no retry policy`() = runTest {
        // given
        var requestCount = 0
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(MockEngine {
                if (++requestCount == 1) respondOverloaded() else respondMessage()
            })
        }

        // when
        val response = anthropic.messages.create { +"Hi" }

        // then
        assert(requestCount == 2)
        assert(response.role == "assistant")
    }

    @Test
    fun `should fail to install Anthropic in HttpClient when API key is not available`() {
        if (envApiKey != null) return // the key from the environment would be used
        // given
        val config = Anthropic.Config()

        // when
        val exception = assertFailsWith<AnthropicConfigException> {
            HttpClient(MockEngine { respondMessage() }) {
                installAnthropic(config)
            }
        }

        // then
        assert(exception.message == missingApiKeyMessage)
    }

    @Test
    fun `should not be affected by Config changes after installing Anthropic in HttpClient`() = runTest {
        // given
        var apiKeyHeader: String? = null
        val config = Anthropic.Config().apply {
            apiKey = "test-api-key"
        }
        val client = HttpClient(MockEngine { request ->
            apiKeyHeader = request.headers["Authorization"]
            respondMessage()
        }) {
            installAnthropic(config)
        }
        config.apiKey = "changed-api-key"

        // when
        client.post("https://api.example.com/v1/messages")

        // then
        assert(apiKeyHeader == "Bearer test-api-key")
    }

    @Test
    fun `should have no default maxTokens when there is no default model`() {
        // given
        val config = Anthropic.Config()

        // when
        val maxTokens = config.defaultMaxTokens

        // then
        assert(maxTokens == null)
    }

    @Test
    fun `should not derive default maxTokens from the default model when model is specified by id`() {
        // given
        val config = Anthropic.Config()

        // when
        config.defaultModel = "some-model-of-another-provider"

        // then
        assert(config.defaultMaxTokens == UNKNOWN_MODEL_DEFAULT_MAX_TOKENS)
    }

    @Test
    fun `should use default maxTokens specified explicitly`() {
        // given
        val config = Anthropic.Config()

        // when
        config.defaultMaxTokens = 32000
        config.defaultModel = "some-model-of-another-provider"

        // then
        assert(config.defaultMaxTokens == 32000)
    }

    @Test
    fun `should overwrite default maxTokens when a Model is set as default`() {
        // given
        val config = Anthropic.Config()

        // when
        config.defaultMaxTokens = 1000
        config.defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)

        // then
        assert(config.defaultMaxTokens == 64000)
    }

    @Test
    fun `should use default maxTokens set after a Model is set as default`() {
        // given
        val config = Anthropic.Config()

        // when
        config.defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
        config.defaultMaxTokens = 1000

        // then
        assert(config.defaultMaxTokens == 1000)
    }

    @Test
    fun `should use max output of the Model set as default`() {
        // given
        val config = Anthropic.Config()

        // when
        config.defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)

        // then
        config should {
            have(defaultModel == "claude-haiku-4-5-20251001")
            have(defaultMaxTokens == 64000)
        }
    }

    @Test
    fun `should expose resolved configuration`() {
        // given
        val mockClient = HttpClient(MockEngine { respondMessage() })

        // when
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            baseUrl = "https://api.example.com/anthropic"
            +Anthropic.Beta.WEB_SEARCH_2025_03_05
            +Anthropic.Beta.WEB_FETCH_2025_09_10
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = mockClient
        }

        // then
        anthropic should {
            have(apiKey == "test-api-key")
            have(baseUrl == "https://api.example.com/anthropic")
            have(anthropicVersion == DEFAULT_ANTHROPIC_VERSION)
            have(anthropicBeta == "web-search-2025-03-05,web-fetch-2025-09-10")
            have(defaultModel == "claude-haiku-4-5-20251001")
            have(defaultMaxTokens == 64000)
        }
    }

    @Test
    fun `should send multiple betas as a comma-separated anthropic-beta header`() = runTest {
        // given
        var betaHeader: String? = null
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            +Anthropic.Beta.WEB_SEARCH_2025_03_05
            +Anthropic.Beta.WEB_FETCH_2025_09_10
            httpClient = HttpClient(MockEngine { request ->
                betaHeader = request.headers["anthropic-beta"]
                respondMessage()
            })
        }

        // when
        anthropic.messages.create { +"Hi" }

        // then
        assert(betaHeader == "web-search-2025-03-05,web-fetch-2025-09-10")
    }

    @Test
    fun `should fall back to API key from the environment when apiKey is set to null`() = runTest {
        // given
        var apiKeyHeader: String? = null
        val anthropic = Anthropic {
            apiKey = null
            httpClient = HttpClient(MockEngine { request ->
                apiKeyHeader = request.headers["Authorization"]
                respondMessage()
            })
        }

        // when
        anthropic.messages.create { +"Hi" }

        // then
        assert(apiKeyHeader != null)
        assert(apiKeyHeader == "Bearer $envApiKey")
    }

    private suspend fun captureMessagesRequestUrl(
        anthropicBaseUrl: String? = null
    ): String {
        var capturedUrl: String? = null
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            if (anthropicBaseUrl != null) {
                baseUrl = anthropicBaseUrl
            }
            httpClient = HttpClient(MockEngine { request ->
                capturedUrl = request.url.toString()
                respondMessage()
            })
        }
        anthropic.messages.create { +"Hi" }
        return capturedUrl!!
    }

    @Test
    fun `should resolve default baseUrl to the Anthropic messages endpoint`() = runTest {
        // given
        // the default baseUrl

        // when
        val url = captureMessagesRequestUrl()

        // then
        assert(url == "https://api.anthropic.com/v1/messages")
    }

    @Test
    fun `should preserve baseUrl path prefix when composing the messages endpoint URL`() = runTest {
        // given
        val baseUrl = "https://api.example.com/anthropic"

        // when
        val url = captureMessagesRequestUrl(baseUrl)

        // then
        assert(url == "https://api.example.com/anthropic/v1/messages")
    }

    @Test
    fun `should preserve baseUrl query parameters when composing the messages endpoint URL`() = runTest {
        // given
        val baseUrl = "https://gateway.example.com/anthropic?api-version=2"

        // when
        val url = captureMessagesRequestUrl(baseUrl)

        // then
        assert(url == "https://gateway.example.com/anthropic/v1/messages?api-version=2")
    }

    @Test
    fun `should not double the slash when baseUrl has a trailing slash`() = runTest {
        // given
        val baseUrl = "https://api.example.com/anthropic/"

        // when
        val url = captureMessagesRequestUrl(baseUrl)

        // then
        assert(url == "https://api.example.com/anthropic/v1/messages")
    }

}

/**
 * The [MockEngine] does not declare the [SSECapability],
 * so it fails every request of `messages.stream` before responding.
 * This engine is enough to respond with an error to such a request.
 */
private class SseCapableMockEngine(
    private val handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
) : HttpClientEngineBase("sse-capable-mock") {

    override val config = HttpClientEngineConfig()

    override val supportedCapabilities: Set<HttpClientEngineCapability<*>> = setOf(SSECapability)

    @InternalAPI
    override suspend fun execute(
        data: HttpRequestData
    ): HttpResponseData = MockRequestHandleScope(callContext()).handler(data)

}
