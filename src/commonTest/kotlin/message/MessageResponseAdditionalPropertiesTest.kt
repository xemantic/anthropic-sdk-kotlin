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

import com.xemantic.ai.anthropic.Response
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlin.test.Test

class MessageResponseAdditionalPropertiesTest {

    @Test
    fun `should keep additional properties of MessageResponse and its Usage`() {
        // given
        val json = """
            {
              "type": "message",
              "model": "claude-fable-5-2",
              "id": "msg_42",
              "role": "assistant",
              "content": [
                {
                  "type": "text",
                  "text": "Hi"
                }
              ],
              "stop_reason": "end_turn",
              "usage": {
                "input_tokens": 10,
                "output_tokens": 20,
                "output_tokens_details": {
                  "thinking_tokens": 5
                },
                "iterations": [
                  {
                    "type": "message",
                    "input_tokens": 10,
                    "output_tokens": 20
                  }
                ]
              },
              "input_transformations": [],
              "diagnostics": {
                "cache": "hit"
              }
            }
        """.trimIndent()

        // when
        val response = anthropicJson.decodeFromString<Response>(json)

        // then
        response should {
            be<MessageResponse>()
            have(id == "msg_42")
            have(stopReason == StopReason.EndTurn)
            have(additionalProperties!!.keys == setOf("input_transformations", "diagnostics"))
            have(usage.inputTokens == 10)
            have(usage.outputTokens == 20)
            have(usage.additionalProperties!!.keys == setOf("output_tokens_details", "iterations"))
        }
        anthropicJson.encodeToString(response as MessageResponse) sameAsJson json
    }

}
