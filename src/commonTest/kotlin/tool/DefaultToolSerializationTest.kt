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

package com.xemantic.ai.anthropic.tool

import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test

class DefaultToolSerializationTest {

    @Test
    fun `should keep strict and eager_input_streaming and defer_loading of a tool`() {
        // given
        val json = """
            {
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
              },
              "strict": true,
              "eager_input_streaming": true,
              "defer_loading": true
            }
        """.trimIndent()

        // when
        val tool = anthropicJson.decodeFromString<Tool>(json)

        // then
        tool should {
            be<DefaultTool>()
            have(name == "get_weather")
            have(strict == true)
            have(eagerInputStreaming == true)
            have(deferLoading == true)
            have(additionalProperties == null)
        }
        anthropicJson.encodeToString(tool) sameAsJson json
    }

    @Test
    fun `should keep additional properties of a tool`() {
        // given
        val json = """
            {
              "name": "get_weather",
              "type": "custom",
              "future_property": true
            }
        """.trimIndent()

        // when
        val tool = anthropicJson.decodeFromString<Tool>(json)

        // then
        tool should {
            be<DefaultTool>()
            have(name == "get_weather")
            have(
                additionalProperties == mapOf(
                    "type" to JsonPrimitive("custom"),
                    "future_property" to JsonPrimitive(true)
                )
            )
        }
        anthropicJson.encodeToString(tool) sameAsJson json
    }

}
