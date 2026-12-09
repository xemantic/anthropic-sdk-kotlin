/*
 * Copyright 2024-2025 Kazimierz Pogoda / Xemantic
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
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * The bash tool.
 *
 * @property type the versioned type of the tool.
 * @property additionalProperties the JSON properties not declared by this class.
 */
@Serializable(with = BashSerializer::class)
@KeepGeneratedSerializer
@DataApi
class Bash(
    override val name: String = "bash",
    override val type: String = "bash_20250124",
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    val additionalProperties: Map<String, JsonElement?>? = null
) : BuiltInTool<Bash.Input>() {

    /**
     * The `bash` tool input.
     *
     * @property command The bash command to run. Required unless the tool is being restarted.
     * @property restart Specifying true will restart this tool. Otherwise, leave this unspecified.
     */
    @Serializable
    @DataApi
    class Input(
        val command: String? = null,
        val restart: Boolean? = null
    )

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

    companion object

}

/**
 * Keeps the JSON properties not declared by the [Bash]
 * in its [Bash.additionalProperties].
 */
object BashSerializer : AdditionalPropertiesSerializer<Bash>(
    Bash.generatedSerializer()
)
