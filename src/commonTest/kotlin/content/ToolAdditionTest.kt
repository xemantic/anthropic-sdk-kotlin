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

import com.xemantic.ai.anthropic.cache.CacheControl
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.ai.anthropic.tool.DefaultTool
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test

class ToolAdditionTest {

    @Test
    fun `should deserialize ToolAddition`() {
        // given
        val json = """
            {
              "type": "tool_addition",
              "tool": {
                "type": "tool_definition",
                "definition": {
                  "name": "get_weather",
                  "description": "Gets the weather.",
                  "input_schema": {
                    "type": "object",
                    "properties": {
                      "city": {
                        "type": "string"
                      }
                    },
                    "required": [
                      "city"
                    ]
                  }
                }
              },
              "cache_control": {
                "type": "ephemeral"
              }
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<ToolAddition>()
            have(tool.type == "tool_definition")
            tool.definition should {
                be<DefaultTool>()
                have(name == "get_weather")
                have(description == "Gets the weather.")
            }
            have(cacheControl is CacheControl.Ephemeral)
        }
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should create ToolAddition of a tool`() {
        // given
        val tool = DefaultTool {
            name = "get_weather"
        }

        // when
        val addition = ToolAddition(tool)

        // then
        anthropicJson.encodeToString<Content>(addition) sameAsJson """
            {
              "type": "tool_addition",
              "tool": {
                "type": "tool_definition",
                "definition": {
                  "name": "get_weather"
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should keep additional properties of ToolAddition`() {
        // given
        val json = """
            {
              "type": "tool_addition",
              "tool": {
                "type": "tool_definition",
                "definition": {
                  "name": "get_weather"
                },
                "bar": "baz"
              },
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<ToolAddition>()
            have(additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
            have(tool.additionalProperties == mapOf("bar" to JsonPrimitive("baz")))
        }
        anthropicJson.encodeToString(content) sameAsJson json
    }

}
