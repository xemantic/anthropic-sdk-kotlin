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

package com.xemantic.ai.anthropic.content

import com.xemantic.ai.anthropic.cache.CacheControl
import com.xemantic.ai.anthropic.json.StringToTextSerializer
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.ai.anthropic.tool.Tool
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.serializer

@Serializable(with = ToolUseSerializer::class)
@KeepGeneratedSerializer
@SerialName("tool_use")
@DataApi
class ToolUse(
    val id: String,
    val name: String,
    val input: JsonObject,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : Content() {

    inline fun <reified T> decodeInput(
        json: Json = anthropicJson
    ): T = json.decodeFromJsonElement(
        deserializer = json.serializersModule.serializer<T>(),
        element = input
    )

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

@Serializable
@SerialName("server_tool_use")
abstract class ServerToolUse<Input> : Content() {

    abstract val id: String
    abstract val name: String
    abstract val input: Input

}

/**
 * The result of using a tool.
 *
 * @property content the content of the result. The API accepts it also as
 *   a plain string, which is decoded as a single [Text], and always
 *   encoded as an array of content blocks.
 */
@Serializable(with = ToolResultSerializer::class)
@KeepGeneratedSerializer
@SerialName("tool_result")
@DataApi
class ToolResult(
    @SerialName("tool_use_id")
    val toolUseId: String,
    val content: List<Content>? = null,
    @SerialName("is_error")
    val isError: Boolean? = null,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : Content() {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

/**
 * Marks the tool result as an error described by the [message].
 */
fun ToolResultBuilder.error(message: String) {
    content = content.orEmpty() + Text(message)
    isError = true
}

/**
 * Keeps the JSON properties not declared by the [ToolUse]
 * in its [ToolUse.additionalProperties].
 */
object ToolUseSerializer : AdditionalPropertiesSerializer<ToolUse>(
    ToolUse.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [ToolResult]
 * in its [ToolResult.additionalProperties], and decodes the `content`
 * given as a plain string as a single [Text].
 */
object ToolResultSerializer : AdditionalPropertiesSerializer<ToolResult>(
    StringToTextSerializer(ToolResult.generatedSerializer(), property = "content")
)

/**
 * Adds a tool to the conversation, in
 * a [com.xemantic.ai.anthropic.message.Message.System], without
 * altering the tools of the request.
 *
 * @property tool the definition of the tool being added.
 */
@Serializable(with = ToolAdditionSerializer::class)
@KeepGeneratedSerializer
@SerialName("tool_addition")
@DataApi
class ToolAddition(
    val tool: ToolDefinition,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : Content() {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

/**
 * The definition of a tool added with a [ToolAddition].
 *
 * @property type the type of the definition.
 * @property definition the tool.
 * @property additionalProperties the JSON properties not declared by this class.
 */
@Serializable(with = ToolDefinitionSerializer::class)
@KeepGeneratedSerializer
@DataApi
class ToolDefinition(
    val type: String = "tool_definition",
    val definition: Tool,
    val additionalProperties: Map<String, JsonElement?>? = null
)

/**
 * Creates the [ToolAddition] of the [tool].
 *
 * @param tool the tool to add.
 * @param block the optional configuration of the remaining properties.
 */
fun ToolAddition(
    tool: Tool,
    block: ToolAdditionBuilder.() -> Unit = {}
): ToolAddition = ToolAddition {
    this.tool = ToolDefinition(definition = tool)
    block()
}

/**
 * A reference to a tool, e.g. the one found by a tool search, and
 * returned in the content of a [ToolResult].
 *
 * @property toolName the name of the referenced tool.
 */
@Serializable(with = ToolReferenceSerializer::class)
@KeepGeneratedSerializer
@SerialName("tool_reference")
@DataApi
class ToolReference(
    @SerialName("tool_name")
    val toolName: String,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : Content() {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

/**
 * Keeps the JSON properties not declared by the [ToolAddition]
 * in its [ToolAddition.additionalProperties].
 */
object ToolAdditionSerializer : AdditionalPropertiesSerializer<ToolAddition>(
    ToolAddition.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [ToolDefinition]
 * in its [ToolDefinition.additionalProperties].
 */
object ToolDefinitionSerializer : AdditionalPropertiesSerializer<ToolDefinition>(
    ToolDefinition.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [ToolReference]
 * in its [ToolReference.additionalProperties].
 */
object ToolReferenceSerializer : AdditionalPropertiesSerializer<ToolReference>(
    ToolReference.generatedSerializer()
)
