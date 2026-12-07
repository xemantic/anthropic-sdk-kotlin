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
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test

/**
 * Tests that every [Content] type keeps the JSON properties it does not declare,
 * and writes them back.
 */
class ContentAdditionalPropertiesTest {

    @Test
    fun `should keep additional properties of Image`() {
        // given
        val json = """
            {
              "type": "image",
              "source": {
                "type": "url",
                "url": "https://example.com/image.png"
              },
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<Image>()
        }
        assert(content.additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should keep additional properties of Document`() {
        // given
        val json = """
            {
              "type": "document",
              "source": {
                "type": "url",
                "url": "https://example.com/document.pdf"
              },
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<Document>()
        }
        assert(content.additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should keep additional properties of ToolUse`() {
        // given
        val json = """
            {
              "type": "tool_use",
              "id": "toolu_42",
              "name": "calculator",
              "input": {},
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<ToolUse>()
        }
        assert(content.additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should keep additional properties of ToolResult`() {
        // given
        val json = """
            {
              "type": "tool_result",
              "tool_use_id": "toolu_42",
              "is_error": false,
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<ToolResult>()
        }
        assert(content.additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should keep additional properties of ThinkingBlock`() {
        // given
        val json = """
            {
              "type": "thinking",
              "thinking": "Let me think",
              "signature": "sig",
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<ThinkingBlock>()
        }
        assert(content.additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should keep additional properties of RedactedThinkingBlock`() {
        // given
        val json = """
            {
              "type": "redacted_thinking",
              "data": "abc",
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<RedactedThinkingBlock>()
        }
        assert(content.additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should keep additional properties of WebSearchServerToolUse`() {
        // given
        val json = """
            {
              "type": "server_tool_use",
              "id": "srvtoolu_42",
              "name": "web_search",
              "input": {
                "query": "kotlin"
              },
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<WebSearchServerToolUse>()
        }
        assert(content.additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should keep additional properties of WebFetchServerToolUse`() {
        // given
        val json = """
            {
              "type": "server_tool_use",
              "id": "srvtoolu_42",
              "name": "web_fetch",
              "input": {
                "url": "https://example.com"
              },
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<WebFetchServerToolUse>()
        }
        assert(content.additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should keep additional properties of WebSearchToolResult`() {
        // given
        val json = """
            {
              "type": "web_search_tool_result",
              "tool_use_id": "srvtoolu_42",
              "content": [],
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<WebSearchToolResult>()
        }
        assert(content.additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        anthropicJson.encodeToString(content) sameAsJson json
    }

    @Test
    fun `should keep additional properties of WebFetchToolResult`() {
        // given
        val json = """
            {
              "type": "web_fetch_tool_result",
              "tool_use_id": "srvtoolu_42",
              "content": {
                "type": "web_fetch_tool_result_error",
                "error_code": "unavailable"
              },
              "foo": "bar"
            }
        """.trimIndent()

        // when
        val content = anthropicJson.decodeFromString<Content>(json)

        // then
        content should {
            be<WebFetchToolResult>()
        }
        assert(content.additionalProperties == mapOf("foo" to JsonPrimitive("bar")))
        anthropicJson.encodeToString(content) sameAsJson json
    }

}
