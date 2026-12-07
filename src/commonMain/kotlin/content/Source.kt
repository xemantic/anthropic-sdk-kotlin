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

@file:OptIn(ExperimentalSerializationApi::class) // for @KeepGeneratedSerializer

package com.xemantic.ai.anthropic.content

import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.ai.file.magic.MediaType
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
abstract class Source { // TODO cross check with official API, spring AI

    /**
     * The JSON properties not declared by this source type.
     */
    abstract val additionalProperties: Map<String, JsonElement?>?

    @Serializable(with = SourceBase64Serializer::class)
    @KeepGeneratedSerializer
    @SerialName("base64")
    @DataApi
    class Base64(
        @SerialName("media_type")
        val mediaType: String,
        val data: String,
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : Source() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    @Serializable(with = SourceUrlSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("url")
    @DataApi
    class Url(
        val url: String,
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : Source() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    @Serializable(with = SourceTextSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("text")
    @DataApi
    class Text(
        @SerialName("media_type")
        val mediaType: String = "text/plain",
        val data: String,
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : Source() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    @Serializable(with = SourceUnknownSerializer::class)
    @KeepGeneratedSerializer
    @DataApi
    class Unknown(
        val type: String,
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : Source() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    companion object {

        fun Url(
            url: String,
            block: SourceUrlBuilder.() -> Unit = {}
        ): Url = Url {
            this.url = url
            block()
        }

    }

    override fun toString(): String = toPrettyJson()

}

/**
 * Sets the [SourceBase64Builder.mediaType] from the [MediaType].
 */
fun SourceBase64Builder.mediaType(type: MediaType) {
    mediaType = type.mime
}

object SourceBase64Serializer : AdditionalPropertiesSerializer<Source.Base64>(
    Source.Base64.generatedSerializer()
)

object SourceUrlSerializer : AdditionalPropertiesSerializer<Source.Url>(
    Source.Url.generatedSerializer()
)

object SourceTextSerializer : AdditionalPropertiesSerializer<Source.Text>(
    Source.Text.generatedSerializer()
)

object SourceUnknownSerializer : AdditionalPropertiesSerializer<Source.Unknown>(
    Source.Unknown.generatedSerializer()
)
