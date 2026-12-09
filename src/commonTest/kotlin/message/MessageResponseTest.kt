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

import com.xemantic.ai.anthropic.Response
import com.xemantic.ai.anthropic.content.*
import com.xemantic.ai.anthropic.content.Result
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.ai.anthropic.tool.Input
import com.xemantic.ai.anthropic.tool.WebFetch
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.kotlin.test.*
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.test.Test
import kotlin.time.Instant

/**
 * Tests the JSON format of deserialized Anthropic API message responses.
 */
class MessageResponseTest {

    @Test
    fun `should deserialize ToolUse message response`() {
        // given
        val jsonResponse = """
            {
              "id": "msg_01PspkNzNG3nrf5upeTsmWLF",
              "type": "message",
              "role": "assistant",
              "model": "claude-sonnet-4-5-20250929",
              "content": [
                {
                  "type": "tool_use",
                  "id": "toolu_01YHJK38TBKCRPn7zfjxcKHx",
                  "name": "calculator",
                  "input": {
                    "operation": "MULTIPLY",
                    "a": 15,
                    "b": 7
                  }
                }
              ],
              "stop_reason": "tool_use",
              "stop_sequence": null,
              "usage": {
                "input_tokens": 419,
                "output_tokens": 86
              }
            }
        """

        // when
        val response = anthropicJson.decodeFromString<Response>(jsonResponse)

        // then
        response should {
            be<MessageResponse>()
            have(id == "msg_01PspkNzNG3nrf5upeTsmWLF")
            have(role == "assistant")
            have(model == "claude-sonnet-4-5-20250929")
            have(content.size == 1)
            have(stopReason == StopReason.ToolUse)
            have(stopSequence == null)
            have(
                usage == Usage {
                    inputTokens = 419
                    outputTokens = 86
                }
            )
            content[0] should {
                be<ToolUse>()
                have(id == "toolu_01YHJK38TBKCRPn7zfjxcKHx")
                have(name == "calculator")
                have(input == buildJsonObject {
                    put("operation", JsonPrimitive("MULTIPLY"))
                    put("a", JsonPrimitive(15))
                    put("b", JsonPrimitive(7))
                })
            }
        }
    }

    @Test
    fun `should return response text content`() {
        val response = MessageResponse {
            id = "foo"
            role = "assistant"
            content = listOf(
                Text("bar")
            )
            model = "claude-3-5-sonnet-20241022"
            stopReason = StopReason.EndTurn
            stopSequence = null
            usage = Usage {
                inputTokens = 419
                outputTokens = 86
            }
        }
        assert(response.text == "bar")
    }

    // most likely never happens, but let's check anyway
    @Test
    fun `should return response text content with multiple texts`() {
        val response = MessageResponse {
            id = "foo"
            role = "assistant"
            content = listOf(
                Text("bar "),
                Text("buzz")
            )
            model = "claude-3-5-sonnet-20241022"
            stopReason = StopReason.EndTurn
            stopSequence = null
            usage = Usage {
                inputTokens = 419
                outputTokens = 86
            }
        }
        assert(response.text == "bar buzz")
    }

    // most likely never happens, but let's check anyway
    @Test
    fun `should return null text if response does not contain Text content`() {
        val response = MessageResponse {
            id = "foo"
            role = "assistant"
            content = listOf(
                ToolUse {
                    id = "42"
                    name = ""
                    input = buildJsonObject {
                        put("foo", JsonPrimitive("bar"))
                    }
                }
            )
            model = "claude-3-5-sonnet-20241022"
            stopReason = StopReason.EndTurn
            stopSequence = null
            usage = Usage {
                inputTokens = 419
                outputTokens = 86
            }
        }
        assert(response.text == null)
    }

    @Test
    fun `should return the first toolUse if the content contains ToolUse`() {
        val response = MessageResponse {
            id = "foo"
            role = "assistant"
            content = listOf(
                ToolUse {
                    id = "42"
                    name = "tool42"
                    input = buildJsonObject {
                        put("foo", JsonPrimitive("bar"))
                    }
                }
            )
            model = "claude-3-5-sonnet-20241022"
            stopReason = StopReason.EndTurn
            stopSequence = null
            usage = Usage {
                inputTokens = 419
                outputTokens = 86
            }
        }
        response.toolUse should {
            have(id == "42")
            have(name == "tool42")
        }
    }

    @Test
    fun `should return the first toolUse if the content contains multiple ToolUse`() {
        val response = MessageResponse {
            id = "foo"
            role = "assistant"
            content = listOf(
                ToolUse {
                    id = "42"
                    name = "tool42"
                    input = buildJsonObject {
                        put("foo", JsonPrimitive("bar"))
                    }
                },
                ToolUse {
                    id = "43"
                    name = "tool43"
                    input = buildJsonObject {
                        put("foo", JsonPrimitive("bar"))
                    }
                }
            )
            model = "claude-3-5-sonnet-20241022"
            stopReason = StopReason.EndTurn
            stopSequence = null
            usage = Usage {
                inputTokens = 419
                outputTokens = 86
            }
        }
        response.toolUse should {
            have(id == "42")
            have(name == "tool42")
        }
    }

