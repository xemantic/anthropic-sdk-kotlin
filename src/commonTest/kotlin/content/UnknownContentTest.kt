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
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test

class UnknownContentTest {

    @Test
    fun `should preserve content of unknown type`() {
        // given
        val json = """
            {
              "type": "future_block",
              "cache_control": {
                "type": "ephemeral"
              },
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<UnknownContent>()
            have(type == "future_block")
            have(cacheControl is CacheControl.Ephemeral)
            have(additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        }
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should preserve the use of unknown server tool`() {
        // given
        val json = """
            {
              "type": "server_tool_use",
              "id": "srvtoolu_42",
              "name": "advisor",
              "input": {}
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<UnknownContent>()
            have(type == "server_tool_use")
            have(additionalProperties!!["name"] == JsonPrimitive("advisor"))
        }
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should alter cache control of unknown content`() {
        // given
        val content = UnknownContent {
            type = "future_block"
        }

        // when
        val altered = content.alterCacheControl(CacheControl.Ephemeral())

        // then
        altered should {
            be<UnknownContent>()
            have(type == "future_block")
            have(cacheControl is CacheControl.Ephemeral)
        }
    }

}
