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

import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.sameAsJson
import kotlin.test.Test

/**
 * Tests the JSON serialization and deserialization of [Metadata].
 */
class MetadataTest {

    @Test
    fun `should serialize Metadata`() {
        // given
        val metadata = Metadata {
            userId = "user-42"
        }

        // when
        val json = anthropicJson.encodeToString(metadata)

        // then
        json sameAsJson """
            {
              "user_id": "user-42"
            }
        """.trimIndent()
    }

    @Test
    fun `should serialize Metadata without user id as empty object`() {
        // given
        val metadata = Metadata {}

        // when
        val json = anthropicJson.encodeToString(metadata)

        // then
        json sameAsJson "{}"
    }

    @Test
    fun `should deserialize Metadata`() {
        // given
        val json = """
            {
              "user_id": "user-42"
            }
        """.trimIndent()

        // when
        val metadata = anthropicJson.decodeFromString<Metadata>(json)

        // then
        assert(metadata == Metadata { userId = "user-42" })
    }

    @Test
    fun `should deserialize Metadata without user id`() {
        // given
        val json = "{}"

        // when
        val metadata = anthropicJson.decodeFromString<Metadata>(json)

        // then
        assert(metadata.userId == null)
    }

    @Test
    fun `should deserialize Metadata with null user id`() {
        // given
        val json = """
            {
              "user_id": null
            }
        """.trimIndent()

        // when
        val metadata = anthropicJson.decodeFromString<Metadata>(json)

        // then
        assert(metadata.userId == null)
    }

}
