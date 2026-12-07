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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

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
 */
@Serializable
class Usage private constructor(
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
    /**
     * The tier the request used.
     */
    @SerialName("service_tier")
    val serviceTier: ServiceTier? = null,
    /**
     * The inference speed mode used for the request.
     */
    val speed: Speed? = null,
    /**
     * The geographic region where inference was performed: `global` or `us`.
     */
    @SerialName("inference_geo")
    val inferenceGeo: String? = null
) {

    /**
     * The prompt length: all the input tokens of the request,
     * cache writes and cache reads included.
     */
    val promptTokens: Int
        get() = inputTokens +
                (cacheCreationInputTokens ?: 0) +
                (cacheReadInputTokens ?: 0)

    class Builder {

        var inputTokens: Int? = null
        var outputTokens: Int? = null
        var cacheCreationInputTokens: Int? = null
        var cacheReadInputTokens: Int? = null
        var cacheCreation: CacheCreation? = null
        var serverToolUse: ServerToolUsage? = null
        var serviceTier: ServiceTier? = null
        var speed: Speed? = null
        var inferenceGeo: String? = null

        fun build(): Usage = Usage(
            requireNotNull(inputTokens) { "inputTokens cannot be null" },
            requireNotNull(outputTokens) { "outputTokens cannot be null"},
            cacheCreationInputTokens,
            cacheReadInputTokens,
            cacheCreation,
            serverToolUse,
            serviceTier,
            speed,
            inferenceGeo
        )

    }

    companion object {

        @OptIn(ExperimentalContracts::class)
        operator fun invoke(block: Builder.() -> Unit): Usage {
            contract {
                callsInPlace(block, InvocationKind.EXACTLY_ONCE)
            }
            return Builder().apply(block).build()
        }

    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Usage) return false

        if (inputTokens != other.inputTokens) return false
        if (outputTokens != other.outputTokens) return false
        if (cacheCreationInputTokens != other.cacheCreationInputTokens) return false
        if (cacheReadInputTokens != other.cacheReadInputTokens) return false
        if (cacheCreation != other.cacheCreation) return false
        if (serverToolUse != other.serverToolUse) return false
        if (serviceTier != other.serviceTier) return false
        if (speed != other.speed) return false
        if (inferenceGeo != other.inferenceGeo) return false

        return true
    }

    override fun hashCode(): Int {
        var result = inputTokens
        result = 31 * result + outputTokens
        result = 31 * result + (cacheCreationInputTokens ?: 0)
        result = 31 * result + (cacheReadInputTokens ?: 0)
        result = 31 * result + cacheCreation.hashCode()
        result = 31 * result + serverToolUse.hashCode()
        result = 31 * result + serviceTier.hashCode()
        result = 31 * result + speed.hashCode()
        result = 31 * result + inferenceGeo.hashCode()
        return result
    }

    override fun toString(): String = toPrettyJson()

}

/**
 * Detailed cache creation token counts broken down by cache duration.
 */
@Serializable
class CacheCreation private constructor(
    @SerialName("ephemeral_5m_input_tokens")
    val ephemeral5mInputTokens: Int? = null,
    @SerialName("ephemeral_1h_input_tokens")
    val ephemeral1hInputTokens: Int? = null
) {

    class Builder {

        var ephemeral5mInputTokens: Int? = null
        var ephemeral1hInputTokens: Int? = null

        fun build(): CacheCreation = CacheCreation(
            requireNotNull(ephemeral5mInputTokens) { "ephemeral5mInputTokens cannot be null" },
            requireNotNull(ephemeral1hInputTokens) { "ephemeral1hInputTokens cannot be null"}
        )

    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CacheCreation) return false

        if (ephemeral5mInputTokens != other.ephemeral5mInputTokens) return false
        if (ephemeral1hInputTokens != other.ephemeral1hInputTokens) return false

        return true
    }

    override fun hashCode(): Int {
        var result = ephemeral5mInputTokens ?: 0
        result = 31 * result + (ephemeral1hInputTokens ?: 0)
        return result
    }

    companion object {

        @OptIn(ExperimentalContracts::class)
        operator fun invoke(block: Builder.() -> Unit): CacheCreation {
            contract {
                callsInPlace(block, InvocationKind.EXACTLY_ONCE)
            }
            return Builder().apply(block).build()
        }

    }

}

/**
 * Server-side tool usage tracking.
 */
@Serializable
class ServerToolUsage private constructor(
    @SerialName("web_search_requests")
    val webSearchRequests: Int? = null,
    @SerialName("web_fetch_requests")
    val webFetchRequests: Int? = null,
    @SerialName("code_execution_requests")
    val codeExecutionRequests: Int? = null
) {

    class Builder {

        var webSearchRequests: Int? = null
        var webFetchRequests: Int? = null
        var codeExecutionRequests: Int? = null

        fun build(): ServerToolUsage = ServerToolUsage(
            webSearchRequests = webSearchRequests,
            webFetchRequests = webFetchRequests,
            codeExecutionRequests = codeExecutionRequests
        )

    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ServerToolUsage) return false
        if (webSearchRequests != other.webSearchRequests) return false
        if (webFetchRequests != other.webFetchRequests) return false
        if (codeExecutionRequests != other.codeExecutionRequests) return false
        return true
    }

    override fun hashCode(): Int {
        var result = webSearchRequests ?: 0
        result = 31 * result + (webFetchRequests ?: 0)
        result = 31 * result + (codeExecutionRequests ?: 0)
        return result
    }

    companion object {

        @OptIn(ExperimentalContracts::class)
        operator fun invoke(block: Builder.() -> Unit = {}): ServerToolUsage {
            contract {
                callsInPlace(block, InvocationKind.EXACTLY_ONCE)
            }
            return Builder().apply(block).build()
        }

    }

}
