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

package com.xemantic.ai.anthropic.cost

import com.xemantic.ai.anthropic.Model
import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.ai.anthropic.usage.Usage
import kotlinx.serialization.Serializable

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
 */
@Serializable
data class UsageCounts(
    val inputTokens: Long,
    val outputTokens: Long,
    val cache5mCreationInputTokens: Long,
    val cache1hCreationInputTokens: Long,
    val cacheReadInputTokens: Long,
    val webSearchRequests: Long,
    val webFetchRequests: Long,
    val codeExecutionRequests: Long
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

        val ZERO = UsageCounts(
            inputTokens = 0,
            outputTokens = 0,
            cache5mCreationInputTokens = 0,
            cache1hCreationInputTokens = 0,
            cacheReadInputTokens = 0,
            webSearchRequests = 0,
            webFetchRequests = 0,
            codeExecutionRequests = 0
        )

    }

    override fun toString(): String = toPrettyJson()

}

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
 */
@Serializable
data class CostWithUsage(
    val cost: Cost,
    val usage: UsageCounts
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

    override fun toString(): String = toPrettyJson()

}

/**
 * Prices this usage, the usage of a single response, with the rates of the [model].
 *
 * @see Model.costOf
 */
fun Usage.pricedBy(model: Model): CostWithUsage = CostWithUsage(
    cost = model.costOf(this),
    usage = toCounts()
)
