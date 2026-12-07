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

import com.xemantic.ai.anthropic.usage.CacheCreation
import com.xemantic.ai.anthropic.usage.ServerToolUsage
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.ai.money.Money
import com.xemantic.ai.money.Ratio
import com.xemantic.ai.money.ZERO
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlin.test.Test
import kotlin.test.assertFails

class RatesTest {

    @Test
    fun `should create Rates with all the rates specified`() {
        // given
        val input = Money("0.001")
        val output = Money("0.002")

        // when
        val rates = Rates {
            inputTokens = input
            outputTokens = output
            cache5mCreationInputTokens = Money("0.00025")
            cache1hCreationInputTokens = Money("0.0003")
            cacheReadInputTokens = Money("0.0005")
            webSearchRequests = Money("0.02")
        }

        // then
        rates should {
            have(inputTokens == Money("0.001"))
            have(outputTokens == Money("0.002"))
            have(cache5mCreationInputTokens == Money("0.00025"))
            have(cache1hCreationInputTokens == Money("0.0003"))
            have(cacheReadInputTokens == Money("0.0005"))
            have(webSearchRequests == Money("0.02"))
        }
    }

    /**
     * This case is used when rates per model are being defined.
     */
    @Test
    fun `should derive cache and web search rates when they are not specified`() {
        // given
        val input = Money("0.001")
        val output = Money("0.002")

        // when
        val rates = Rates {
            inputTokens = input
            outputTokens = output
        }

        // then
        rates should {
            have(inputTokens == Money("0.001"))
            have(outputTokens == Money("0.002"))
            have(cache5mCreationInputTokens == Money("0.00125"))
            have(cache1hCreationInputTokens == Money("0.002"))
            have(cacheReadInputTokens == Money("0.0001"))
            have(webSearchRequests == Rates.DEFAULT_WEB_SEARCH_REQUEST_PRICE)
        }
    }

    @Test
    fun `should fail to create Rates without input and output rates`() {
        // given
        val emptyBlock: Rates.Builder.() -> Unit = {}

        // when
        val failure = assertFails {
            Rates(emptyBlock)
        }

        // then
        failure should {
            have(message == "inputTokens cannot be null")
        }
    }

    @Test
    fun `should scale token rates only`() {
        // given
        val rates = Rates {
            inputTokens = Money("0.001")
            outputTokens = Money("0.002")
        }

        // when
        val scaled = rates.scaleTokens(Money.Ratio("0.5"))

        // then
        scaled should {
            have(inputTokens == Money("0.0005"))
            have(outputTokens == Money("0.001"))
            have(cache5mCreationInputTokens == Money("0.000625"))
            have(cache1hCreationInputTokens == Money("0.001"))
            have(cacheReadInputTokens == Money("0.00005"))
            have(webSearchRequests == Rates.DEFAULT_WEB_SEARCH_REQUEST_PRICE)
        }
    }

    @Test
    fun `should multiply Rates by Usage`() {
        // given
        val rates = Rates {
            inputTokens = Money("0.001")
            outputTokens = Money("0.002")
        }
        val usage = Usage {
            inputTokens = 1000
            outputTokens = 500
            cacheCreationInputTokens = 300
            cacheReadInputTokens = 2000
            cacheCreation = CacheCreation {
                ephemeral5mInputTokens = 200
                ephemeral1hInputTokens = 100
            }
            serverToolUse = ServerToolUsage {
                webSearchRequests = 3
            }
        }

        // when
        val cost = rates * usage

        // then
        cost should {
            have(inputTokens == Money("1"))
            have(outputTokens == Money("1"))
            have(cache5mCreationInputTokens == Money("0.25"))
            have(cache1hCreationInputTokens == Money("0.2"))
            have(cacheReadInputTokens == Money("0.2"))
            have(webSearchRequests == Money("0.03"))
        }
    }

    @Test
    fun `should charge cache writes at 5m rate when Usage has no cache duration breakdown`() {
        // given
        val rates = Rates {
            inputTokens = Money("0.001")
            outputTokens = Money("0.002")
        }
        val usage = Usage {
            inputTokens = 0
            outputTokens = 0
            cacheCreationInputTokens = 1000
        }

        // when
        val cost = rates * usage

        // then
        cost should {
            have(cache5mCreationInputTokens == Money("1.25"))
            have(cache1hCreationInputTokens == Money.ZERO)
        }
    }

    @Test
    fun `should charge cache writes not covered by cache duration breakdown at 5m rate`() {
        // given
        val rates = Rates {
            inputTokens = Money("0.001")
            outputTokens = Money("0.002")
        }
        val usage = Usage {
            inputTokens = 0
            outputTokens = 0
            // e.g. the total updated by the message_delta of a streamed response
            cacheCreationInputTokens = 5000
            cacheCreation = CacheCreation {
                ephemeral5mInputTokens = 1000
                ephemeral1hInputTokens = 1000
            }
        }

        // when
        val cost = rates * usage

        // then
        cost should {
            have(cache5mCreationInputTokens == Money("5")) // (1000 + 3000 not covered) x 0.00125
            have(cache1hCreationInputTokens == Money("2"))
        }
    }

    @Test
    fun `should charge cache writes by cache duration breakdown when it exceeds the total`() {
        // given
        val rates = Rates {
            inputTokens = Money("0.001")
            outputTokens = Money("0.002")
        }
        val usage = Usage {
            inputTokens = 0
            outputTokens = 0
            cacheCreationInputTokens = 1000
            cacheCreation = CacheCreation {
                ephemeral5mInputTokens = 1000
                ephemeral1hInputTokens = 1000
            }
        }

        // when
        val cost = rates * usage

        // then
        cost should {
            have(cache5mCreationInputTokens == Money("1.25"))
            have(cache1hCreationInputTokens == Money("2"))
        }
    }

    @Test
    fun `Usage times Rates should equal Rates times Usage`() {
        // given
        val rates = Rates {
            inputTokens = Money("0.001")
            outputTokens = Money("0.002")
        }
        val usage = Usage {
            inputTokens = 1000
            outputTokens = 500
        }

        // when
        val result = usage * rates

        // then
        assert(result == rates * usage)
    }

}
