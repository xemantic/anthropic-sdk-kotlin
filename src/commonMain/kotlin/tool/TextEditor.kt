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
 * The text editor tool.
 *
 * @property type the versioned type of the tool.
 * @property additionalProperties the JSON properties not declared by this class.
 */
@Serializable(with = TextEditorSerializer::class)
@KeepGeneratedSerializer
@DataApi
class TextEditor(
    override val name: String = "str_replace_based_edit_tool",
    override val type: String = "text_editor_20250728",
    @SerialName("max_characters")
    val maxCharacters: Int? = null,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    val additionalProperties: Map<String, JsonElement?>? = null
) : BuiltInTool<TextEditor.Input>() {

    @Suppress("unused")
    enum class Command {
        @SerialName("view")
        VIEW,
        @SerialName("create")
        CREATE,
        @SerialName("str_replace")
        STR_REPLACE,
        @SerialName("insert")
        INSERT
    }

    @Serializable
    @DataApi
    class Input(
        val command: Command,
        @SerialName("file_text")
        val fileText: String? = null,
        @SerialName("insert_line")
        val insertLine: Int? = null,
        @SerialName("new_str")
        val newStr: String? = null,
        @SerialName("old_str")
        val oldStr: String? = null,
        @SerialName("path")
        val path: String,
        @SerialName("view_range")
        val viewRange: List<Int>? = null
    )

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

    companion object

}

/**
 * Keeps the JSON properties not declared by the [TextEditor]
 * in its [TextEditor.additionalProperties].
 */
object TextEditorSerializer : AdditionalPropertiesSerializer<TextEditor>(
    TextEditor.generatedSerializer()
)
