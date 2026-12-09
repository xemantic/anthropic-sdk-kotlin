/*
 * Copyright 2025-2026 Xemantic contributors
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

package com.xemantic.ai.anthropic.thinking

import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlin.test.Test

class ThinkingConfigSerializationTest {

    private fun ThinkingConfig.encodeToString() =
        anthropicJson.encodeToString<ThinkingConfig>(this)

    @Test
    fun `should serialize ThinkingConfig Enabled`() {
        ThinkingConfig.Enabled {
            budgetTokens = 10000
        }.encodeToString() sameAsJson  """
            {
              "type": "enabled",
              "budget_tokens": 10000
            }
        """.trimIndent()
    }

    @Test
    fun `should serialize ThinkingConfig Disabled`() {
        ThinkingConfig.Disabled.encodeToString() sameAsJson  """
            {
              "type": "disabled"
            }
        """.trimIndent()
    }

    @Test
    fun `should deserialize ThinkingConfig Enabled`() {
        anthropicJson.decodeFromString<ThinkingConfig>(
            """
            {
              "type": "enabled",
              "budget_tokens": 16000
            }
            """.trimIndent()
        ) should {
            be<ThinkingConfig.Enabled>()
            have(budgetTokens == 16000)
        }
    }

    @Test
    fun `should deserialize ThinkingConfig Disabled`() {
        anthropicJson.decodeFromString<ThinkingConfig>(
            """
            {
              "type": "disabled"
            }
            """.trimIndent()
        ) should {
            be<ThinkingConfig.Disabled>()
        }
    }

    @Test
    fun `should serialize ThinkingConfig Enabled with display summarized`() {
        ThinkingConfig.Enabled {
            budgetTokens = 10000
            display = ThinkingConfig.Display.Summarized
        }.encodeToString() sameAsJson  """
            {
              "type": "enabled",
              "budget_tokens": 10000,
              "display": "summarized"
            }
        """.trimIndent()
    }

    @Test
    fun `should serialize ThinkingConfig Enabled with display omitted`() {
        ThinkingConfig.Enabled {
            budgetTokens = 10000
            display = ThinkingConfig.Display.Omitted
        }.encodeToString() sameAsJson  """
            {
              "type": "enabled",
              "budget_tokens": 10000,
              "display": "omitted"
            }
        """.trimIndent()
    }

    @Test
    fun `should deserialize ThinkingConfig Enabled with display`() {
        anthropicJson.decodeFromString<ThinkingConfig>(
            """
            {
              "type": "enabled",
              "budget_tokens": 16000,
              "display": "omitted"
            }
            """.trimIndent()
        ) should {
            be<ThinkingConfig.Enabled>()
            have(budgetTokens == 16000)
            have(display == ThinkingConfig.Display.Omitted)
        }
    }

    @Test
    fun `should serialize ThinkingConfig Adaptive`() {
        ThinkingConfig.Adaptive().encodeToString() sameAsJson  """
            {
              "type": "adaptive"
            }
        """.trimIndent()
    }

    @Test
    fun `should serialize ThinkingConfig Adaptive with display summarized`() {
        ThinkingConfig.Adaptive {
            display = ThinkingConfig.Display.Summarized
        }.encodeToString() sameAsJson  """
            {
              "type": "adaptive",
              "display": "summarized"
            }
        """.trimIndent()
    }

    @Test
    fun `should serialize ThinkingConfig Adaptive with display omitted`() {
        ThinkingConfig.Adaptive {
            display = ThinkingConfig.Display.Omitted
        }.encodeToString() sameAsJson  """
            {
              "type": "adaptive",
              "display": "omitted"
            }
        """.trimIndent()
    }

    @Test
    fun `should deserialize ThinkingConfig Adaptive`() {
        anthropicJson.decodeFromString<ThinkingConfig>(
            """
            {
              "type": "adaptive",
              "display": "omitted"
            }
            """.trimIndent()
        ) should {
            be<ThinkingConfig.Adaptive>()
            have(display == ThinkingConfig.Display.Omitted)
        }
    }

    @Test
    fun `should deserialize ThinkingConfig Adaptive without display`() {
        anthropicJson.decodeFromString<ThinkingConfig>(
            """
            {
              "type": "adaptive"
            }
            """.trimIndent()
        ) should {
            be<ThinkingConfig.Adaptive>()
            have(display == null)
        }
    }

}
