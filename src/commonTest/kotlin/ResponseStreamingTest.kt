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

package com.xemantic.ai.anthropic

import com.xemantic.ai.anthropic.content.Text
import com.xemantic.ai.anthropic.content.ToolUse
import com.xemantic.ai.anthropic.error.AnthropicApiException
import com.xemantic.ai.anthropic.event.Event
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.ai.anthropic.message.Message
import com.xemantic.ai.anthropic.message.StopReason
import com.xemantic.ai.anthropic.message.addCacheBreakpoint
import com.xemantic.ai.anthropic.message.plusAssign
import com.xemantic.ai.anthropic.message.toMessageResponse
import com.xemantic.ai.anthropic.content.unaryPlus
import com.xemantic.ai.anthropic.test.fetchSkillText
import com.xemantic.ai.anthropic.test.testAnthropic
import com.xemantic.ai.anthropic.test.uniqueSuffix
import com.xemantic.ai.anthropic.usage.ServiceTier
import com.xemantic.ai.anthropic.usage.Speed
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFailsWith

class ResponseStreamingTest {

    @Test
    fun `should stream the response`() = runTest {
        // given
        val client = testAnthropic()

        // when
        val chunkedResponse = client.messages.stream {
            +"Say: 'The sun slowly dipped below the horizon, painting the sky in a breathtaking array of oranges, pinks, and purples.'"
        }
            .filterIsInstance<Event.ContentBlockDelta>()
            .filter { it.delta is Event.ContentBlockDelta.Delta.TextDelta }
            .map { (it.delta as Event.ContentBlockDelta.Delta.TextDelta).text }
            .toList()
            .joinToString(separator = "|")

        // then
        println("chunked response: $chunkedResponse")
        val response = chunkedResponse.replace("|", "")
        assert(response == "The sun slowly dipped below the horizon, painting the sky in a breathtaking array of oranges, pinks, and purples.")
    }

    @Test
    fun `should analyze a text big enough to activate caching`() = runTest {
        // given
        val skillText = fetchSkillText()
        val anthropic = testAnthropic()
        val conversation = mutableListOf<Message>()
        conversation += "How many times YAML is mentioned? (Answer format: `YAML: count`): ${skillText + uniqueSuffix()}"

        // when
        val response1 = anthropic.messages.stream {
            messages = conversation.addCacheBreakpoint()
        }.toMessageResponse()
        conversation += response1

        response1 should {
            have(text!!.contains("YAML", ignoreCase = true))
            usage should {
                have(cacheReadInputTokens!! == 0)
                have(cacheCreationInputTokens!! > 4096)
                cacheCreation should {
                    have(ephemeral5mInputTokens!! == cacheCreationInputTokens)
                    have(ephemeral1hInputTokens!! == 0)
                }
            }
        }

        conversation += "How many times YAML is mentioned there?"
        val response2 = anthropic.messages.stream {
            messages = conversation.addCacheBreakpoint()
        }.onEach {
            if (it is Event.ContentBlockDelta && it.delta is Event.ContentBlockDelta.Delta.TextDelta) {
                print(it.delta.text)
            }
        }.toMessageResponse()
        response2.usage should {
            // The API may either return a cache_read or refresh the cache
            // (re-create at the same prefix size). Both indicate the cacheable
            // prefix was recognized - assert the combined cached prefix size
            // covers the original creation regardless of which path was taken.
            have((cacheReadInputTokens ?: 0) + (cacheCreationInputTokens ?: 0) > 4096)
            // cacheCreation is only present when the API actually re-created
            // the cache; on a pure cache_read it is null.
            if ((cacheCreationInputTokens ?: 0) > 0) {
                cacheCreation should {
                    have(ephemeral5mInputTokens!! == cacheCreationInputTokens)
                    have(ephemeral1hInputTokens!! == 0)
                }
            }
        }
    }

