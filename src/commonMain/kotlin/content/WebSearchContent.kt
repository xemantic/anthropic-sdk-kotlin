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
import com.xemantic.ai.anthropic.json.WebSearchContentSerializer
import com.xemantic.ai.anthropic.tool.WebSearch
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable(with = WebSearchServerToolUseSerializer::class)
@KeepGeneratedSerializer
@DataApi
class WebSearchServerToolUse(
    override val id: String,
    override val name: String = "web_search",
    override val input: WebSearch.Input,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : ServerToolUse<WebSearch.Input>() {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

@Serializable(with = WebSearchToolResultSerializer::class)
@KeepGeneratedSerializer
@SerialName("web_search_tool_result")
@DataApi
class WebSearchToolResult(
    @SerialName("tool_use_id")
    val toolUseId: String,
    val content: WebSearchContent,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : Content() {

    @Serializable(with = WebSearchContentSerializer::class)
    sealed interface WebSearchContent

    @DataApi
    class Results(
        val results: List<WebSearchResult>
    ) : WebSearchContent

    @Serializable
    @SerialName("web_search_tool_result_error")
    @DataApi
    class Error(
        @SerialName("error_code")
        val errorCode: Code
    ) : WebSearchContent {

        @Serializable
        enum class Code {

            @SerialName("too_many_requests")
            TOO_MANY_REQUESTS,

            @SerialName("invalid_input")
            INVALID_INPUT,

            @SerialName("max_uses_exceeded")
            MAX_USES_EXCEEDED,

            @SerialName("query_too_long")
            QUERY_TOO_LONG,

            @SerialName("unavailable")
            UNAVAILABLE

        }

    }

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

    companion object

}

@Serializable
@SerialName("web_search_result")
@DataApi
class WebSearchResult(
    val title: String,
    val url: String,
    @SerialName("encrypted_content")
    val encryptedContent: String,
    @SerialName("page_age")
    val pageAge: String? = null
)

/**
 * Keeps the JSON properties not declared by the [WebSearchServerToolUse]
 * in its [WebSearchServerToolUse.additionalProperties].
 */
object WebSearchServerToolUseSerializer : AdditionalPropertiesSerializer<WebSearchServerToolUse>(
    WebSearchServerToolUse.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [WebSearchToolResult]
 * in its [WebSearchToolResult.additionalProperties].
 */
object WebSearchToolResultSerializer : AdditionalPropertiesSerializer<WebSearchToolResult>(
    WebSearchToolResult.generatedSerializer()
)
