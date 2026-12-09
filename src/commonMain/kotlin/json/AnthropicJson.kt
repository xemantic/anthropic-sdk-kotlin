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

package com.xemantic.ai.anthropic.json

import com.xemantic.ai.anthropic.Response
import com.xemantic.ai.anthropic.batch.MessageBatchResponse
import com.xemantic.ai.anthropic.cache.CacheControl
import com.xemantic.ai.anthropic.cache.CacheControlUnknownSerializer
import com.xemantic.ai.anthropic.citation.Citation
import com.xemantic.ai.anthropic.content.*
import com.xemantic.ai.anthropic.error.ErrorResponse
import com.xemantic.ai.anthropic.location.UserLocation
import com.xemantic.ai.anthropic.location.UserLocationUnknownSerializer
import com.xemantic.ai.anthropic.message.MessageResponse
import com.xemantic.ai.anthropic.tool.*
import kotlinx.serialization.*
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.*
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.SerializersModuleBuilder
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

// Note: surprisingly the order is important. This definition needs to go first.
@Suppress("UNUSED_ANONYMOUS_PARAMETER")
private val anthropicSerializersModule = SerializersModule {
    polymorphicDefaultDeserializer(Response::class) { ResponseSerializer }

    // Use ContentSerializer as the ONLY serializer/deserializer for Content
    // We handle all Content subclasses manually in ContentSerializer
    polymorphicDefaultSerializer(Content::class) { ContentSerializer }
    polymorphicDefaultDeserializer(Content::class) { ContentSerializer }

    polymorphic(CacheControl::class) {
        subclass(CacheControl.Ephemeral::class)
    }
    unknownSubtype<CacheControl, CacheControl.Unknown>(CacheControlUnknownSerializer) { it.type }

    polymorphic(Source::class) {
        subclass(Source.Base64::class)
        subclass(Source.Url::class)
        subclass(Source.Text::class)
    }
    unknownSubtype<Source, Source.Unknown>(SourceUnknownSerializer) { it.type }

    polymorphic(Citation::class) {
        subclass(Citation.CharLocation::class)
        subclass(Citation.PageLocation::class)
        subclass(Citation.ContentBlockLocation::class)
        subclass(Citation.WebSearchResultLocation::class)
    }

    polymorphic(UserLocation::class) {
        subclass(UserLocation.Approximate::class)
    }
    unknownSubtype<UserLocation, UserLocation.Unknown>(UserLocationUnknownSerializer) { it.type }
}

/**
 * A JSON format suitable for communication with Anthropic API.
 */
val anthropicJson: Json = Json {
    serializersModule = anthropicSerializersModule
    allowSpecialFloatingPointValues = true
    explicitNulls = false
    encodeDefaults = true
    ignoreUnknownKeys = true
}

@OptIn(ExperimentalSerializationApi::class)
val prettyAnthropicJson: Json = Json(from = anthropicJson) {
    prettyPrint = true
    prettyPrintIndent = "  "
}

inline fun <reified T> T.toPrettyJson(): String = prettyAnthropicJson.encodeToString<T>(this)

private object ResponseSerializer : JsonContentPolymorphicSerializer<Response>(
    baseClass = Response::class
) {

    override fun selectDeserializer(
        element: JsonElement
    ) = when (
        val type = element.stringProperty("type")
    ) {
        "error" -> ErrorResponse.serializer()
        "message" -> MessageResponse.serializer()
        "message_batch" -> MessageBatchResponse.serializer()
        else -> throw SerializationException(
            "Unsupported Response type: $type, full response: $element"
        )
    }

}

private class ServerToolUseWrapperSerializer<T : ServerToolUse<*>>(
    private val actualSerializer: KSerializer<T>
) : KSerializer<T> {

    override val descriptor: SerialDescriptor = actualSerializer.descriptor

    override fun serialize(encoder: Encoder, value: T) {
        // Serialize using a JsonTransformingSerializer approach
        require(encoder is JsonEncoder) {
            "ServerToolUse can only be serialized with Json format"
        }

        // Create a new encoder without the polymorphic context
        val json = encoder.json

        // Serialize the object using the actual serializer (without polymorphic wrapper)
        val element = json.encodeToJsonElement(actualSerializer, value)

        // Transform: ensure type is "server_tool_use"
        val transformed = buildJsonObject {
            put("type", JsonPrimitive("server_tool_use"))
            element.jsonObject.forEach { [key, jsonValue] ->
                if (key != "type") {
                    put(key, jsonValue)
                }
            }
        }

        // Write the transformed element directly using JsonEncoder method
        // This should bypass the polymorphic wrapper
        encoder.encodeJsonElement(transformed)
    }

    override fun deserialize(decoder: Decoder): T {
        return actualSerializer.deserialize(decoder)
    }

}

