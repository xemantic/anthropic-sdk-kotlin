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
import com.xemantic.ai.anthropic.dollarsPerMillion
import com.xemantic.ai.anthropic.usage.ServiceTier
import com.xemantic.ai.anthropic.usage.Speed
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.ai.money.Money
import com.xemantic.ai.money.ZERO
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlin.test.Test

class PricingTest {

    private val rates = Rates {
        inputTokens = "1".dollarsPerMillion
        outputTokens = "5".dollarsPerMillion
    }

    private val batchFastUsUsage = Usage {
        inputTokens = 1000000
        outputTokens = 1000000
        serviceTier = ServiceTier.Batch
        speed = Speed.Fast
        inferenceGeo = "us"
    }

    @Test
    fun `should apply Rates as they are when Rates are used as Pricing`() {
        // given
        val pricing: Pricing = rates

        // when
        val cost = pricing.costOf(batchFastUsUsage)

        // then
        assert(cost == rates * batchFastUsUsage)
        cost should {
            have(inputTokens == Money("1"))
            have(outputTokens == Money("5"))
        }
    }

    @Test
    fun `should apply Anthropic price modifiers with AnthropicPricing`() {
        // given
        val pricing = AnthropicPricing(
            standardRates = rates,
            fastRates = Rates {
                inputTokens = "2".dollarsPerMillion
                outputTokens = "10".dollarsPerMillion
            }
        )

        // when
        val cost = pricing.costOf(batchFastUsUsage)

        // then
        cost should {
            have(inputTokens == Money("1.1")) // fast: 2, US: x 1.1, batch: x 0.5
            have(outputTokens == Money("5.5"))
        }
    }

    @Test
    fun `should price model of another provider with plain Rates`() {
        // given
        val model = Model(
            id = "other-provider-model",
            contextWindow = 256000,
            maxOutput = 32000,
            messageBatchesApi = false,
            pricing = Rates {
                inputTokens = "0.60".dollarsPerMillion
                outputTokens = "2.50".dollarsPerMillion
                cache5mCreationInputTokens = "0.60".dollarsPerMillion
                cache1hCreationInputTokens = "0.60".dollarsPerMillion
                cacheReadInputTokens = "0.15".dollarsPerMillion
                webSearchRequests = Money.ZERO
            }
        )

        // when
        val cost = model.costOf(
            Usage {
                inputTokens = 1000000
                outputTokens = 1000000
                cacheCreationInputTokens = 1000000
                cacheReadInputTokens = 1000000
                serviceTier = ServiceTier.Batch
                inferenceGeo = "us"
            }
        )

        // then
        cost should {
            have(inputTokens == Money("0.6"))
            have(outputTokens == Money("2.5"))
            have(cache5mCreationInputTokens == Money("0.6"))
            have(cacheReadInputTokens == Money("0.15"))
            have(total == Money("3.85"))
        }
    }

    @Test
    fun `should price model with custom Pricing`() {
        // given
        // a provider reporting cached tokens as a part of input tokens
        val pricing = Pricing { usage ->
            val cached = usage.cacheReadInputTokens ?: 0
            Cost {
                inputTokens = rates.inputTokens * (usage.inputTokens - cached)
                outputTokens = rates.outputTokens * usage.outputTokens
                cacheReadInputTokens = rates.cacheReadInputTokens * cached
            }
        }
        val model = Model(
            id = "other-provider-model",
            contextWindow = 256000,
            maxOutput = 32000,
            messageBatchesApi = false,
            pricing = pricing
        )

        // when
        val priced = Usage {
            inputTokens = 1000000
            outputTokens = 1000000
            cacheReadInputTokens = 400000
        }.pricedBy(model)

        // then
        priced.cost should {
            have(inputTokens == Money("0.6"))
            have(outputTokens == Money("5"))
            have(cacheReadInputTokens == Money("0.04"))
        }
    }

}