    @Test
    fun `should return null toolUse if the content does not contain ToolUse`() {
        val response = MessageResponse {
            id = "foo"
            role = "assistant"
            content = listOf(
                Text("bar")
            )
            model = "claude-3-5-sonnet-20241022"
            stopReason = StopReason.EndTurn
            stopSequence = null
            usage = Usage {
                inputTokens = 419
                outputTokens = 86
            }
        }
        assert(response.toolUse == null)
    }

    @Test
    fun `should return all the toolUses if the content contains multiple ToolUse`() {
        val response = MessageResponse {
            id = "foo"
            role = "assistant"
            content = listOf(
                Text("bar"),
                ToolUse {
                    id = "42"
                    name = "tool42"
                    input = buildJsonObject {
                        put("foo", JsonPrimitive("bar"))
                    }
                },
                ToolUse {
                    id = "43"
                    name = "tool43"
                    input = buildJsonObject {
                        put("foo", JsonPrimitive("bar"))
                    }
                }
            )
            model = "claude-3-5-sonnet-20241022"
            stopReason = StopReason.EndTurn
            stopSequence = null
            usage = Usage {
                inputTokens = 419
                outputTokens = 86
            }
        }
        response.toolUses should {
            have(size == 2)
            have(get(0).id == "42")
            have(get(1).id == "43")
        }
    }

    @Test
    fun `should return empty toolUses if the content contains no ToolUse`() {
        val response = MessageResponse {
            id = "foo"
            role = "assistant"
            content = listOf(
                Text("bar")
            )
            model = "claude-3-5-sonnet-20241022"
            stopReason = StopReason.EndTurn
            stopSequence = null
            usage = Usage {
                inputTokens = 419
                outputTokens = 86
            }
        }
        response should {
            have(toolUses.isEmpty())
        }
    }

    @Test
    fun `should deserialize pause_turn stop reason`() {
        // given
        val jsonResponse = """
            {
              "id": "msg_01PauseTurn",
              "type": "message",
              "role": "assistant",
              "model": "claude-sonnet-4-5-20250929",
              "content": [
                {
                  "type": "text",
                  "text": "Let me keep searching."
                }
              ],
              "stop_reason": "pause_turn",
              "stop_sequence": null,
              "usage": {
                "input_tokens": 100,
                "output_tokens": 20
              }
            }
        """.trimIndent()

        // when
        val response = anthropicJson.decodeFromString<Response>(jsonResponse)

        // then
        response should {
            be<MessageResponse>()
            have(stopReason == StopReason.PauseTurn)
            have(stopDetails == null)
        }
    }

    @Test
    fun `should deserialize refusal stop reason with stop_details`() {
        // given
        val jsonResponse = """
            {
              "id": "msg_01Refusal",
              "type": "message",
              "role": "assistant",
              "model": "claude-sonnet-4-5-20250929",
              "content": [],
              "stop_reason": "refusal",
              "stop_sequence": null,
              "stop_details": {
                "type": "refusal",
                "category": "cyber",
                "explanation": "The request was declined for safety reasons."
              },
              "usage": {
                "input_tokens": 100,
                "output_tokens": 0
              }
            }
        """.trimIndent()

        // when
        val response = anthropicJson.decodeFromString<Response>(jsonResponse)

        // then
        response should {
            be<MessageResponse>()
            have(stopReason == StopReason.Refusal)
            have(content.isEmpty())
            stopDetails!! should {
                have(type == "refusal")
                have(category == "cyber")
                have(explanation == "The request was declined for safety reasons.")
            }
        }
    }

    @Test
    fun `should deserialize refusal stop_details with null category`() {
        // given
        val jsonResponse = """
            {
              "id": "msg_01RefusalNoCategory",
              "type": "message",
              "role": "assistant",
              "model": "claude-sonnet-4-5-20250929",
              "content": [],
              "stop_reason": "refusal",
              "stop_sequence": null,
              "stop_details": {
                "type": "refusal"
              },
              "usage": {
                "input_tokens": 100,
                "output_tokens": 0
              }
            }
        """.trimIndent()

        // when
        val response = anthropicJson.decodeFromString<Response>(jsonResponse)

        // then
        response should {
            be<MessageResponse>()
            have(stopReason == StopReason.Refusal)
            stopDetails!! should {
                have(type == "refusal")
                have(category == null)
                have(explanation == null)
            }
        }
    }

