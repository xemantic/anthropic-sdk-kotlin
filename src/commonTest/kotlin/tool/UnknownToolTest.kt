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

class UnknownToolTest {

    @Test
    fun `should preserve server tool unknown to the SDK`() {
        // given
        val json = """
            {
              "type": "advisor_20260301",
              "name": "advisor",
              "model": "claude-fable-5-2",
              "defer_loading": false
            }
        """.trimIndent()

        // when
        val tool = anthropicJson.decodeFromString<Tool>(json)

        // then
        tool should {
            be<UnknownTool>()
            have(type == "advisor_20260301")
            have(name == "advisor")
            have(
                additionalProperties == mapOf(
                    "model" to JsonPrimitive("claude-fable-5-2"),
                    "defer_loading" to JsonPrimitive(false)
                )
            )
        }
        anthropicJson.encodeToString(tool) sameAsJson json
    }

}
