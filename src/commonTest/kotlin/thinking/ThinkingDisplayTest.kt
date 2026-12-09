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

package com.xemantic.ai.anthropic.thinking

import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlin.test.Test

class ThinkingDisplayTest {

    @Test
    fun `should deserialize ThinkingConfig Adaptive with display updates`() {
        // given
        val json = """
            {
              "type": "adaptive",
              "display": "updates"
            }
        """.trimIndent()

        // when
        val config = anthropicJson.decodeFromString<ThinkingConfig>(json)

        // then
        config should {
            be<ThinkingConfig.Adaptive>()
            have(display == ThinkingConfig.Display.Updates)
        }
        anthropicJson.encodeToString(config) sameAsJson json
    }

    @Test
    fun `should preserve unknown display of ThinkingConfig`() {
        // given
        val json = """
            {
              "type": "adaptive",
              "display": "future_display"
            }
        """.trimIndent()

        // when
        val config = anthropicJson.decodeFromString<ThinkingConfig>(json)

        // then
        config should {
            be<ThinkingConfig.Adaptive>()
            have(display == ThinkingConfig.Display.Unknown("future_display"))
        }
        anthropicJson.encodeToString(config) sameAsJson json
    }

}
