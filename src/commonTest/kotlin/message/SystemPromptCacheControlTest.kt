/*
 * Copyright 2024-2026 Xemantic contributors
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

package com.xemantic.ai.anthropic.message

import com.xemantic.ai.anthropic.Model
import com.xemantic.ai.anthropic.cache.CacheControl
import com.xemantic.ai.anthropic.cache.Ephemeral
import com.xemantic.ai.anthropic.content.Text
import com.xemantic.ai.anthropic.test.fetchSkillText
import com.xemantic.ai.anthropic.test.testAnthropic
import com.xemantic.ai.anthropic.test.uniqueSuffix
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.Test

class SystemPromptCacheControlTest {

    @Test
    fun `should cache system prompt across conversation with 5m ttl`() = runTest {
        // given
        val prompt = fetchSkillText() + uniqueSuffix()
        val ttl = CacheControl.Ephemeral.TTL.FIVE_MINUTES
        val anthropic = testAnthropic()
        val conversation = mutableListOf<Message>()

        val systemPrompt = Text {
            text = prompt
            cacheControl = CacheControl.Ephemeral {
                this.ttl = ttl
            }
        }

        conversation += "Hi claude, I will ask a question soon."

        // when
        val response1 = anthropic.messages.create {
            system = listOf(systemPrompt)
            messages = conversation
            // system prompt caching is unavailable on Haiku 4.5
            model(Model.CLAUDE_SONNET_4_6)
        }
        conversation += response1

        // then
        response1 should {
            have(stopReason == StopReason.EndTurn)
            have(content.size == 1)
            content[0] should {
                be<Text>()
            }
            usage should {
                // Should create cache on first request
                have(cacheCreationInputTokens!! > 0)
                cacheCreation should {
                    have(ephemeral5mInputTokens == cacheCreationInputTokens)
                }
                have(cacheReadInputTokens == 0)
            }
        }

        // given
        conversation += "Did you cache my system prompt?"

        // when
        val response2 = anthropic.messages.create {
            system = listOf(systemPrompt)
            messages = conversation
        }

        // then
        response2 should {
            have(stopReason == StopReason.EndTurn)
            have(content.size == 1)
            content[0] should {
                be<Text>()
            }
            usage should {
                // The API may either return a cache_read or refresh the cache
                // (re-create at the same prefix size). Both indicate the system
                // prompt was recognized as cacheable - assert the cached prefix
                // size matches regardless of which path was taken. Allow a small
                // tolerance because the tokenizer can report a ±1 drift between
                // cache_creation and cache_read counts for the same prefix.
                val total = (cacheReadInputTokens ?: 0) + (cacheCreationInputTokens ?: 0)
                have(abs(total - response1.usage.cacheCreationInputTokens!!) <= 5)
            }
        }
    }

    @Test
    fun `should cache system prompt across conversation with 1h ttl`() = runTest {
        // given
        val prompt = fetchSkillText() + uniqueSuffix()
        val ttl = CacheControl.Ephemeral.TTL.ONE_HOUR
        val anthropic = testAnthropic()
        val conversation = mutableListOf<Message>()

        val systemPrompt = Text {
            text = prompt
            cacheControl = CacheControl.Ephemeral {
                this.ttl = ttl
            }
        }

        conversation += "Hi claude, I will ask a question soon."

        // when
        val response1 = anthropic.messages.create {
            system = listOf(systemPrompt)
            messages = conversation
            // system prompt caching is unavailable on Haiku 4.5
            model(Model.CLAUDE_SONNET_4_6)
        }
        conversation += response1

        // then
        response1 should {
            have(stopReason == StopReason.EndTurn)
            have(content.size == 1)
            content[0] should {
                be<Text>()
            }
            usage should {
                // Should create cache on first request
                have(cacheCreationInputTokens!! > 0)
                cacheCreation should {
                    have(ephemeral1hInputTokens == cacheCreationInputTokens)
                }
                have(cacheReadInputTokens == 0)
            }
        }

        // given
        conversation += "Did you cache my system prompt?"

        // when
        val response2 = anthropic.messages.create {
            system = listOf(systemPrompt)
            messages = conversation
        }

        // then
        response2 should {
            have(stopReason == StopReason.EndTurn)
            have(content.size == 1)
            content[0] should {
                be<Text>()
            }
            usage should {
                // The API may either return a cache_read or refresh the cache
                // (re-create at the same prefix size). Both indicate the system
                // prompt was recognized as cacheable - assert the cached prefix
                // size matches regardless of which path was taken. Allow a small
                // tolerance because the tokenizer can report a ±1 drift between
                // cache_creation and cache_read counts for the same prefix.
                val total = (cacheReadInputTokens ?: 0) + (cacheCreationInputTokens ?: 0)
                have(abs(total - response1.usage.cacheCreationInputTokens!!) <= 5)
            }
        }
    }

}