    @Test
    fun `should accumulate sequential blocks that reuse the same index`() = runTest {
        // given
        // Real Kimi behavior observed via Moonshot's compat layer: the
        // provider opens, fills, and closes a tool_use block at index 0,
        // then immediately opens a separate text block at the same index.
        // Both blocks must appear in the response in arrival order.
        val events = listOf(
            """
                {
                  "type": "message_start",
                  "message": {
                    "type": "message",
                    "id": "msg_test",
                    "model": "claude-haiku-4-5",
                    "role": "assistant",
                    "content": [],
                    "stop_reason": null,
                    "stop_sequence": null,
                    "usage": {"input_tokens": 10, "output_tokens": 1}
                  }
                }
            """,
            """
                {
                  "type": "content_block_start",
                  "index": 0,
                  "content_block": {
                    "type": "tool_use",
                    "id": "toolu_1",
                    "name": "calc",
                    "input": {}
                  }
                }
            """,
            """
                {
                  "type": "content_block_delta",
                  "index": 0,
                  "delta": {"type": "input_json_delta", "partial_json": "{\"x\":1}"}
                }
            """,
            """{"type": "content_block_stop", "index": 0}""",
            """
                {
                  "type": "content_block_start",
                  "index": 0,
                  "content_block": {"type": "text", "text": ""}
                }
            """,
            """{"type": "content_block_stop", "index": 0}""",
            """
                {
                  "type": "message_delta",
                  "delta": {"stop_reason": "tool_use", "stop_sequence": null},
                  "usage": {"output_tokens": 5}
                }
            """,
            """{"type": "message_stop"}"""
        ).map { anthropicJson.decodeFromString<Event>(it) }

        // when
        val response = events.asFlow().toMessageResponse()

        // then
        response.content should {
            have(size == 2)
            (this[0] as ToolUse) should {
                have(name == "calc")
                have(id == "toolu_1")
                have(input["x"]?.toString() == "1")
            }
            (this[1] as Text) should {
                have(text == "")
            }
        }
    }

    @Test
    fun `should preserve service tier and speed and inference geo of message_start usage`() = runTest {
        // given
        // these attributes are reported only in message_start,
        // and they decide how the response is priced
        val events = listOf(
            """
                {
                  "type": "message_start",
                  "message": {
                    "type": "message",
                    "id": "msg_test",
                    "model": "claude-opus-5-5",
                    "role": "assistant",
                    "content": [],
                    "stop_reason": null,
                    "stop_sequence": null,
                    "usage": {
                      "input_tokens": 10,
                      "output_tokens": 1,
                      "service_tier": "standard",
                      "speed": "fast",
                      "inference_geo": "us"
                    }
                  }
                }
            """,
            """
                {
                  "type": "message_delta",
                  "delta": {"stop_reason": "end_turn", "stop_sequence": null},
                  "usage": {"output_tokens": 5}
                }
            """,
            """{"type": "message_stop"}"""
        ).map { anthropicJson.decodeFromString<Event>(it) }

        // when
        val response = events.asFlow().toMessageResponse()

        // then
        response.usage should {
            have(inputTokens == 10)
            have(outputTokens == 5)
            have(serviceTier == ServiceTier.Standard)
            have(speed == Speed.Fast)
            have(inferenceGeo == "us")
        }
    }

    @Test
    fun `should accumulate a stream ending with unknown or missing stop reason`() = runTest {
        // given
        val messageStart = """
            {
              "type": "message_start",
              "message": {
                "type": "message",
                "id": "msg_test",
                "model": "claude-opus-5-5",
                "role": "assistant",
                "content": [],
                "stop_reason": null,
                "stop_sequence": null,
                "usage": {"input_tokens": 10, "output_tokens": 1}
              }
            }
        """
        val messageStop = """{"type": "message_stop"}"""
        val unknownStopReasonEvents = listOf(
            messageStart,
            """
                {
                  "type": "message_delta",
                  "delta": {"stop_reason": "compaction", "stop_sequence": null},
                  "usage": {"output_tokens": 5}
                }
            """,
            messageStop
        ).map { anthropicJson.decodeFromString<Event>(it) }
        val missingStopReasonEvents = listOf(
            messageStart,
            """
                {
                  "type": "message_delta",
                  "delta": {"stop_reason": null},
                  "usage": {"output_tokens": 5}
                }
            """,
            messageStop
        ).map { anthropicJson.decodeFromString<Event>(it) }

        // when
        val unknownStopReasonResponse = unknownStopReasonEvents.asFlow().toMessageResponse()
        val missingStopReasonResponse = missingStopReasonEvents.asFlow().toMessageResponse()

        // then
        assert(unknownStopReasonResponse.stopReason == StopReason.Unknown("compaction"))
        assert(missingStopReasonResponse.stopReason == null)
    }

