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

package com.xemantic.ai.anthropic.usage

import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlin.test.Test
import kotlin.test.assertFails

class UsageTest {

    // given - ServerToolUsage instances
    val serverToolUse1 = ServerToolUsage {
        webSearchRequests = 5
        webFetchRequests = 3
    }

    val serverToolUse2 = ServerToolUsage {
        webSearchRequests = 5
        webFetchRequests = 3
    }

    val serverToolUse3 = ServerToolUsage {
        webSearchRequests = 10
        webFetchRequests = 7
    }

    // given - CacheCreation instances
    val cacheCreation1 = CacheCreation {
        ephemeral5mInputTokens = 10
        ephemeral1hInputTokens = 20
    }

    val cacheCreation2 = CacheCreation {
        ephemeral5mInputTokens = 10
        ephemeral1hInputTokens = 20
    }

    val cacheCreation3 = CacheCreation {
        ephemeral5mInputTokens = 30
        ephemeral1hInputTokens = 40
    }

    // given - Usage instances
    val usage1 = Usage {
        inputTokens = 1
        outputTokens = 2
        cacheCreationInputTokens = 3
        cacheReadInputTokens = 4
    }

    val usage2 = Usage {
        inputTokens = 1
        outputTokens = 2
        cacheCreationInputTokens = 3
        cacheReadInputTokens = 4
    }

    val usage3 = Usage {
        inputTokens = 5
        outputTokens = 6
        cacheCreationInputTokens = 7
        cacheReadInputTokens = 8
    }

    @Test
    fun `should deserialize request attributes of Usage`() {
        // given
        val json = """
            {
              "input_tokens": 10,
              "output_tokens": 20,
              "service_tier": "batch",
              "speed": "fast",
              "inference_geo": "us"
            }
        """.trimIndent()

        // when
        val usage = anthropicJson.decodeFromString<Usage>(json)

        // then
        usage should {
            have(serviceTier == ServiceTier.Batch)
            have(speed == Speed.Fast)
            have(inferenceGeo == "us")
        }
    }

    @Test
    fun `should preserve unknown speed and service tier of Usage`() {
        // given
        val json = """
            {
              "input_tokens": 10,
              "output_tokens": 20,
              "service_tier": "flex",
              "speed": "turbo"
            }
        """.trimIndent()

        // when
        val usage = anthropicJson.decodeFromString<Usage>(json)

        // then
        usage should {
            have(serviceTier == ServiceTier.Unknown("flex"))
            have(speed == Speed.Unknown("turbo"))
            have(inferenceGeo == null)
        }
    }

    @Test
    fun `should serialize request attributes of Usage`() {
        // given
        val usage = Usage {
            inputTokens = 10
            outputTokens = 20
            serviceTier = ServiceTier.Batch
            speed = Speed.Fast
            inferenceGeo = "us"
        }

        // when
        val json = anthropicJson.encodeToString(usage)

        // then
        json sameAsJson """
            {
              "input_tokens": 10,
              "output_tokens": 20,
              "service_tier": "batch",
              "speed": "fast",
              "inference_geo": "us"
            }
        """.trimIndent()
    }

    @Test
    fun `should serialize unknown speed and service tier of Usage`() {
        // given
        val usage = Usage {
            inputTokens = 10
            outputTokens = 20
            serviceTier = ServiceTier.Unknown("flex")
            speed = Speed.Unknown("turbo")
        }

        // when
        val json = anthropicJson.encodeToString(usage)

        // then
        json sameAsJson """
            {
              "input_tokens": 10,
              "output_tokens": 20,
              "service_tier": "flex",
              "speed": "turbo"
            }
        """.trimIndent()
    }

    @Test
    fun `should omit request attributes of Usage when not set`() {
        // given
        val usage = Usage {
            inputTokens = 10
            outputTokens = 20
        }

        // when
        val json = anthropicJson.encodeToString(usage)

        // then
        json sameAsJson """
            {
              "input_tokens": 10,
              "output_tokens": 20
            }
        """.trimIndent()
    }

    @Test
    fun `should create Usage instance`() {
        Usage {
            inputTokens = 1
            outputTokens = 2
            cacheCreationInputTokens = 3
            cacheReadInputTokens = 4
        } should {
            have(inputTokens == 1)
            have(outputTokens == 2)
            have(cacheCreationInputTokens == 3)
            have(cacheReadInputTokens == 4)
        }
    }

