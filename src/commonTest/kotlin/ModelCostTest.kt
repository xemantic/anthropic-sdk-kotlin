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

package com.xemantic.ai.anthropic

import com.xemantic.ai.anthropic.cost.MissingRatesException
import com.xemantic.ai.anthropic.usage.ServerToolUsage
import com.xemantic.ai.anthropic.usage.ServiceTier
import com.xemantic.ai.anthropic.usage.Speed
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.ai.money.Money
import com.xemantic.ai.money.ZERO
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlin.test.Test
import kotlin.test.assertFailsWith

class ModelCostTest {

    @Test
    fun `should price usage with standard rates`() {
        // given
        val usage = Usage {
            inputTokens = 1000000
            outputTokens = 1000000
            cacheReadInputTokens = 1000000
        }

        // when
        val cost = Model.CLAUDE_OPUS_5_5.costOf(usage)

        // then
        cost should {
            have(inputTokens == Money("4"))
            have(outputTokens == Money("20"))
            have(cacheReadInputTokens == Money("0.2"))
            have(webSearchRequests == Money.ZERO)
        }
    }

    @Test
    fun `should price prompt up to long context threshold with standard rates`() {
        // given
        val usage = Usage {
            inputTokens = 60000
            outputTokens = 1000
            cacheReadInputTokens = 40000
        }

        // when
        val cost = Model.CLAUDE_HAIKU_5_5.costOf(usage)

        // then
        cost should {
            have(inputTokens == Money("0.006"))
            have(outputTokens == Money("0.0005"))
            have(cacheReadInputTokens == Money("0.0004"))
        }
    }

    @Test
    fun `should price prompt above long context threshold with long context rates`() {
        // given
        val usage = Usage {
            inputTokens = 60000
            outputTokens = 1000
            cacheReadInputTokens = 40001 // cache reads count toward the prompt length
        }

        // when
        val cost = Model.CLAUDE_HAIKU_5_5.costOf(usage)

        // then
        cost should {
            have(inputTokens == Money("0.03"))
            have(outputTokens == Money("0.0025"))
            have(cacheReadInputTokens == Money("0.00200005"))
        }
    }

    @Test
    fun `should price fast mode usage with fast rates`() {
        // given
        val usage = Usage {
            inputTokens = 1000000
            outputTokens = 1000000
            cacheReadInputTokens = 1000000
            speed = Speed.Fast
        }

        // when
        val cost = Model.CLAUDE_OPUS_5_5.costOf(usage)

        // then
        cost should {
            have(inputTokens == Money("8"))
            have(outputTokens == Money("40"))
            have(cacheReadInputTokens == Money("0.4"))
        }
    }

    @Test
    fun `should fail to price fast mode usage if model has no fast rates`() {
        // given
        val usage = Usage {
            inputTokens = 1000000
            outputTokens = 1000000
            speed = Speed.Fast
        }

        // when
        val exception = assertFailsWith<MissingRatesException> {
            Model.CLAUDE_SONNET_5_5.costOf(usage)
        }

        // then
        assert(
            exception.message == "The usage reports fast mode, but this pricing has no fastRates, " +
                    "so the cost would be under-reported with the standardRates"
        )
    }

    @Test
    fun `should apply US data residency multiplier to tokens only`() {
        // given
        val usage = Usage {
            inputTokens = 1000000
            outputTokens = 1000000
            inferenceGeo = "us"
            serverToolUse = ServerToolUsage {
                webSearchRequests = 3
            }
        }

        // when
        val cost = Model.CLAUDE_SONNET_5_5.costOf(usage)

        // then
        cost should {
            have(inputTokens == Money("2.2"))
            have(outputTokens == Money("11"))
            have(webSearchRequests == Money("0.03"))
        }
    }

    @Test
    fun `should apply batch discount`() {
        // given
        val usage = Usage {
            inputTokens = 1000000
            outputTokens = 1000000
            serviceTier = ServiceTier.Batch
        }

        // when
        val cost = Model.CLAUDE_SONNET_5_5.costOf(usage)

        // then
        cost should {
            have(inputTokens == Money("1"))
            have(outputTokens == Money("5"))
        }
    }

    @Test
    fun `should price web search requests`() {
        // given
        val usage = Usage {
            inputTokens = 0
            outputTokens = 0
            serverToolUse = ServerToolUsage {
                webSearchRequests = 1000
            }
        }

        // when
        val cost = Model.CLAUDE_HAIKU_4_5_20251001.costOf(usage)

        // then
        cost should {
            have(webSearchRequests == Money("10"))
            have(total == Money("10"))
        }
    }

}
