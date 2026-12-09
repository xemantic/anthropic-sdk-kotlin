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

import com.xemantic.ai.anthropic.usage.ServiceTier
import com.xemantic.ai.anthropic.usage.Speed
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.ai.money.Money
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.ai.money.Ratio

/**
 * The way a provider charges for a [com.xemantic.ai.anthropic.Model].
 *
 * The simplest pricing is [Rates] itself: the same rates applied to every
 * response. [AnthropicPricing] implements the pricing rules of the Anthropic API.
 * Implement this interface for a provider which charges differently,
 * or which reports the [Usage] differently, e.g. with cached tokens
 * included in the input tokens.
 */
fun interface Pricing {

    /**
     * Calculates the cost of a single response.
     *
     * @param usage the usage reported by the API for this response.
     */
    fun costOf(usage: Usage): Cost

}

/**
 * Thrown when a [Pricing] has no rates for what the [Usage] reports,
 * so that the cost is not under-reported with other rates.
 *
 * The response of the API is not affected, therefore the code calculating
 * the cost right after a request can catch this exception to keep going,
 * e.g. with the cost of this response left unknown.
 */
class MissingRatesException(
    message: String
) : IllegalArgumentException(message)

/**
 * The pricing rules of the Anthropic API.
 *
 * The rates are selected according to what the API reported in the [Usage]:
 * fast mode, prompt length, data residency and batch processing.
 * These are attributes of a single request, therefore the cost
 * has to be calculated per response.
 */
@DataApi
class AnthropicPricing(
    /**
     * The standard rates of the model.
     */
    val standardRates: Rates,
    /**
     * The rates applied instead of [standardRates] to requests
     * with a long prompt, if the model is priced by prompt length.
     */
    val longContextRates: LongContextRates? = null,
    /**
     * The rates applied instead of [standardRates] to requests served
     * in fast mode, if the model supports it. If they are not specified,
     * [costOf] fails with [MissingRatesException] for a usage reporting
     * fast mode, instead of under-reporting the cost with the [standardRates].
     */
    val fastRates: Rates? = null
) : Pricing {

    /**
     * The rates applied to requests whose prompt
     * is longer than [aboveTokens].
     *
     * @see Usage.promptTokens
     */
    @DataApi
    class LongContextRates(
        val aboveTokens: Int,
        val rates: Rates
    )

    /**
     * @throws MissingRatesException if the [usage] reports fast mode and there are no [fastRates].
     */
    override fun costOf(usage: Usage): Cost {
        var rates = when {
            usage.speed == Speed.Fast -> fastRates ?: throw MissingRatesException(
                "The usage reports fast mode, but this pricing has no fastRates, " +
                        "so the cost would be under-reported with the standardRates"
            )
            longContextRates != null
                    && usage.promptTokens > longContextRates.aboveTokens -> longContextRates.rates
            else -> standardRates
        }
        if (usage.inferenceGeo == "us") {
            rates = rates.scaleTokens(US_INFERENCE_GEO_RATIO)
        }
        if (usage.serviceTier == ServiceTier.Batch) {
            rates = rates.scaleTokens(BATCH_RATIO)
        }
        return rates * usage
    }

    companion object {

        /**
         * US-only inference (`inference_geo: "us"`) is priced at 1.1x.
         */
        val US_INFERENCE_GEO_RATIO = Money.Ratio("1.1")

        /**
         * The Message Batches API is priced at 50% of the standard rates.
         */
        val BATCH_RATIO = Money.Ratio("0.5")

    }

}
