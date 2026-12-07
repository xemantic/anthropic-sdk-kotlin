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

import com.xemantic.ai.anthropic.content.Text
import com.xemantic.ai.anthropic.cost.AnthropicPricing
import com.xemantic.ai.anthropic.cost.Rates
import com.xemantic.ai.anthropic.error.AnthropicApiException
import com.xemantic.ai.anthropic.message.Role
import com.xemantic.ai.anthropic.message.StopReason
import com.xemantic.ai.anthropic.test.testAnthropic
import com.xemantic.ai.money.Money
import com.xemantic.ai.money.ZERO
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.isBrowserPlatform
import com.xemantic.kotlin.test.should
import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.*
import io.ktor.client.request.*
import io.ktor.http.*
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
            have(role == Role.ASSISTANT)
            have("claude" in model)
            have(stopReason == StopReason.END_TURN)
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
    fun `should receive an introduction from the default model`() = runTest {
        // given
        // not testAnthropic(), as the model which is default for the SDK users is under test
        val anthropic = Anthropic {
            directBrowserAccess = isBrowserPlatform
        }

        // when
        val response = anthropic.messages.create {
            +"Hello World! What's your name?"
            maxTokens = 2048
        }

        // then
        response should {
            have(role == Role.ASSISTANT)
            have(Model.DEFAULT.id in model)
            have(stopReason == StopReason.END_TURN)
            have(content.filterIsInstance<Text>().any { "Claude" in it.text })
        }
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
            have(role == Role.ASSISTANT)
            have("claude" in model)
            have(stopReason == StopReason.END_TURN)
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
            have(role == Role.ASSISTANT)
            have("claude" in model)
            have(stopReason == StopReason.END_TURN)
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
            have(role == Role.ASSISTANT)
            have(model == haiku.id)
            have(stopReason == StopReason.END_TURN)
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
        val otherModel = Model(
            id = "claude-haiku-4-5-20251001",
            contextWindow = 200000,
            maxOutput = 64000,
            messageBatchesApi = true,
            pricing = AnthropicPricing(
                standardRates = Rates {
                    inputTokens = "1".dollarsPerMillion
                    outputTokens = "5".dollarsPerMillion
                }
            ),
            cacheMinTokens = 4096
        )

        // when
        val response = anthropic.messages.create {
            model(otherModel)
            +"Hello World! What's your name?"
        }

        // then
        response should {
            have(role == Role.ASSISTANT)
            have(model == "claude-haiku-4-5-20251001")
            have(stopReason == StopReason.END_TURN)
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
            have(role == Role.ASSISTANT)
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
            httpClient = HttpClient(MockEngine {
                if (++requestCount == 1) respondOverloaded() else respondMessage()
            })
        }

        // when
        val response = anthropic.messages.create { +"Hi" }

        // then
        assert(requestCount == 2)
        assert(response.role == Role.ASSISTANT)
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
    fun `should default maxTokens to max output of the default model`() {
        // given
        val config = Anthropic.Config()

        // when
        val maxTokens = config.defaultMaxTokens

        // then
        assert(maxTokens == Model.DEFAULT.maxOutput)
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
        val anthropic = Anthropic {
            apiKey = "test-api-key"
            baseUrl = "https://api.example.com/anthropic"
            +Anthropic.Beta.WEB_SEARCH_2025_03_05
            +Anthropic.Beta.WEB_FETCH_2025_09_10
            defaultModel(Model.CLAUDE_HAIKU_4_5_20251001)
            httpClient = HttpClient(MockEngine { respondMessage() })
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