    @Test
    fun `should deserialize model_context_window_exceeded stop reason`() {
        // given
        val jsonResponse = """
            {
              "id": "msg_01ContextExceeded",
              "type": "message",
              "role": "assistant",
              "model": "claude-sonnet-4-5-20250929",
              "content": [
                {
                  "type": "text",
                  "text": "Partial answer"
                }
              ],
              "stop_reason": "model_context_window_exceeded",
              "stop_sequence": null,
              "usage": {
                "input_tokens": 100,
                "output_tokens": 20
              }
            }
        """.trimIndent()

        // when
        val response = anthropicJson.decodeFromString<Response>(jsonResponse)

        // then
        response should {
            be<MessageResponse>()
            have(stopReason == StopReason.ModelContextWindowExceeded)
            have(stopDetails == null)
        }
    }

    @Test
    fun `should deserialize unknown stop reason`() {
        // given
        val jsonResponse = """
            {
              "id": "msg_01UnknownStopReason",
              "type": "message",
              "role": "assistant",
              "model": "claude-sonnet-4-5-20250929",
              "content": [],
              "stop_reason": "compaction",
              "stop_sequence": null,
              "usage": {
                "input_tokens": 100,
                "output_tokens": 20
              }
            }
        """.trimIndent()

        // when
        val response = anthropicJson.decodeFromString<Response>(jsonResponse)

        // then
        response should {
            be<MessageResponse>()
            have(stopReason == StopReason.Unknown("compaction"))
            have(stopReason!!.value == "compaction")
        }
    }

    @Test
    fun `should serialize unknown stop reason as its API value`() {
        // given
        val stopReason: StopReason = StopReason.Unknown("compaction")

        // when
        val json = anthropicJson.encodeToString(stopReason)

        // then
        assert(json == "\"compaction\"")
    }

    @Test
    fun `should serialize refusal MessageResponse with stop_details to JSON via toString`() {
        // given
        val response = MessageResponse {
            model = "claude-sonnet-4-5-20250929"
            id = "msg_01Refusal"
            role = "assistant"
            content = emptyList()
            stopReason = StopReason.Refusal
            stopSequence = null
            usage = Usage {
                inputTokens = 100
                outputTokens = 0
            }
            stopDetails = StopDetails {
                type = "refusal"
                category = "cyber"
                explanation = "The request was declined for safety reasons."
            }
        }

        // when
        val json = response.toString()

        // then
        json sameAs /* language=json */ """
            {
              "type": "message",
              "model": "claude-sonnet-4-5-20250929",
              "id": "msg_01Refusal",
              "role": "assistant",
              "content": [],
              "stop_reason": "refusal",
              "usage": {
                "input_tokens": 100,
                "output_tokens": 0
              },
              "stop_details": {
                "type": "refusal",
                "category": "cyber",
                "explanation": "The request was declined for safety reasons."
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should serialize complex MessageResponse with WebFetch content to JSON via toString`() {
        val response = MessageResponse {
            model = "claude-sonnet-4-5-20250929"
            id = "msg_01WebFetchTest123"
            role = "assistant"
            content = listOf(
                Text("I'll fetch that information for you."),
                WebFetchServerToolUse {
                    id = "toolu_webfetch_123"
                    input = WebFetch.Input { url = "https://www.anthropic.com" }
                },
                WebFetchToolResult {
                    toolUseId = "toolu_webfetch_123"
                    content = WebFetchToolResult.Result {
                        url = "https://www.anthropic.com"
                        retrievedAt = Instant.parse("2025-10-17T15:22:49.286000+00:00")
                        content = Document {
                            title = "Anthropic"
                            source = Source.Text {
                                data = "Welcome to Anthropic"
                            }
                        }
                    }
                }
            )
            stopReason = StopReason.EndTurn
            stopSequence = null
            usage = Usage {
                inputTokens = 512
                outputTokens = 128
            }
        }

        response.toString() sameAs /* language=json */ """
            {
              "type": "message",
              "model": "claude-sonnet-4-5-20250929",
              "id": "msg_01WebFetchTest123",
              "role": "assistant",
              "content": [
                {
                  "type": "text",
                  "text": "I'll fetch that information for you."
                },
                {
                  "type": "server_tool_use",
                  "id": "toolu_webfetch_123",
                  "name": "web_fetch",
                  "input": {
                    "url": "https://www.anthropic.com"
                  }
                },
                {
                  "type": "web_fetch_tool_result",
                  "tool_use_id": "toolu_webfetch_123",
                  "content": {
                    "type": "web_fetch_result",
                    "url": "https://www.anthropic.com",
                    "retrieved_at": "2025-10-17T15:22:49.286Z",
                    "content": {
                      "type": "document",
                      "source": {
                        "type": "text",
                        "media_type": "text/plain",
                        "data": "Welcome to Anthropic"
                      },
                      "title": "Anthropic"
                    }
                  }
                }
              ],
              "stop_reason": "end_turn",
              "usage": {
                "input_tokens": 512,
                "output_tokens": 128
              }
            }
        """.trimIndent()
    }

}
