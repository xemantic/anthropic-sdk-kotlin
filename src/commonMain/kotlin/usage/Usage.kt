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

package com.xemantic.ai.anthropic.usage

import com.xemantic.ai.anthropic.json.StringValueSerializer
import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * The inference speed mode used for a request.
 *
 * @param value The value as it appears in the API.
 */
@Serializable(with = SpeedSerializer::class)
sealed class Speed(val value: String) {

    data object Standard : Speed("standard")

    data object Fast : Speed("fast")

    /**
     * A value this version of the SDK does not know.
     */
    class Unknown(value: String) : Speed(value) {

        override fun equals(other: Any?): Boolean =
            other is Unknown && value == other.value

        override fun hashCode(): Int = value.hashCode()

        override fun toString(): String = "Unknown(value=$value)"

    }

}

/**
 * The tier used for a request.
 *
 * @param value The value as it appears in the API.
 */
@Serializable(with = ServiceTierSerializer::class)
sealed class ServiceTier(val value: String) {

    data object Standard : ServiceTier("standard")

    data object Priority : ServiceTier("priority")

    data object Batch : ServiceTier("batch")

    /**
     * A value this version of the SDK does not know.
     */
    class Unknown(value: String) : ServiceTier(value) {

        override fun equals(other: Any?): Boolean =
            other is Unknown && value == other.value

        override fun hashCode(): Int = value.hashCode()

        override fun toString(): String = "Unknown(value=$value)"

    }

}

internal object SpeedSerializer : StringValueSerializer<Speed>(
    serialName = "com.xemantic.ai.anthropic.usage.Speed",
    known = listOf(Speed.Standard, Speed.Fast),
    valueOf = { it.value },
    unknown = { Speed.Unknown(it) }
)

internal object ServiceTierSerializer : StringValueSerializer<ServiceTier>(
    serialName = "com.xemantic.ai.anthropic.usage.ServiceTier",
    known = listOf(ServiceTier.Standard, ServiceTier.Priority, ServiceTier.Batch),
    valueOf = { it.value },
    unknown = { ServiceTier.Unknown(it) }
)

/**
 * Represents API usage object.
 *
 * @property serviceTier the tier the request used.
 * @property speed the inference speed mode used for the request.
 * @property inferenceGeo the geographic region where inference was performed:
 *   `global` or `us`.
 * @property additionalProperties the JSON properties not declared by this class,
 *   e.g. `output_tokens_details` or `iterations`.
 */
@Serializable(with = UsageSerializer::class)
@KeepGeneratedSerializer
@DataApi
class Usage(
    @SerialName("input_tokens")
    val inputTokens: Int,
    @SerialName("output_tokens")
    val outputTokens: Int,
    @SerialName("cache_creation_input_tokens")
    val cacheCreationInputTokens: Int? = null,
    @SerialName("cache_read_input_tokens")
    val cacheReadInputTokens: Int? = null,
    @SerialName("cache_creation")
    val cacheCreation: CacheCreation? = null,
    @SerialName("server_tool_use")
    val serverToolUse: ServerToolUsage? = null,
    @SerialName("service_tier")
    val serviceTier: ServiceTier? = null,
    val speed: Speed? = null,
    @SerialName("inference_geo")
    val inferenceGeo: String? = null,
    val additionalProperties: Map<String, JsonElement?>? = null
) {

    /**
     * The prompt length: all the input tokens of the request,
     * cache writes and cache reads included.
     */
    val promptTokens: Int
        get() = inputTokens +
                (cacheCreationInputTokens ?: 0) +
                (cacheReadInputTokens ?: 0)

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = toPrettyJson()

}

/**
 * Keeps the JSON properties not declared by the [Usage]
 * in its [Usage.additionalProperties].
 */
object UsageSerializer : AdditionalPropertiesSerializer<Usage>(
    Usage.generatedSerializer()
)

/**
 * Detailed cache creation token counts broken down by cache duration.
 *
 * @property additionalProperties the JSON properties not declared by this class.
 */
@Serializable(with = CacheCreationSerializer::class)
@KeepGeneratedSerializer
@DataApi
class CacheCreation(
    @SerialName("ephemeral_5m_input_tokens")
    val ephemeral5mInputTokens: Int? = null,
    @SerialName("ephemeral_1h_input_tokens")
    val ephemeral1hInputTokens: Int? = null,
    val additionalProperties: Map<String, JsonElement?>? = null
)

/**
 * Keeps the JSON properties not declared by the [CacheCreation]
 * in its [CacheCreation.additionalProperties].
 */
object CacheCreationSerializer : AdditionalPropertiesSerializer<CacheCreation>(
    CacheCreation.generatedSerializer()
)

/**
 * Server-side tool usage tracking.
 *
 * @property additionalProperties the JSON properties not declared by this class.
 */
@Serializable(with = ServerToolUsageSerializer::class)
@KeepGeneratedSerializer
@DataApi
class ServerToolUsage(
    @SerialName("web_search_requests")
    val webSearchRequests: Int? = null,
    @SerialName("web_fetch_requests")
    val webFetchRequests: Int? = null,
    @SerialName("code_execution_requests")
    val codeExecutionRequests: Int? = null,
    val additionalProperties: Map<String, JsonElement?>? = null
)

/**
 * Keeps the JSON properties not declared by the [ServerToolUsage]
 * in its [ServerToolUsage.additionalProperties].
 */
object ServerToolUsageSerializer : AdditionalPropertiesSerializer<ServerToolUsage>(
    ServerToolUsage.generatedSerializer()
)
