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
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test

class ToolReferenceTest {

    @Test
    fun `should deserialize ToolReference in the content of ToolResult`() {
        // given
        val json = """
            {
              "type": "tool_result",
              "tool_use_id": "toolu_42",
              "content": [
                {
                  "type": "tool_reference",
                  "tool_name": "WebFetch"
                }
              ]
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<ToolResult>()
            have(this.content!!.size == 1)
            this.content[0] should {
                be<ToolReference>()
                have(toolName == "WebFetch")
            }
        }
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should keep additional properties of ToolReference`() {
        // given
        val json = """
            {
              "type": "tool_reference",
              "tool_name": "WebFetch",
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<ToolReference>()
        }
        assert(content.additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        anthropicJson.encodeToString(content) sameAsJson json
    }

}