    @Test
    fun `should tolerate cross-block event interleaving`() = runTest {
        // given
        // Synthetic event sequence simulating an Anthropic-compatible provider
        // that interleaves events across distinct content-block indices: block 1
        // starts before block 0 stops, and deltas alternate between indices.
        // Deltas are routed by event.index to the open builder for that index.
        val events = listOf(
            """
                {
                  "type": "message_start",
                  "message": {
                    "type": "message",
                    "id": "msg_test",
                    "model": "claude-haiku-4-5",
                    "role": "assistant",
                    "content": [],
                    "stop_reason": null,
                    "stop_sequence": null,
                    "usage": {"input_tokens": 10, "output_tokens": 1}
                  }
                }
            """,
            """
                {
                  "type": "content_block_start",
                  "index": 0,
                  "content_block": {"type": "text", "text": ""}
                }
            """,
            """
                {
                  "type": "content_block_delta",
                  "index": 0,
                  "delta": {"type": "text_delta", "text": "Hello "}
                }
            """,
            """
                {
                  "type": "content_block_start",
                  "index": 1,
                  "content_block": {
                    "type": "tool_use",
                    "id": "toolu_1",
                    "name": "calc",
                    "input": {}
                  }
                }
            """,
            """
                {
                  "type": "content_block_delta",
                  "index": 0,
                  "delta": {"type": "text_delta", "text": "World"}
                }
            """,
            """
                {
                  "type": "content_block_delta",
                  "index": 1,
                  "delta": {"type": "input_json_delta", "partial_json": "{\"x\""}
                }
            """,
            """{"type": "content_block_stop", "index": 0}""",
            """
                {
                  "type": "content_block_delta",
                  "index": 1,
                  "delta": {"type": "input_json_delta", "partial_json": ":1}"}
                }
            """,
            """{"type": "content_block_stop", "index": 1}""",
            """
                {
                  "type": "message_delta",
                  "delta": {"stop_reason": "tool_use", "stop_sequence": null},
                  "usage": {"output_tokens": 5}
                }
            """,
            """{"type": "message_stop"}"""
        ).map { anthropicJson.decodeFromString<Event>(it) }

        // when
        val response = events.asFlow().toMessageResponse()

        // then
        response.content should {
            have(size == 2)
            // Content is emitted in start-event arrival order; here that
            // matches the indices, but the contract is arrival order — see
            // toMessageResponse's `builders` list (not a sort by index).
            (this[0] as Text) should {
                have(text == "Hello World")
            }
            (this[1] as ToolUse) should {
                have(name == "calc")
                have(id == "toolu_1")
                have(input["x"]?.toString() == "1")
            }
        }
    }

    @Test
    fun `should tolerate missing final content_block_stop`() = runTest {
        // given
        // Synthetic event sequence simulating a provider that omits the final
        // content_block_stop before message_stop.
        val events = listOf(
            """
                {
                  "type": "message_start",
                  "message": {
                    "type": "message",
                    "id": "msg_test",
                    "model": "claude-haiku-4-5",
                    "role": "assistant",
                    "content": [],
                    "stop_reason": null,
                    "stop_sequence": null,
                    "usage": {"input_tokens": 10, "output_tokens": 1}
                  }
                }
            """,
            """
                {
                  "type": "content_block_start",
                  "index": 0,
                  "content_block": {"type": "text", "text": ""}
                }
            """,
            """
                {
                  "type": "content_block_delta",
                  "index": 0,
                  "delta": {"type": "text_delta", "text": "Hello"}
                }
            """,
            """
                {
                  "type": "message_delta",
                  "delta": {"stop_reason": "end_turn", "stop_sequence": null},
                  "usage": {"output_tokens": 5}
                }
            """,
            """{"type": "message_stop"}"""
        ).map { anthropicJson.decodeFromString<Event>(it) }

        // when
        val response = events.asFlow().toMessageResponse()

        // then
        response.content should {
            have(size == 1)
            filterIsInstance<Text>().first() should {
                have(text == "Hello")
            }
        }
    }

    @Test
    fun `should throw on content_block_delta for an unopened index`() = runTest {
        // given
        // A content_block_delta without a preceding content_block_start at
        // the same index cannot be interpreted (the delta type alone does
        // not tell us which block kind to create), so toMessageResponse must
        // fail loudly rather than silently dropping the delta.
        val events = listOf(
            """
                {
                  "type": "message_start",
                  "message": {
                    "type": "message",
                    "id": "msg_test",
                    "model": "claude-haiku-4-5",
                    "role": "assistant",
                    "content": [],
                    "stop_reason": null,
                    "stop_sequence": null,
                    "usage": {"input_tokens": 10, "output_tokens": 1}
                  }
                }
            """,
            """
                {
                  "type": "content_block_delta",
                  "index": 0,
                  "delta": {"type": "text_delta", "text": "Hello"}
                }
            """,
            """{"type": "message_stop"}"""
        ).map { anthropicJson.decodeFromString<Event>(it) }

        // when / then
        assertFailsWith<IllegalStateException> {
            events.asFlow().toMessageResponse()
        }
    }

    @Test
    fun `should return error when error is expected`() = runTest {
        // given
        val anthropic = testAnthropic()

        // when
        val exception = assertFailsWith<AnthropicApiException> {
            anthropic.messages.stream {
                maxTokens = 1000000000
                +"Foo"
            }.toMessageResponse()
        }

        // then
        exception.error should {
            have(type == "invalid_request_error")
            have(message == "max_tokens: 1000000000 > 64000, which is the maximum allowed number of output tokens for claude-haiku-4-5-20251001")
        }
    }

}
