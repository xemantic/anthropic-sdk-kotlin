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

import com.xemantic.ai.anthropic.Model
import com.xemantic.ai.anthropic.content.Text
import com.xemantic.ai.anthropic.message.MessageResponse
import com.xemantic.ai.anthropic.message.Role
import com.xemantic.ai.anthropic.message.StopReason
import com.xemantic.ai.anthropic.usage.CacheCreation
import com.xemantic.ai.anthropic.usage.ServerToolUsage
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.kotlin.test.sameAs
import kotlin.test.Test

class CostReportTest {

    @Test
    fun `should render cost report table`() {
        // given
        val model = Model.CLAUDE_SONNET_4_5_20250929
        val response = MessageResponse(
            id = "foo",
            role = Role.ASSISTANT,
            content = listOf(
                Text("bar")
            ),
            model = model.id,
            stopReason = StopReason.END_TURN,
            stopSequence = null,
            usage = Usage {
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
                }
            }
        )
        val costWithUsage = response.usage.pricedBy(model)
        val total = CostWithUsage.ZERO + costWithUsage

        // when
        val report = costReport(
            stats = costWithUsage,
            totalStats = total
        )

        // then
        report sameAs $$"""
            |                | request | total | request cost | total cost |
            |----------------|---------|-------|--------------|------------|
            | input          |    1000 |  1000 |       $0.003 |     $0.003 |
            | output         |     200 |   200 |       $0.003 |     $0.003 |
            | cache 5m write |     400 |   400 |      $0.0015 |    $0.0015 |
            | cache 1h write |     300 |   300 |      $0.0018 |    $0.0018 |
            | cache read     |    3000 |  3000 |      $0.0009 |    $0.0009 |
            | web search     |       2 |     2 |        $0.02 |      $0.02 |
            |                |         |       |              |            |
            |                |         |       |      $0.0302 |    $0.0302 |

        """.trimIndent()
    }

}