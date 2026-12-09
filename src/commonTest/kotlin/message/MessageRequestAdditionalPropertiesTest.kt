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

import com.xemantic.ai.anthropic.content.unaryPlus
import com.xemantic.ai.anthropic.Model
import com.xemantic.ai.anthropic.content.Text
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlinx.serialization.json.jsonObject

class MessageRequestAdditionalPropertiesTest {

    @Test
    fun `should keep context_management and betas of MessageRequest`() {
        // given
        val json = """
            {
              "model": "claude-fable-5-2",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hi"
                    }
                  ]
                }
              ],
              "max_tokens": 1024,
              "thinking": {
                "type": "adaptive",
                "display": "updates"
              },
              "context_management": {
                "edits": [
                  {
                    "type": "clear_thinking_20251015",
                    "keep": "all"
                  }
                ]
              },
              "betas": [
                "context-management-2025-06-27"
              ]
            }
        """.trimIndent()

        // when
        val request = anthropicJson.decodeFromString<MessageRequest>(json)

        // then
        request should {
            have(model == "claude-fable-5-2")
            have(maxTokens == 1024)
            have(additionalProperties!!.keys == setOf("context_management", "betas"))
        }
        anthropicJson.encodeToString(request) sameAsJson json
    }

    @Test
    fun `should write additional properties of MessageRequest next to the declared ones`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_SONNET_5_5)
            +"Hi"
            additionalProperties = mapOf("speed" to JsonPrimitive("fast"))
        }

        // when
        val json = anthropicJson.encodeToJsonElement(MessageRequest.serializer(), request).jsonObject

        // then
        assert(json["speed"] == JsonPrimitive("fast"))
        assert("additionalProperties" !in json)
    }

    @Test
    fun `should decode system and message content given as plain strings`() {
        // given
        val json = """
            {
              "model": "claude-fable-5-2",
              "messages": [
                {
                  "role": "user",
                  "content": "Hi"
                }
              ],
              "max_tokens": 1024,
              "system": "Answer briefly."
            }
        """.trimIndent()

        // when
        val request = anthropicJson.decodeFromString<MessageRequest>(json)

        // then
        request should {
            have(system == listOf(Text("Answer briefly.")))
            have(messages.size == 1)
            have(messages[0].role == "user")
            have(messages[0].content == listOf(Text("Hi")))
        }
        anthropicJson.encodeToString(request) sameAsJson """
            {
              "model": "claude-fable-5-2",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hi"
                    }
                  ]
                }
              ],
              "max_tokens": 1024,
              "system": [
                {
                  "type": "text",
                  "text": "Answer briefly."
                }
              ]
            }
        """.trimIndent()
    }

    @Test
    fun `should add messages of each role with convenience functions`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_SONNET_5_5)
            user("What is the capital of France?")
            assistant("Paris.")
            systemMessage("Answer in full sentences from now on.")
            user {
                +"And of Germany?"
            }
        }

        // when
        val messages = request.messages

        // then
        assert(messages.map { it.role } == listOf("user", "assistant", "system", "user"))
        assert(messages[0] == Message { +"What is the capital of France?" })
        assert(messages[1] == Message.Assistant { +"Paris." })
        assert(messages[2] == Message.System { +"Answer in full sentences from now on." })
        assert(messages[3] == Message { +"And of Germany?" })
    }

}
