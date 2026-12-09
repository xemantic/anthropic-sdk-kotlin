/*
 * Copyright 2025 Kazimierz Pogoda / Xemantic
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

import com.xemantic.ai.anthropic.cache.CacheControl
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.json.schema.annotation.Description
import com.xemantic.json.schema.annotation.MaxLength
import com.xemantic.json.schema.llm.ToolSchemaProfile
import com.xemantic.json.schema.llm.adaptedTo
import com.xemantic.json.schema.llm.toolDefinitionOf
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlin.test.Test
import kotlin.test.assertFailsWith

/**
 * This test is verifying various ways of defining tools and using them
 * with the [com.xemantic.ai.anthropic.Anthropic] client.
 */
class ToolDefinitionsTest {

    @Serializable
    class Foo(val bar: String)

    @Test
    fun `should define tool`() = runTest {
        val tool = Tool<Foo>()
        tool should {
            have(name.endsWith("Foo"))
            have(description == null)
            have(cacheControl == null)
        }
    }

    @Test
    fun `should define tool with custom name`() = runTest {
        val tool = Tool<Foo>("bar")
        tool should {
            have(name.endsWith("bar"))
            have(description == null)
            have(cacheControl == null)
        }
    }

    @Test
    fun `should define 2 tools of the same type with different names`() = runTest {
        val tool1 = Tool<Foo>(name = "tool1")
        val tool2 = Tool<Foo>("tool2")
        tool1 should {
            have(name == "tool1")
        }
        tool2 should {
            have(name == "tool2")
        }
    }

    /**
     * Let's start with defining a test tool used later in the tests.
     */
    // given
    @SerialName("message_repeater")
    @Description("A test tool receiving a message and outputting it back")
    class MessageRepeater(
        @Description("the message")
        val message: String
    )

    @Test
    fun `should create a tool instance from the test tool annotated with description`() {
        // when
        val tool = Tool<MessageRepeater>()

        tool should {
            have(name == "message_repeater")
            have(description == "A test tool receiving a message and outputting it back")
            have(cacheControl == null)
            inputSchema.toString() sameAsJson """
                {
                  "type": "object",
                  "properties": {
                    "message": {
                      "type": "string",
                      "description": "the message"
                    }
                  },
                  "required": [
                    "message"
                  ]
                }
           """.trimIndent()
        }
    }

    @Test
    fun `should create a tool instance from the test tool with given CacheControl`() {
        // when
        val tool = Tool<MessageRepeater> {
            cacheControl = CacheControl.Ephemeral()
        }

        tool should {
            have(name == "message_repeater")
            have(description == "A test tool receiving a message and outputting it back")
            cacheControl should {
                be<CacheControl.Ephemeral>()
            }
            inputSchema.toString() sameAsJson """
                {
                  "type": "object",
                  "properties": {
                    "message": {
                      "type": "string",
                      "description": "the message"
                    }
                  },
                  "required": [
                    "message"
                  ]
                }
            """.trimIndent()
        }
    }

    @Serializable
    @SerialName("search_flights")
    @Description("Searches for flights")
    class SearchFlights(
        @MaxLength(3)
        val destination: String,
        val maxPrice: Int? = null
    )

    @Test
    fun `should create a strict tool from a tool definition adapted to Claude strict profile`() {
        // given
        val definition = toolSchemaGenerator
            .toolDefinitionOf<SearchFlights>()
            .adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)

        // when
        val tool = Tool(definition)

        // then
        tool should {
            have(name == "search_flights")
            have(description == "Searches for flights")
            have(strict == true)
        }
        anthropicJson.encodeToString<Tool>(tool) sameAsJson """
            {
              "name": "search_flights",
              "description": "Searches for flights",
              "input_schema": {
                "type": "object",
                "properties": {
                  "destination": {
                    "type": "string",
                    "description": "maximum length: 3"
                  },
                  "maxPrice": {
                    "type": "integer"
                  }
                },
                "additionalProperties": false,
                "required": [
                  "destination"
                ]
              },
              "strict": true
            }
        """.trimIndent()
    }

    class NonSerializableTool

    @Test
    fun `should fail to create a Tool with non-Serializable tool input`() {
        assertFailsWith<SerializationException> {
            Tool<NonSerializableTool>()
        }
    }

    @Test
    fun `should create tool with kotlin Pair as input`() {
        Tool<Pair<Int, Int>>() should {
            have(name == "kotlin_Pair")
            have(description == null)
            inputSchema.toString() sameAsJson """
                {
                  "type": "object",
                  "properties": {
                    "first": {
                      "type": "integer"
                    },
                    "second": {
                      "type": "integer"
                    }
                  },
                  "required": [
                    "first",
                    "second"
                  ]
                }
            """.trimIndent()
        }
    }

}
