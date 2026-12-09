/*
 * Copyright 2026 Xemantic contributors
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

package com.xemantic.ai.anthropic.cost

import com.xemantic.ai.anthropic.Model
import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Token and request counts. The token counts and [webSearchRequests]
 * are the billing categories of [Cost]. Web fetch requests are not
 * charged for, and code execution is charged by container time,
 * not per request, so both are counted here without a [Cost] counterpart.
 *
 * Unlike [Usage], which describes a single API response, the counts can be
 * summed across many responses. They carry no request attributes (fast mode,
 * data residency, batch processing), therefore they cannot be priced:
 * the [Cost] is calculated per response, see [pricedBy].
 *
 * Every count which is not specified is zero, so that the counts
 * serialized before a category was added can still be read.
 *
 * @property additionalProperties the JSON properties not declared by this class,
 *   e.g. the counts written by a newer version of this SDK. They are retained
 *   when the counts are serialized again, but not when the counts are summed.
 */
@Serializable(with = UsageCountsSerializer::class)
@KeepGeneratedSerializer
@DataApi
class UsageCounts(
    val inputTokens: Long = 0,
    val outputTokens: Long = 0,
    val cache5mCreationInputTokens: Long = 0,
    val cache1hCreationInputTokens: Long = 0,
    val cacheReadInputTokens: Long = 0,
    val webSearchRequests: Long = 0,
    val webFetchRequests: Long = 0,
    val codeExecutionRequests: Long = 0,
    val additionalProperties: Map<String, JsonElement?>? = null
) {

    operator fun plus(
        other: UsageCounts
    ): UsageCounts = UsageCounts(
        inputTokens = inputTokens + other.inputTokens,
        outputTokens = outputTokens + other.outputTokens,
        cache5mCreationInputTokens = cache5mCreationInputTokens + other.cache5mCreationInputTokens,
        cache1hCreationInputTokens = cache1hCreationInputTokens + other.cache1hCreationInputTokens,
        cacheReadInputTokens = cacheReadInputTokens + other.cacheReadInputTokens,
        webSearchRequests = webSearchRequests + other.webSearchRequests,
        webFetchRequests = webFetchRequests + other.webFetchRequests,
        codeExecutionRequests = codeExecutionRequests + other.codeExecutionRequests
    )

    companion object {

        val ZERO = UsageCounts()

    }

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = toPrettyJson()

}

/**
 * Keeps the JSON properties not declared by the [UsageCounts]
 * in its [UsageCounts.additionalProperties].
 */
object UsageCountsSerializer : AdditionalPropertiesSerializer<UsageCounts>(
    UsageCounts.generatedSerializer()
)

/**
 * The counts of this usage, which can be summed with the counts of other responses.
 *
 * If the API did not report the breakdown of cache writes by cache duration,
 * all of them are counted as 5-minute cache writes, the default cache duration.
 */
fun Usage.toCounts(): UsageCounts = UsageCounts(
    inputTokens = inputTokens.toLong(),
    outputTokens = outputTokens.toLong(),
    cache5mCreationInputTokens = cache5mCreationInputTokens.toLong(),
    cache1hCreationInputTokens = cache1hCreationInputTokens.toLong(),
    cacheReadInputTokens = (cacheReadInputTokens ?: 0).toLong(),
    webSearchRequests = (serverToolUse?.webSearchRequests ?: 0).toLong(),
    webFetchRequests = (serverToolUse?.webFetchRequests ?: 0).toLong(),
    codeExecutionRequests = (serverToolUse?.codeExecutionRequests ?: 0).toLong()
)

/**
 * The [Cost] together with the [UsageCounts] it was charged for.
 * It describes either a single response, see [pricedBy],
 * or, when summed, any number of them.
 *
 * @property additionalProperties the JSON properties not declared by this class.
 *   They are retained when the instance is serialized again, but not when summed.
 */
@Serializable(with = CostWithUsageSerializer::class)
@KeepGeneratedSerializer
@DataApi
class CostWithUsage(
    val cost: Cost,
    val usage: UsageCounts,
    val additionalProperties: Map<String, JsonElement?>? = null
) {

    operator fun plus(
        other: CostWithUsage
    ): CostWithUsage = CostWithUsage(
        cost = cost + other.cost,
        usage = usage + other.usage
    )

    companion object {

        val ZERO = CostWithUsage(Cost.ZERO, UsageCounts.ZERO)

    }

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = toPrettyJson()

}

/**
 * Keeps the JSON properties not declared by the [CostWithUsage]
 * in its [CostWithUsage.additionalProperties].
 */
object CostWithUsageSerializer : AdditionalPropertiesSerializer<CostWithUsage>(
    CostWithUsage.generatedSerializer()
)

/**
 * Prices this usage, the usage of a single response, with the rates of the [model].
 *
 * @see Model.costOf
 */
fun Usage.pricedBy(model: Model): CostWithUsage = CostWithUsage(
    cost = model.costOf(this),
    usage = toCounts()
)