// null for the use of a server tool this version of the SDK does not know
private fun selectServerToolUseDeserializer(
    element: JsonElement
) = when (
    (element.jsonObject["name"] as? JsonPrimitive)?.contentOrNull
) {
    "web_search" -> WebSearchServerToolUse.serializer()
    "web_fetch" -> WebFetchServerToolUse.serializer()
    else -> null
}

/**
 * Serializes a [Text] referenced by its own static type, e.g. in
 * the `system` property of a message request.
 *
 * The `type` discriminator is written only by the [ContentSerializer],
 * which is not selected when the declared type is [Text] instead of [Content].
 */
internal object TextContentSerializer : KSerializer<Text> {

    override val descriptor: SerialDescriptor = Text.serializer().descriptor

    override fun serialize(
        encoder: Encoder,
        value: Text
    ) = ContentSerializer.serialize(encoder, value)

    override fun deserialize(
        decoder: Decoder
    ): Text = Text.serializer().deserialize(decoder)

}

object ContentSerializer : KSerializer<Content> {

    @OptIn(InternalSerializationApi::class, ExperimentalSerializationApi::class)
    override val descriptor: SerialDescriptor = buildSerialDescriptor(
        serialName = "com.xemantic.ai.anthropic.content.Content",
        kind = SerialKind.CONTEXTUAL
    )

    override fun serialize(encoder: Encoder, value: Content) {
        val jsonEncoder = encoder as? JsonEncoder ?: throw SerializationException(
            "Content can only be serialized with Json format"
        )

        when (value) {
            // Special handling for ServerToolUse subclasses
            is WebSearchServerToolUse -> {
                ServerToolUseWrapperSerializer(WebSearchServerToolUse.serializer())
                    .serialize(encoder, value)
            }
            is WebFetchServerToolUse -> {
                ServerToolUseWrapperSerializer(WebFetchServerToolUse.serializer())
                    .serialize(encoder, value)
            }
            // For all other Content types, serialize normally with proper type field
            is Text -> serializeWithType(jsonEncoder, Text.serializer(), value, "text")
            is Image -> serializeWithType(jsonEncoder, Image.serializer(), value, "image")
            is ToolUse -> serializeWithType(jsonEncoder, ToolUse.serializer(), value, "tool_use")
            is WebSearchToolResult -> serializeWithType(jsonEncoder, WebSearchToolResult.serializer(), value, "web_search_tool_result")
            is WebFetchToolResult -> serializeWithType(jsonEncoder, WebFetchToolResult.serializer(), value, "web_fetch_tool_result")
            is ToolResult -> serializeWithType(jsonEncoder, ToolResult.serializer(), value, "tool_result")
            is Document -> serializeWithType(jsonEncoder, Document.serializer(), value, "document")
            is ThinkingBlock -> serializeWithType(jsonEncoder, ThinkingBlock.serializer(), value, "thinking")
            is RedactedThinkingBlock -> serializeWithType(jsonEncoder, RedactedThinkingBlock.serializer(), value, "redacted_thinking")
            is ToolAddition -> serializeWithType(jsonEncoder, ToolAddition.serializer(), value, "tool_addition")
            is ToolReference -> serializeWithType(jsonEncoder, ToolReference.serializer(), value, "tool_reference")
            is UnknownContent -> serializeWithType(jsonEncoder, UnknownContent.serializer(), value, value.type)
            else -> throw SerializationException("Unsupported Content type: ${value::class}")
        }
    }

    private fun <T : Content> serializeWithType(
        encoder: JsonEncoder,
        serializer: KSerializer<T>,
        value: T,
        typeName: String
    ) {
        val element = encoder.json.encodeToJsonElement(serializer, value)
        val withType = buildJsonObject {
            put("type", JsonPrimitive(typeName))
            element.jsonObject.forEach { [key, jsonValue] ->
                if (key != "type") {
                    put(key, jsonValue)
                }
            }
        }
        encoder.encodeJsonElement(withType)
    }

