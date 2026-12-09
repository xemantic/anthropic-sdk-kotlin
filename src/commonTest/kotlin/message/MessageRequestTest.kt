/*
 * Copyright 2024-2026 Xemantic contributors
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

import com.xemantic.ai.anthropic.Model
import com.xemantic.ai.anthropic.content.Text
import com.xemantic.ai.anthropic.content.unaryPlus
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.ai.anthropic.output.Effort
import com.xemantic.ai.anthropic.output.OutputConfig
import com.xemantic.ai.anthropic.tool.*
import com.xemantic.json.schema.annotation.Description
import com.xemantic.kotlin.test.sameAsJson
import kotlinx.serialization.SerialName
import kotlin.test.Test

/**
 * Tests the JSON serialization format of created Anthropic API message requests.
 */
class MessageRequestTest {

    @Test
    fun `should create simple MessageRequest with implicit message`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_SONNET_5_5)
            +"Hey Claude!?"
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-sonnet-5-5",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000
            }
        """.trimIndent()
        // Note: max_tokens value will default to the max for a given model
    }

    @Test
    fun `should create simple MessageRequest with Message and Content DSL`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_SONNET_5_5)
            +Message {
                +"Hey Claude!?"
            }
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-sonnet-5-5",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000
            }
        """.trimIndent()
        // Note: max_tokens value will default to the max for a given model
    }

    @Test
    fun `should create simple MessageRequest without DSL`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_SONNET_5_5)
            messages = listOf(
                Message {
                    content = listOf(Text("Hey Claude!?"))
                }
            )
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-sonnet-5-5",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000
            }
        """.trimIndent()
        // Note: max_tokens value will default to the max for a given model
    }

    // now we need some test tool
    @Description("Get the weather for a specific location")
    data class GetWeather(
        @Description("The city and state, e.g. San Francisco, CA")
        val location: String,
        val unit: TemperatureUnit? = null
    )

    @Description("The unit of temperature, either 'celsius' or 'fahrenheit'")
    @Suppress("unused") // it is used by the serializer
    enum class TemperatureUnit {
        @SerialName("celsius")
        CELSIUS,

        @SerialName("fahrenheit")
        FAHRENHEIT
    }

    @Test
    fun `should create MessageRequest with multiple tools`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_SONNET_5_5)
            +Message {
                +"Hey Claude!?"
            }
            tools = listOf(
                // built in tools
                Computer {
                    displayWidthPx = 1024
                    displayHeightPx = 768
                    displayNumber = 1
                },
                TextEditor {},
                Bash {},
                // custom tool
                Tool<GetWeather>("get_weather")
            )
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-sonnet-5-5",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000,
              "tools": [
                {
                  "name": "computer",
                  "type": "computer_20250124",
                  "display_width_px": 1024,
                  "display_height_px": 768,
                  "display_number": 1
                },
                {
                  "name": "str_replace_based_edit_tool",
                  "type": "text_editor_20250728"
                },
                {
                  "name": "bash",
                  "type": "bash_20250124"
                },
                {
                  "name": "get_weather",
                  "description": "Get the weather for a specific location",
                  "input_schema": {
                    "type": "object",
                    "properties": {
                      "location": {
                        "type": "string",
                        "description": "The city and state, e.g. San Francisco, CA"
                      },
                      "unit": {
                        "type": "string",
                        "description": "The unit of temperature, either 'celsius' or 'fahrenheit'",
                        "enum": [
                          "celsius",
                          "fahrenheit"
                        ]
                      }
                    },
                    "required": [
                      "location"
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
    }

    @Test
    fun `should create MessageRequest with explicit ToolChoice`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_SONNET_5_5)
            +Message {
                +"What's the weather in Berlin?"
            }
            tools = listOf(
                Tool<GetWeather>("get_weather")
            )
            toolChoice = ToolChoice.Tool("get_weather") {
                disableParallelToolUse = true
            }
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-sonnet-5-5",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "What's the weather in Berlin?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000,
              "tool_choice": {
                "type": "tool",
                "name": "get_weather",
                "disable_parallel_tool_use": true
              },
              "tools": [
                {
                  "name": "get_weather",
                  "description": "Get the weather for a specific location",
                  "input_schema": {
                    "type": "object",
                    "properties": {
                      "location": {
                        "type": "string",
                        "description": "The city and state, e.g. San Francisco, CA"
                      },
                      "unit": {
                        "type": "string",
                        "description": "The unit of temperature, either 'celsius' or 'fahrenheit'",
                        "enum": [
                          "celsius",
                          "fahrenheit"
                        ]
                      }
                    },
                    "required": [
                      "location"
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
    }

    @Test
    fun `should deserialize MessageRequest - for example a JSON stored on disk`() {
        // given
        val request = """
            {
              "model": "claude-sonnet-4-5-20250929",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 8182,
              "tools": [
                {
                  "name": "computer",
                  "type": "computer_20250124",
                  "display_width_px": 1024,
                  "display_height_px": 768,
                  "display_number": 1
                },
                {
                  "name": "str_replace_based_edit_tool",
                  "type": "text_editor_20250728"
                },
                {
                  "name": "bash",
                  "type": "bash_20241022"
                },
                {
                  "name": "get_weather",
                  "description": "Get the current weather in a given location",
                  "input_schema": {
                    "type": "object",
                    "properties": {
                      "location": {
                        "type": "string",
                        "description": "The city and state, e.g. San Francisco, CA"
                      },
                      "unit": {
                        "type": "string",
                        "description": "The unit of temperature, either 'celsius' or 'fahrenheit'",
                        "enum": [
                          "celsius",
                          "fahrenheit"
                        ]
                      }
                    },
                    "required": [
                      "location"
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        // when
        val messageRequest = anthropicJson.decodeFromString<MessageRequest>(request)

        // then
        messageRequest.toString() sameAsJson request
    }

    @Test
    fun `should set model and maxTokens via model DSL function`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_OPUS_4_6)
            +"Hey Claude!?"
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-opus-4-6",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000
            }
        """.trimIndent()
    }

    @Test
    fun `should override model and maxTokens via model DSL function`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_HAIKU_4_5_20251001)
            model(Model.CLAUDE_OPUS_4_6)
            +"Hey Claude!?"
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-opus-4-6",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000
            }
        """.trimIndent()
    }

    @Test
    fun `should serialize effort as output_config`() {
        // given
        // the DSL form of setting outputConfig, the next test verifies
        // direct property assignment producing the same JSON
        val request = MessageRequest {
            model(Model.CLAUDE_OPUS_4_8)
            outputConfig { effort = Effort.XHIGH }
            +"Hey Claude!?"
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-opus-4-8",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000,
              "output_config": {
                "effort": "xhigh"
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should serialize effort as output_config when assigned as property`() {
        // given
        // the property assignment form of setting outputConfig, expected JSON
        // is identical to the DSL form verified by the previous test
        val request = MessageRequest {
            model(Model.CLAUDE_OPUS_4_8)
            outputConfig = OutputConfig {
                effort = Effort.XHIGH
            }
            +"Hey Claude!?"
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-opus-4-8",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000,
              "output_config": {
                "effort": "xhigh"
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should not serialize output_config when it is not set`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_OPUS_4_8)
            +"Hey Claude!?"
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-opus-4-8",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000
            }
        """.trimIndent()
    }

    @Test
    fun `should create MessageRequest with metadata`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_SONNET_5_5)
            +"Hey Claude!?"
            metadata = Metadata {
                userId = "user-42"
            }
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-sonnet-5-5",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000,
              "metadata": {
                "user_id": "user-42"
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should create MessageRequest with system prompt`() {
        // given
        val request = MessageRequest {
            model(Model.CLAUDE_SONNET_5_5)
            system("You are a helpful assistant")
            +"Hey Claude!?"
        }

        // when
        val json = anthropicJson.encodeToString(request)

        // then
        json sameAsJson """
            {
              "model": "claude-sonnet-5-5",
              "messages": [
                {
                  "role": "user",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hey Claude!?"
                    }
                  ]
                }
              ],
              "max_tokens": 128000,
              "system": [
                {
                  "type": "text",
                  "text": "You are a helpful assistant"
                }
              ]
            }
        """.trimIndent()
    }

}
