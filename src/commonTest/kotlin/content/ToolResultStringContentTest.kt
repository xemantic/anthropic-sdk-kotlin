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

package com.xemantic.ai.anthropic.content

import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.kotlin.test.*
import kotlin.test.Test

class ToolResultStringContentTest {

    @Test
    fun `should deserialize string content of ToolResult and serialize it as array`() {
        // given
        val json = """
            {
              "type": "tool_result",
              "tool_use_id": "toolu_42",
              "content": "It is sunny.",
              "is_error": false
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<ToolResult>()
            have(toolUseId == "toolu_42")
            have(this.content!!.size == 1)
            this.content[0] should {
                be<Text>()
                have(text == "It is sunny.")
            }
        }
        anthropicJson.encodeToString(content) sameAsJson """
            {
              "type": "tool_result",
              "tool_use_id": "toolu_42",
              "content": [
                {
                  "type": "text",
                  "text": "It is sunny."
                }
              ],
              "is_error": false
            }
        """.trimIndent()
    }

    @Test
    fun `should serialize content blocks of ToolResult as array`() {
        // given
        val json = """
            {
              "type": "tool_result",
              "tool_use_id": "toolu_42",
              "content": [
                {
                  "type": "text",
                  "text": "It is sunny."
                }
              ]
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<ToolResult>()
        }
        anthropicJson.encodeToString(content) sameAsJson json
    }

}