    override fun deserialize(decoder: Decoder): Content {
        val input = decoder as JsonDecoder
        val tree = input.decodeJsonElement()

        val type = tree.stringProperty("type")
        @Suppress("UNCHECKED_CAST")
        val serializer = when (type) {
            "text" -> Text.serializer()
            "image" -> Image.serializer()
            "tool_use" -> ToolUse.serializer()
            "server_tool_use" -> selectServerToolUseDeserializer(tree)
            "web_search_tool_result" -> WebSearchToolResult.serializer()
            "web_fetch_tool_result" -> WebFetchToolResult.serializer()
            "tool_result" -> ToolResult.serializer()
            "document" -> Document.serializer()
            "thinking" -> ThinkingBlock.serializer()
            "redacted_thinking" -> RedactedThinkingBlock.serializer()
            "tool_addition" -> ToolAddition.serializer()
            "tool_reference" -> ToolReference.serializer()
            else -> null
        } as KSerializer<Content>?
        return if (serializer != null) {
            // the type is a discriminator, not a property of the content
            input.json.decodeFromJsonElement(
                serializer,
                JsonObject(tree.jsonObject - "type")
            )
        } else {
            // the type is the only thing known about such a content
            input.json.decodeFromJsonElement(UnknownContent.serializer(), tree)
        }
    }

}

@OptIn(ExperimentalSerializationApi::class, InternalSerializationApi::class)
internal object WebSearchContentSerializer : KSerializer<WebSearchToolResult.WebSearchContent> {

    override val descriptor: SerialDescriptor = buildSerialDescriptor(
        serialName = "WebSearchContent",
        kind = StructureKind.LIST
    )

    override fun serialize(
        encoder: Encoder,
        value: WebSearchToolResult.WebSearchContent
    ) {
        val jsonEncoder = encoder as? JsonEncoder ?: throw SerializationException(
            "WebSearchContent can only be serialized with Json format"
        )

        when (value) {
            is WebSearchToolResult.Results -> {
                // Serialize each result with a "type" field
                val resultsWithType = value.results.map { result ->
                    val element = jsonEncoder.json.encodeToJsonElement(WebSearchResult.serializer(), result)
                    buildJsonObject {
                        put("type", JsonPrimitive("web_search_result"))
                        element.jsonObject.forEach { (key, jsonValue) ->
                            put(key, jsonValue)
                        }
                    }
                }
                jsonEncoder.encodeJsonElement(JsonArray(resultsWithType))
            }
            is WebSearchToolResult.Error -> {
                jsonEncoder.encodeSerializableValue(
                    WebSearchToolResult.Error.serializer(),
                    value
                )
            }
        }
    }

    override fun deserialize(
        decoder: Decoder
    ): WebSearchToolResult.WebSearchContent {
        val jsonDecoder = decoder as? JsonDecoder ?: throw SerializationException(
            "WebSearchContent can only be deserialized with Json format"
        )

        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonArray -> {
                // Success case: array of results
                val results = jsonDecoder.json.decodeFromJsonElement(
                    ListSerializer(WebSearchResult.serializer()),
                    element
                )
                WebSearchToolResult.Results(results)
            }
            is JsonObject -> {
                // Error case: single error object
                jsonDecoder.json.decodeFromJsonElement(
                    WebSearchToolResult.Error.serializer(),
                    element
                )
            }
            else -> throw SerializationException(
                "Unexpected content type: $element"
            )
        }
    }

}

@OptIn(ExperimentalSerializationApi::class, InternalSerializationApi::class)
internal object WebFetchContentSerializer : KSerializer<WebFetchToolResult.WebFetchContent> {

    override val descriptor: SerialDescriptor = buildSerialDescriptor(
        serialName = "WebFetchContent",
        kind = StructureKind.OBJECT
    )

    override fun serialize(
        encoder: Encoder,
        value: WebFetchToolResult.WebFetchContent
    ) {
        val jsonEncoder = encoder as? JsonEncoder ?: throw SerializationException(
            "WebFetchContent can only be serialized with Json format"
        )

        when (value) {
            is WebFetchToolResult.Result -> {
                serializeWithType(
                    jsonEncoder,
                    WebFetchToolResult.Result.serializer(),
                    value,
                    "web_fetch_result"
                )
            }
            is WebFetchToolResult.Error -> {
                serializeWithType(
                    jsonEncoder,
                    WebFetchToolResult.Error.serializer(),
                    value,
                    "web_fetch_tool_result_error"
                )
            }
        }
    }

    private fun <T> serializeWithType(
        encoder: JsonEncoder,
        serializer: KSerializer<T>,
        value: T,
        typeName: String
    ) {
        val element = encoder.json.encodeToJsonElement(serializer, value)
        val withType = buildJsonObject {
            put("type", JsonPrimitive(typeName))
            element.jsonObject.forEach { (key, jsonValue) ->
                if (key != "type") {
                    put(key, jsonValue)
                }
            }
        }
        encoder.encodeJsonElement(withType)
    }

