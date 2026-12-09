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
import com.xemantic.ai.anthropic.usage.CacheCreation
import com.xemantic.ai.anthropic.usage.ServerToolUsage
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.ai.money.Money
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAs
import com.xemantic.kotlin.test.should
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test

class CostWithUsageTest {

    @Test
    fun `should convert Usage to UsageCounts`() {
        // given
        val usage = Usage {
            inputTokens = 1000
            outputTokens = 200
            cacheCreationInputTokens = 700
            cacheReadInputTokens = 3000
            cacheCreation = CacheCreation {
                ephemeral5mInputTokens = 400
                ephemeral1hInputTokens = 300
            }
            serverToolUse = ServerToolUsage {
                webSearchRequests = 2
                webFetchRequests = 1
                codeExecutionRequests = 3
            }
        }

        // when
        val counts = usage.toCounts()

        // then
        counts should {
            have(inputTokens == 1000L)
            have(outputTokens == 200L)
            have(cache5mCreationInputTokens == 400L)
            have(cache1hCreationInputTokens == 300L)
            have(cacheReadInputTokens == 3000L)
            have(webSearchRequests == 2L)
            have(webFetchRequests == 1L)
            have(codeExecutionRequests == 3L)
        }
    }

    @Test
    fun `should convert Usage without optional properties to UsageCounts`() {
        // given
        val usage = Usage {
            inputTokens = 1000
            outputTokens = 200
        }

        // when
        val counts = usage.toCounts()

        // then
        assert(
            counts == UsageCounts {
                inputTokens = 1000
                outputTokens = 200
            }
        )
    }

    @Test
    fun `should count cache writes as 5m when Usage has no cache duration breakdown`() {
        // given
        val usage = Usage {
            inputTokens = 0
            outputTokens = 0
            cacheCreationInputTokens = 700
        }

        // when
        val counts = usage.toCounts()

        // then
        counts should {
            have(cache5mCreationInputTokens == 700L)
            have(cache1hCreationInputTokens == 0L)
        }
    }

    @Test
    fun `should count cache writes not covered by cache duration breakdown as 5m`() {
        // given
        val usage = Usage {
            inputTokens = 100
            outputTokens = 50
            cacheCreationInputTokens = 5000
            cacheCreation = CacheCreation {
                ephemeral5mInputTokens = 1000
                ephemeral1hInputTokens = 1000
            }
        }

        // when
        val counts = usage.toCounts()

        // then
        counts should {
            have(cache5mCreationInputTokens == 4000L)
            have(cache1hCreationInputTokens == 1000L)
        }
    }

    @Test
    fun `should not change UsageCounts when adding ZERO`() {
        // given
        val counts = Usage {
            inputTokens = 1000
            outputTokens = 200
        }.toCounts()

        // when
        val result = counts + UsageCounts.ZERO

        // then
        assert(result == counts)
        assert(UsageCounts.ZERO + UsageCounts.ZERO == UsageCounts.ZERO)
    }

    @Test
    fun `should sum UsageCounts beyond Int range`() {
        // given
        val counts = UsageCounts { inputTokens = Int.MAX_VALUE.toLong() }

        // when
        val result = counts + counts

        // then
        assert(result.inputTokens == 4294967294L)
    }

    @Test
    fun `Usage pricedBy model should produce CostWithUsage`() {
        // given
        val usage = Usage {
            inputTokens = 1000
            outputTokens = 1000
        }

        // when
        val priced = usage.pricedBy(Model.CLAUDE_SONNET_5_5)

        // then
        priced should {
            have(this@should.usage == usage.toCounts())
            have(cost == Model.CLAUDE_SONNET_5_5.costOf(usage))
        }
    }

    @Test
    fun `should accumulate CostWithUsage with +=`() {
        // given
        var costWithUsage = CostWithUsage.ZERO
        val usage = Usage {
            inputTokens = 100
            outputTokens = 50
        }
        val priced = usage.pricedBy(Model.CLAUDE_SONNET_5_5)

        // when
        costWithUsage += priced
        costWithUsage += priced

        // then
        costWithUsage should {
            have(this@should.usage == usage.toCounts() + usage.toCounts())
            have(cost == priced.cost + priced.cost)
        }
    }