    @Test
    fun `should create Usage instance if cache properties are not provided`() {
        Usage {
            inputTokens = 1
            outputTokens = 2
        } should {
            have(inputTokens == 1)
            have(outputTokens == 2)
            have(cacheCreationInputTokens == null)
            have(cacheReadInputTokens == null)
        }
    }

    @Test
    fun `should fail to create Usage instance without properties`() {
        assertFails {
            Usage {}
        } should {
            have(message == "Cannot build Usage: missing required properties [inputTokens, outputTokens]")
        }
    }

    @Test
    fun `should return true for equal Usage objects and false for non-equal`() {
        @Suppress("KotlinConstantConditions")
        assert(usage1 == usage1)
        assert(usage1 == usage2)
        assert(usage1 != usage3)
    }

    @Test
    fun `should return the same hashCode for equal Usage objects`() {
        assert(usage1.hashCode() == usage1.hashCode())
        assert(usage1.hashCode() == usage2.hashCode())
        assert(usage1.hashCode() != usage3.hashCode())
    }

    @Test
    fun `should create CacheCreation instance`() {
        CacheCreation {
            ephemeral5mInputTokens = 10
            ephemeral1hInputTokens = 20
        } should {
            have(ephemeral5mInputTokens == 10)
            have(ephemeral1hInputTokens == 20)
        }
    }

    @Test
    fun `should create CacheCreation instance without properties`() {
        CacheCreation {} should {
            have(ephemeral5mInputTokens == null)
            have(ephemeral1hInputTokens == null)
        }
    }

    @Test
    fun `should return true for equal CacheCreation objects and false for non-equal`() {
        @Suppress("KotlinConstantConditions")
        assert(cacheCreation1 == cacheCreation1)
        assert(cacheCreation1 == cacheCreation2)
        assert(cacheCreation1 != cacheCreation3)
    }

    @Test
    fun `should return the same hashCode for equal CacheCreation objects`() {
        assert(cacheCreation1.hashCode() == cacheCreation1.hashCode())
        assert(cacheCreation1.hashCode() == cacheCreation2.hashCode())
        assert(cacheCreation1.hashCode() != cacheCreation3.hashCode())
    }

    @Test
    fun `should create ServerToolUsage instance`() {
        ServerToolUsage {
            webSearchRequests = 5
            webFetchRequests = 3
        } should {
            have(webSearchRequests == 5)
            have(webFetchRequests == 3)
        }
    }

    @Test
    fun `should create ServerToolUsage instance with no properties`() {
        ServerToolUsage {} should {
            have(webSearchRequests == null)
            have(webFetchRequests == null)
        }
    }

    @Test
    fun `should return true for equal ServerToolUsage objects and false for non-equal`() {
        @Suppress("KotlinConstantConditions")
        assert(serverToolUse1 == serverToolUse1)
        assert(serverToolUse1 == serverToolUse2)
        assert(serverToolUse1 != serverToolUse3)
    }

    @Test
    fun `should return the same hashCode for equal ServerToolUsage objects`() {
        assert(serverToolUse1.hashCode() == serverToolUse1.hashCode())
        assert(serverToolUse1.hashCode() == serverToolUse2.hashCode())
        assert(serverToolUse1.hashCode() != serverToolUse3.hashCode())
    }

    @Test
    fun `should create Usage instance with serverToolUse`() {
        Usage {
            inputTokens = 1
            outputTokens = 2
            serverToolUse = serverToolUse1
        } should {
            have(inputTokens == 1)
            have(outputTokens == 2)
            have(serverToolUse == serverToolUse1)
        }
    }

    @Test
    fun `should deserialize ServerToolUsage with code execution requests`() {
        // given
        val json = """
            {
              "input_tokens": 105,
              "output_tokens": 239,
              "server_tool_use": {
                "code_execution_requests": 1
              }
            }
        """.trimIndent()

        // when
        val usage = anthropicJson.decodeFromString<Usage>(json)

        // then
        usage.serverToolUse should {
            have(codeExecutionRequests == 1)
            have(webSearchRequests == null)
            have(webFetchRequests == null)
        }
    }

    @Test
    fun `should create ServerToolUsage with only webFetchRequests`() {
        ServerToolUsage {
            webFetchRequests = 8
        } should {
            have(webSearchRequests == null)
            have(webFetchRequests == 8)
        }
    }

}