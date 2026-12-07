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
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * A thinking content block containing Claude's internal reasoning process.
 *
 * When extended thinking is enabled, Claude creates thinking blocks where it
 * outputs its step-by-step reasoning before providing the final answer.
 *
 * Note: For Claude 4 models, this represents summarized thinking. The full
 * thinking tokens are still charged but the output is summarized.
 *
 * @property thinking The thinking content (full for Claude 3.7, summarized for Claude 4)
 * @property signature Cryptographic signature verifying the thinking content
 * @property cacheControl Cache control for this content block
 */
@Serializable(with = ThinkingBlockSerializer::class)
@KeepGeneratedSerializer
@SerialName("thinking")
@DataApi
class ThinkingBlock(
    val thinking: String,
    val signature: String?, // technically it cannot be null in the official schema, but Kimi models are returning null here
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : Content() {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

/**
 * A redacted thinking content block.
 *
 * In some cases, thinking content may be redacted or encrypted for privacy
 * or security reasons. This block contains the redacted/encrypted data.
 *
 * @property data The redacted or encrypted thinking data
 * @property cacheControl Cache control for this content block
 */
@Serializable(with = RedactedThinkingBlockSerializer::class)
@KeepGeneratedSerializer
@SerialName("redacted_thinking")
@DataApi
class RedactedThinkingBlock(
    val data: String,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : Content() {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

/**
 * Keeps the JSON properties not declared by the [ThinkingBlock]
 * in its [ThinkingBlock.additionalProperties].
 */
object ThinkingBlockSerializer : AdditionalPropertiesSerializer<ThinkingBlock>(
    ThinkingBlock.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [RedactedThinkingBlock]
 * in its [RedactedThinkingBlock.additionalProperties].
 */
object RedactedThinkingBlockSerializer : AdditionalPropertiesSerializer<RedactedThinkingBlock>(
    RedactedThinkingBlock.generatedSerializer()
)
