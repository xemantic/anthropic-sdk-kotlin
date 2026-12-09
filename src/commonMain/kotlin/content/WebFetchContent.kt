/*
 * Copyright 2025-2026 Xemantic contributors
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

package com.xemantic.ai.anthropic.content

import com.xemantic.ai.anthropic.cache.CacheControl
import com.xemantic.ai.anthropic.json.WebFetchContentSerializer
import com.xemantic.ai.anthropic.tool.WebFetch
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlin.time.Instant

@Serializable(with = WebFetchServerToolUseSerializer::class)
@KeepGeneratedSerializer
@DataApi
class WebFetchServerToolUse(
    override val id: String,
    override val name: String = "web_fetch",
    override val input: WebFetch.Input,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : ServerToolUse<WebFetch.Input>() {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

@Serializable(with = WebFetchToolResultSerializer::class)
@KeepGeneratedSerializer
@SerialName("web_fetch_tool_result")
@DataApi
class WebFetchToolResult(
    @SerialName("tool_use_id")
    val toolUseId: String,
    val content: WebFetchContent,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : Content() {

    @Serializable(with = WebFetchContentSerializer::class)
    sealed interface WebFetchContent

    @Serializable
    @SerialName("web_fetch_result")
    @DataApi
    class Result(
        val url: String,
        @SerialName("retrieved_at")
        val retrievedAt: Instant,
        val content: Content
    ) : WebFetchContent

    @Serializable
    @SerialName("web_fetch_tool_result_error")
    @DataApi
    class Error(
        @SerialName("error_code")
        val errorCode: Code
    ) : WebFetchContent {

        @Serializable
        enum class Code {

            @SerialName("invalid_input")
            INVALID_INPUT,

            @SerialName("url_too_long")
            URL_TOO_LONG,

            @SerialName("url_not_allowed")
            URL_NOT_ALLOWED,

            @SerialName("url_not_accessible")
            URL_NOT_ACCESSIBLE,

            @SerialName("too_many_requests")
            TOO_MANY_REQUESTS,

            @SerialName("unsupported_content_type")
            UNSUPPORTED_CONTENT_TYPE,

            @SerialName("max_uses_exceeded")
            MAX_USES_EXCEEDED,

            @SerialName("unavailable")
            UNAVAILABLE

        }

    }

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

    companion object

}

/**
 * Keeps the JSON properties not declared by the [WebFetchServerToolUse]
 * in its [WebFetchServerToolUse.additionalProperties].
 */
object WebFetchServerToolUseSerializer : AdditionalPropertiesSerializer<WebFetchServerToolUse>(
    WebFetchServerToolUse.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [WebFetchToolResult]
 * in its [WebFetchToolResult.additionalProperties].
 */
object WebFetchToolResultSerializer : AdditionalPropertiesSerializer<WebFetchToolResult>(
    WebFetchToolResult.generatedSerializer()
)