    override fun deserialize(
        decoder: Decoder
    ): WebFetchToolResult.WebFetchContent {
        val jsonDecoder = decoder as? JsonDecoder ?: throw SerializationException(
            "WebFetchContent can only be deserialized with Json format"
        )

        val element = jsonDecoder.decodeJsonElement()

        return when (element) {
            is JsonObject -> {
                if (element.containsKey("error_code")) {
                    // Error case: object with error_code
                    jsonDecoder.json.decodeFromJsonElement(
                        WebFetchToolResult.Error.serializer(),
                        element
                    )
                } else {
                    // Success case: result object
                    jsonDecoder.json.decodeFromJsonElement(
                        WebFetchToolResult.Result.serializer(),
                        element
                    )
                }
            }
            else -> throw SerializationException(
                "Unexpected content type: $element"
            )
        }
    }

}

object ToolSerializer : KSerializer<Tool> {

    @OptIn(InternalSerializationApi::class)
    override val descriptor: SerialDescriptor = buildSerialDescriptor(
        serialName = "com.xemantic.ai.anthropic.tool.Tool",
        kind = SerialKind.CONTEXTUAL
    )

    override fun serialize(encoder: Encoder, value: Tool) {
        val serializer = when (value) {
            is DefaultTool -> DefaultTool.serializer()
            is BuiltInTool<*> -> when (value) {
                is Computer -> Computer.serializer()
                is TextEditor -> TextEditor.serializer()
                is Bash -> Bash.serializer()
                is WebSearch -> WebSearch.serializer()
                is WebFetch -> WebFetch.serializer()
                else -> throw SerializationException("Unsupported BuiltInTool type: $value")
            }
            is UnknownTool -> UnknownTool.serializer()
            else -> throw SerializationException("Unsupported Tool type: $value")
        }
        @Suppress("UNCHECKED_CAST")
        (serializer as KSerializer<Tool>).serialize(encoder, value)
    }

    override fun deserialize(decoder: Decoder): Tool {
        val input = decoder as JsonDecoder
        val tree = input.decodeJsonElement()
        val type = (tree.jsonObject["type"] as? JsonPrimitive)?.contentOrNull
        @Suppress("UNCHECKED_CAST")
        val serializer = if (type == null || type == "custom") {
            DefaultTool.serializer()
        } else {
            when (tree.stringProperty("name")) {
                "computer" -> Computer.serializer()
                "str_replace_based_edit_tool" -> TextEditor.serializer()
                "bash" -> Bash.serializer()
                "web_search" -> WebSearch.serializer()
                "web_fetch" -> WebFetch.serializer()
                // a tool defined by Anthropic, which this version of the SDK does not know
                else -> UnknownTool.serializer()
            }
        } as KSerializer<Tool>
        return input.json.decodeFromJsonElement(serializer, tree)
    }

}

private fun JsonElement.stringProperty(
    name: String
) = (jsonObject[name] ?: throw SerializationException(
    "Missing '$name' attribute in element: $this"
)).jsonPrimitive.content

/**
 * Registers the [U] as the type representing every subtype of [B] not known
 * to this SDK, e.g. the one introduced to the API after this SDK was released.
 *
 * Such an instance holds its own `type`, which is written as the class
 * discriminator, in place of a serial name fixed at compile time.
 */
private inline fun <reified B : Any, reified U : B> SerializersModuleBuilder.unknownSubtype(
    serializer: KSerializer<U>,
    crossinline type: (U) -> String
) {
    polymorphicDefaultSerializer(B::class) { value ->
        if (value is U) {
            @Suppress("UNCHECKED_CAST")
            UnknownSubtypeSerializer(type(value), serializer) as SerializationStrategy<B>
        } else null
    }
    polymorphicDefaultDeserializer(B::class) { serializer }
}

private class UnknownSubtypeSerializer<T>(
    type: String,
    private val serializer: KSerializer<T>
) : SerializationStrategy<T> {

    // the type becomes the serial name, so it is written as the class discriminator
    @OptIn(ExperimentalSerializationApi::class)
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor(
        serialName = type
    ) {
        serializer.descriptor.apply {
            repeat(elementsCount) {
                val name = getElementName(it)
                if (name != "type") {
                    element(
                        elementName = name,
                        descriptor = getElementDescriptor(it),
                        annotations = getElementAnnotations(it),
                        isOptional = isElementOptional(it)
                    )
                }
            }
        }
    }

    override fun serialize(encoder: Encoder, value: T) {
        val jsonEncoder = encoder as? JsonEncoder ?: throw SerializationException(
            "Unknown subtype can only be serialized with Json format"
        )
        val element = jsonEncoder.json.encodeToJsonElement(serializer, value)
        jsonEncoder.encodeJsonElement(
            JsonObject(element.jsonObject - "type")
        )
    }

}
