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

package com.xemantic.ai.anthropic.json

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Decorates the [serializer] of a class, so that its [property] given in JSON
 * as a plain string, the shorthand the API accepts, is decoded as a list
 * holding a single text content block.
 *
 * The property is always encoded as a list of content blocks.
 */
internal class StringToTextSerializer<T>(
    private val serializer: KSerializer<T>,
    private val property: String
) : KSerializer<T> {

    override val descriptor: SerialDescriptor get() = serializer.descriptor

    override fun serialize(
        encoder: Encoder,
        value: T
    ) = serializer.serialize(encoder, value)

    override fun deserialize(decoder: Decoder): T {
        val input = decoder as? JsonDecoder
            ?: return serializer.deserialize(decoder)
        val element = input.decodeJsonElement()
        val value = (element as? JsonObject)?.get(property)
        return input.json.decodeFromJsonElement(
            serializer,
            if (value is JsonPrimitive && value.isString) {
                JsonObject(element + (property to value.toTextBlocks()))
            } else element
        )
    }

    private fun JsonPrimitive.toTextBlocks() = JsonArray(
        listOf(
            JsonObject(
                mapOf(
                    "type" to JsonPrimitive("text"),
                    "text" to this
                )
            )
        )
    )

}
