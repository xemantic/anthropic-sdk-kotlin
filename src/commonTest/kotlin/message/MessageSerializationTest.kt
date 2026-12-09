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

package com.xemantic.ai.anthropic.message

import com.xemantic.ai.anthropic.content.Text
import com.xemantic.ai.anthropic.content.ToolResult
import com.xemantic.ai.anthropic.content.unaryPlus
import com.xemantic.ai.anthropic.output.Effort
import com.xemantic.ai.anthropic.output.OutputConfig
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test

class MessageSerializationTest {

    @Test
    fun `should deserialize Message of system role`() {
        // given
        val json = """
            {
              "role": "system",
              "content": [
                {
                  "type": "text",
                  "text": "Answer briefly."
                }
              ]
            }
        """.trimIndent()

        // when
        val message = anthropicJson.decodeFromString<Message>(json)

        // then
        message should {
            be<Message.System>()
            have(role == "system")
            have(content.size == 1)
            content[0] should {
                be<Text>()
                have(text == "Answer briefly.")
            }
        }
        anthropicJson.encodeToString(message) sameAsJson json
    }

    @Test
    fun `should preserve unknown role of Message`() {
        // given
        val json = """
            {
              "role": "future_role",
              "content": []
            }
        """.trimIndent()

        // when
        val message = anthropicJson.decodeFromString<Message>(json)

        // then
        message should {
            be<Message.Unknown>()
            have(role == "future_role")
        }
        anthropicJson.encodeToString(message) sameAsJson json
    }

    @Test
    fun `should keep output_config of Message`() {
        // given
        val json = """
            {
              "role": "system",
              "content": [],
              "output_config": {
                "effort": "medium"
              }
            }
        """.trimIndent()

        // when
        val message = anthropicJson.decodeFromString<Message>(json)

        // then
        message should {
            be<Message.System>()
            have(role == "system")
            have(content.isEmpty())
            have(outputConfig == OutputConfig { effort = Effort.MEDIUM })
        }
        anthropicJson.encodeToString(message) sameAsJson json
    }

    @Test
    fun `should keep additional properties of Message`() {
        // given
        val json = """
            {
              "role": "system",
              "content": [
                {
                  "type": "text",
                  "text": "A reminder for this turn."
                }
              ],
              "clear_at": "next_user_message"
            }
        """.trimIndent()

        // when
        val message = anthropicJson.decodeFromString<Message>(json)

        // then
        assert(message.additionalProperties == mapOf("clear_at" to JsonPrimitive("next_user_message")))
        anthropicJson.encodeToString(message) sameAsJson json
    }

    @Test
    fun `should retain output config and additional properties in a copy of Message`() {
        // given
        val message = Message.System {
            outputConfig = OutputConfig { effort = Effort.LOW }
            additionalProperties = mapOf("foo" to JsonPrimitive("bar"))
        }

        // when
        val copy = message.copy {
            +"Answer briefly."
        }

        // then
        copy should {
            have(role == "system")
            have(content.size == 1)
            have(outputConfig == OutputConfig { effort = Effort.LOW })
            have(additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        }
    }

    @Test
    fun `should serialize each kind of Message with its role`() {
        // given
        val messages = listOf(
            Message { +"Hi" },
            Message.Assistant { +"Hello" },
            Message.System { +"Answer briefly." },
            Message.Unknown {
                role = "future_role"
                +"foo"
            }
        )

        // when
        val json = anthropicJson.encodeToString(messages)

        // then
        json sameAsJson """
            [
              {
                "role": "user",
                "content": [
                  {
                    "type": "text",
                    "text": "Hi"
                  }
                ]
              },
              {
                "role": "assistant",
                "content": [
                  {
                    "type": "text",
                    "text": "Hello"
                  }
                ]
              },
              {
                "role": "system",
                "content": [
                  {
                    "type": "text",
                    "text": "Answer briefly."
                  }
                ]
              },
              {
                "role": "future_role",
                "content": [
                  {
                    "type": "text",
                    "text": "foo"
                  }
                ]
              }
            ]
        """.trimIndent()
        assert(anthropicJson.decodeFromString<List<Message>>(json) == messages)
    }

    @Test
    fun `should not mix up the content of Message with the content of ToolResult nested in it`() {
        // given
        val message = Message {
            +ToolResult {
                toolUseId = "toolu_42"
                +"It is sunny."
            }
            +"What about tomorrow?"
        }

        // when
        val content = message.content

        // then
        assert(content.size == 2)
        content[0] should {
            be<ToolResult>()
            have(this.content == listOf(Text("It is sunny.")))
        }
        assert(content[1] == Text("What about tomorrow?"))
    }

}
