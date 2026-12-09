/*
 * Copyright 2024-2025 Kazimierz Pogoda / Xemantic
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

package com.xemantic.ai.anthropic.tool

import com.xemantic.ai.anthropic.cache.CacheControl
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * The web fetch server tool.
 *
 * @property type the versioned type of the tool.
 * @property additionalProperties the JSON properties not declared by this class.
 */
@Serializable(with = WebFetchSerializer::class)
@KeepGeneratedSerializer
@DataApi
class WebFetch(
    override val name: String = "web_fetch",
    override val type: String = "web_fetch_20250910",
    @SerialName("max_uses")
    val maxUses: Int? = null,
    @SerialName("allowed_domains")
    val allowedDomains: List<String>? = null,
    @SerialName("blocked_domains")
    val blockedDomains: List<String>? = null,
    val citations: Citations? = null,
    @SerialName("max_content_tokens")
    val maxContentTokens: Int? = null,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    val additionalProperties: Map<String, JsonElement?>? = null
) : BuiltInTool<WebFetch.Input>() {

    /**
     * Citations configuration for web fetch results.
     *
     * @param enabled Whether to include source citations in responses
     */
    @Serializable
    @DataApi
    class Citations(
        val enabled: Boolean = true
    )

    /**
     * Input for the web fetch tool.
     * This class is typically not created directly by users, as Claude generates
     * the fetch request based on the conversation context.
     *
     * @param url The URL to fetch content from
     */
    @Serializable
    @DataApi
    class Input(
        val url: String
    )

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

    companion object

}

/**
 * Keeps the JSON properties not declared by the [WebFetch]
 * in its [WebFetch.additionalProperties].
 */
object WebFetchSerializer : AdditionalPropertiesSerializer<WebFetch>(
    WebFetch.generatedSerializer()
)
