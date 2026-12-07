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

package com.xemantic.ai.anthropic.cost

import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.ai.money.Money
import com.xemantic.ai.money.ZERO
import kotlinx.serialization.Serializable
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

/**
 * The amount billed, split by billing category.
 *
 * A [Cost] is the result of multiplying the [Rates] of
 * a [com.xemantic.ai.anthropic.Model] by a [com.xemantic.ai.anthropic.usage.Usage],
 * see [com.xemantic.ai.anthropic.Model.costOf]. Costs can be summed.
 */
@Serializable
class Cost internal constructor(
    val inputTokens: Money,
    val outputTokens: Money,
    val cache5mCreationInputTokens: Money,
    val cache1hCreationInputTokens: Money,
    val cacheReadInputTokens: Money,
    // has a default, so that costs serialized before this category was added can still be read
    val webSearchRequests: Money = Money.ZERO
) {

    /**
     * Every amount which is not specified is zero.
     */
    class Builder {

        var inputTokens: Money = Money.ZERO
        var outputTokens: Money = Money.ZERO
        var cache5mCreationInputTokens: Money = Money.ZERO
        var cache1hCreationInputTokens: Money = Money.ZERO
        var cacheReadInputTokens: Money = Money.ZERO
        var webSearchRequests: Money = Money.ZERO

        fun build(): Cost = Cost(
            inputTokens = inputTokens,
            outputTokens = outputTokens,
            cache5mCreationInputTokens = cache5mCreationInputTokens,
            cache1hCreationInputTokens = cache1hCreationInputTokens,
            cacheReadInputTokens = cacheReadInputTokens,
            webSearchRequests = webSearchRequests
        )

    }

    operator fun plus(cost: Cost): Cost = Cost(
        inputTokens = inputTokens + cost.inputTokens,
        outputTokens = outputTokens + cost.outputTokens,
        cache5mCreationInputTokens = cache5mCreationInputTokens + cost.cache5mCreationInputTokens,
        cache1hCreationInputTokens = cache1hCreationInputTokens + cost.cache1hCreationInputTokens,
        cacheReadInputTokens = cacheReadInputTokens + cost.cacheReadInputTokens,
        webSearchRequests = webSearchRequests + cost.webSearchRequests
    )

    val total: Money
        get() =
            inputTokens +
                    outputTokens +
                    cache5mCreationInputTokens +
                    cache1hCreationInputTokens +
                    cacheReadInputTokens +
                    webSearchRequests

    companion object {

        val ZERO = Cost(
            inputTokens = Money.ZERO,
            outputTokens = Money.ZERO,
            cache5mCreationInputTokens = Money.ZERO,
            cache1hCreationInputTokens = Money.ZERO,
            cacheReadInputTokens = Money.ZERO,
            webSearchRequests = Money.ZERO
        )

        @OptIn(ExperimentalContracts::class)
        operator fun invoke(block: Builder.() -> Unit): Cost {
            contract {
                callsInPlace(block, InvocationKind.EXACTLY_ONCE)
            }
            return Builder().apply(block).build()
        }

    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as Cost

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
