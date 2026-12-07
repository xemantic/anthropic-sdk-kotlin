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

import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.ai.money.Money
import com.xemantic.ai.money.Ratio
import kotlinx.serialization.Serializable
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

/**
 * The prices of a [com.xemantic.ai.anthropic.Model], split by billing category:
 * price per token and price per web search request.
 *
 * Multiplying the rates by a [Usage] gives the [Cost], the amount billed.
 *
 * Rates are also the simplest [Pricing]: the same rates applied to every response.
 */
@Serializable
class Rates private constructor(
    val inputTokens: Money,
    val outputTokens: Money,
    val cache5mCreationInputTokens: Money,
    val cache1hCreationInputTokens: Money,
    val cacheReadInputTokens: Money,
    val webSearchRequests: Money
) : Pricing {

    /**
     * Only [inputTokens] and [outputTokens] are required. The cache rates
     * default to the standard multipliers of the input rate (1.25x for 5-minute
     * cache writes, 2x for 1-hour cache writes, 0.1x for cache reads) and
     * [webSearchRequests] defaults to [DEFAULT_WEB_SEARCH_REQUEST_PRICE].
     */
    class Builder {

        var inputTokens: Money? = null
        var outputTokens: Money? = null
        var cache5mCreationInputTokens: Money? = null
        var cache1hCreationInputTokens: Money? = null
        var cacheReadInputTokens: Money? = null
        var webSearchRequests: Money? = null

        fun build(): Rates {
            val input = requireNotNull(inputTokens) { "inputTokens cannot be null" }
            val output = requireNotNull(outputTokens) { "outputTokens cannot be null" }
            return Rates(
                inputTokens = input,
                outputTokens = output,
                cache5mCreationInputTokens = cache5mCreationInputTokens ?: (input * Money.Ratio("1.25")),
                cache1hCreationInputTokens = cache1hCreationInputTokens ?: (input * Money.Ratio("2.0")),
                cacheReadInputTokens = cacheReadInputTokens ?: (input * Money.Ratio("0.1")),
                webSearchRequests = webSearchRequests ?: DEFAULT_WEB_SEARCH_REQUEST_PRICE
            )
        }

    }

    /**
     * Scales token prices only. Price modifiers like data residency
     * or the batch discount do not apply to per-request charges.
     */
    fun scaleTokens(ratio: Money.Ratio): Rates = Rates(
        inputTokens = inputTokens * ratio,
        outputTokens = outputTokens * ratio,
        cache5mCreationInputTokens = cache5mCreationInputTokens * ratio,
        cache1hCreationInputTokens = cache1hCreationInputTokens * ratio,
        cacheReadInputTokens = cacheReadInputTokens * ratio,
        webSearchRequests = webSearchRequests
    )

    /**
     * Applies these rates as they are, the same as `rates * usage`.
     */
    override fun costOf(usage: Usage): Cost = this * usage

    /**
     * Multiplies these rates by the token and request counts of the [usage].
     *
     * The rates are applied as they are: fast mode, prompt length,
     * data residency and batch processing reported in the [usage] are ignored.
     * To calculate the cost of an API response, use
     * [com.xemantic.ai.anthropic.Model.costOf] instead, which applies
     * the [Pricing] of the model.
     */
    operator fun times(usage: Usage): Cost = Cost(
        inputTokens = inputTokens * usage.inputTokens,
        outputTokens = outputTokens * usage.outputTokens,
        cache5mCreationInputTokens = cache5mCreationInputTokens * usage.cache5mCreationInputTokens,
        cache1hCreationInputTokens = cache1hCreationInputTokens * usage.cache1hCreationInputTokens,
        cacheReadInputTokens = cacheReadInputTokens * (usage.cacheReadInputTokens ?: 0),
        webSearchRequests = webSearchRequests * (usage.serverToolUse?.webSearchRequests ?: 0)
    )

    companion object {

        /**
         * Web search is billed at $10 per 1,000 searches on every model.
         */
        val DEFAULT_WEB_SEARCH_REQUEST_PRICE = Money("0.01")

        @OptIn(ExperimentalContracts::class)
        operator fun invoke(block: Builder.() -> Unit): Rates {
            contract {
                callsInPlace(block, InvocationKind.EXACTLY_ONCE)
            }
            return Builder().apply(block).build()
        }

    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Rates) return false

        if (inputTokens != other.inputTokens) return false
        if (outputTokens != other.outputTokens) return false
        if (cache5mCreationInputTokens != other.cache5mCreationInputTokens) return false
        if (cache1hCreationInputTokens != other.cache1hCreationInputTokens) return false
        if (cacheReadInputTokens != other.cacheReadInputTokens) return false
        if (webSearchRequests != other.webSearchRequests) return false

        return true
    }

    override fun hashCode(): Int {
        var result = inputTokens.hashCode()
        result = 31 * result + outputTokens.hashCode()
        result = 31 * result + cache5mCreationInputTokens.hashCode()
        result = 31 * result + cache1hCreationInputTokens.hashCode()
        result = 31 * result + cacheReadInputTokens.hashCode()
        result = 31 * result + webSearchRequests.hashCode()
        return result
    }

    override fun toString(): String = toPrettyJson()

}

/**
 * Multiplies the token and request counts of this usage by the [rates].
 *
 * The rates are applied as they are, see [Rates.times].
 * To calculate the cost of an API response, use
 * [com.xemantic.ai.anthropic.Model.costOf] instead.
 */
operator fun Usage.times(rates: Rates): Cost = rates * this

/**
 * Tokens written to the 5-minute cache. The cache writes which are not covered
 * by the breakdown by cache duration, e.g. when the API did not report it,
 * are counted here as well, as 5 minutes is the default cache duration.
 */
internal val Usage.cache5mCreationInputTokens: Int
    get() {
        val total = cacheCreationInputTokens ?: 0
        val breakdown5m = cacheCreation?.ephemeral5mInputTokens ?: 0
        // The breakdown might not add up to the total, e.g. it can be missing,
        // empty, or reported earlier than the final total in a streamed response.
        // Cache writes not covered by the breakdown are counted as 5-minute ones.
        val notCovered = (total - breakdown5m - cache1hCreationInputTokens).coerceAtLeast(0)
        return breakdown5m + notCovered
    }

internal val Usage.cache1hCreationInputTokens: Int
    get() = cacheCreation?.ephemeral1hInputTokens ?: 0