    @Test
    fun `should not change CostWithUsage when adding ZERO`() {
        // given
        val priced = Usage {
            inputTokens = 100
            outputTokens = 50
        }.pricedBy(Model.CLAUDE_SONNET_5_5)

        // when
        val result = priced + CostWithUsage.ZERO

        // then
        assert(result == priced)
        assert(CostWithUsage.ZERO + CostWithUsage.ZERO == CostWithUsage.ZERO)
    }

    @Test
    fun `should accumulate CostWithUsage across models`() {
        // given
        val usage = Usage {
            inputTokens = 1000
            outputTokens = 1000
            cacheCreationInputTokens = 1000
            cacheReadInputTokens = 1000
            cacheCreation = CacheCreation {
                ephemeral5mInputTokens = 600
                ephemeral1hInputTokens = 400
            }
        }

        // when
        val total = usage.pricedBy(Model.CLAUDE_SONNET_4_5_20250929) +
                usage.pricedBy(Model.CLAUDE_3_5_HAIKU_20241022) +
                usage.pricedBy(Model.CLAUDE_OPUS_4_1_20250805)

        // then
        total should {
            this.usage should {
                have(inputTokens == 3000L)
                have(outputTokens == 3000L)
                have(cache5mCreationInputTokens == 1800L)
                have(cache1hCreationInputTokens == 1200L)
                have(cacheReadInputTokens == 3000L)
            }
            cost should {
                have(inputTokens == Money("0.0188")) // 0.003 + 0.0008 + 0.015
                have(outputTokens == Money("0.094")) // 0.015 + 0.004 + 0.075
                have(cache5mCreationInputTokens == Money("0.0141")) // (600 × 0.003 × 1.25) + (600 × 0.0008 × 1.25) + (600 × 0.015 × 1.25)
                have(cache1hCreationInputTokens == Money("0.01504")) // (400 × 0.003 × 2) + (400 × 0.0008 × 2) + (400 × 0.015 × 2)
                have(cacheReadInputTokens == Money("0.00188")) // 0.0003 + 0.00008 + 0.0015
            }
        }
    }

    @Test
    fun `toString should return JSON representation of CostWithUsage`() {
        // given
        val costWithUsage = CostWithUsage.ZERO

        // when
        val asString = costWithUsage.toString()

        // then
        asString sameAs """
            {
              "cost": {
                "inputTokens": "0",
                "outputTokens": "0",
                "cache5mCreationInputTokens": "0",
                "cache1hCreationInputTokens": "0",
                "cacheReadInputTokens": "0",
                "webSearchRequests": "0"
              },
              "usage": {
                "inputTokens": 0,
                "outputTokens": 0,
                "cache5mCreationInputTokens": 0,
                "cache1hCreationInputTokens": 0,
                "cacheReadInputTokens": 0,
                "webSearchRequests": 0,
                "webFetchRequests": 0,
                "codeExecutionRequests": 0
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should read UsageCounts stored before a count was added`() {
        // given
        val json = """{"inputTokens":1000,"outputTokens":200}"""

        // when
        val counts = Json.decodeFromString<UsageCounts>(json)

        // then
        assert(
            counts == UsageCounts {
                inputTokens = 1000
                outputTokens = 200
            }
        )
    }

    @Test
    fun `should retain the properties of CostWithUsage stored by a newer version`() {
        // given
        val json = """{"cost":{"inputTokens":"0.003","outputTokens":"0.003","cache5mCreationInputTokens":"0","cache1hCreationInputTokens":"0","cacheReadInputTokens":"0"},"usage":{"inputTokens":1000,"outputTokens":200,"futureRequests":3},"session":"foo"}"""

        // when
        val costWithUsage = Json.decodeFromString<CostWithUsage>(json)

        // then
        costWithUsage should {
            have(usage.inputTokens == 1000L)
            have(usage.additionalProperties == mapOf("futureRequests" to JsonPrimitive(3)))
            have(additionalProperties == mapOf("session" to JsonPrimitive("foo")))
        }
        assert(Json.encodeToString(costWithUsage) == json)
    }

}
