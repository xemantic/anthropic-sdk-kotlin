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
import com.xemantic.ai.anthropic.citation.Citation
import com.xemantic.ai.anthropic.json.ContentSerializer
import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.ai.file.magic.MediaType
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import com.xemantic.ai.file.magic.detectMediaType
import com.xemantic.ai.file.magic.readBytes
import kotlinx.io.files.Path
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@Serializable(with = ContentSerializer::class)
sealed class Content {

    @SerialName("cache_control")
    abstract val cacheControl: CacheControl?

    /**
     * The JSON properties not declared by this content type.
     */
    abstract val additionalProperties: Map<String, JsonElement?>?

    override fun toString(): String = toPrettyJson()

    fun alterCacheControl(
        cacheControl: CacheControl?
    ): Content = when (this) {
        is Text -> copy { this.cacheControl = cacheControl }
        is Image -> copy { this.cacheControl = cacheControl }
        is Document -> copy { this.cacheControl = cacheControl }
        is ToolUse -> copy { this.cacheControl = cacheControl }
        is WebSearchServerToolUse -> copy { this.cacheControl = cacheControl }
        is WebFetchServerToolUse -> copy { this.cacheControl = cacheControl }
        is WebSearchToolResult -> copy { this.cacheControl = cacheControl }
        is WebFetchToolResult -> copy { this.cacheControl = cacheControl }
        is ToolResult -> copy { this.cacheControl = cacheControl }
        is ThinkingBlock -> copy { this.cacheControl = cacheControl }
        is RedactedThinkingBlock -> copy { this.cacheControl = cacheControl }
        is ToolAddition -> copy { this.cacheControl = cacheControl }
        is ToolReference -> copy { this.cacheControl = cacheControl }
        is UnknownContent -> copy { this.cacheControl = cacheControl }
        is ServerToolUse<*> -> {
            throw IllegalStateException(
                "Unsupported ServerToolUse: $this"
            )
        }
    }

}

/**
 * A content block this version of the SDK does not know, e.g. the one
 * introduced to the API after this SDK was released.
 *
 * @property type the type of the content block.
 * @property additionalProperties the remaining JSON properties of the content block.
 */
@Serializable(with = UnknownContentSerializer::class)
@KeepGeneratedSerializer
@DataApi
class UnknownContent(
    val type: String,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : Content() {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

/**
 * Keeps the JSON properties not declared by the [UnknownContent]
 * in its [UnknownContent.additionalProperties].
 */
object UnknownContentSerializer : AdditionalPropertiesSerializer<UnknownContent>(
    UnknownContent.generatedSerializer()
)

interface WithCitations {

    val citations: List<Citation>?

}

internal fun Path.toBase64Source(
    supportedMediaTypes: Set<MediaType>
): Source.Base64 = try {
    readBytes().toBase64Source(supportedMediaTypes)
} catch (e: IllegalArgumentException) {
    throw IllegalArgumentException(
        "Unsupported file at path \"$this\": ${e.message}"
    )
}

internal fun ByteArray.toBase64Source(
    supportedMediaTypes: Set<MediaType>
): Source.Base64 {
    val type = requireNotNull(detectMediaType()) {
        "Cannot detect media type"
    }
    require(type in supportedMediaTypes) {
        "Unsupported media type \"${type.mime}\", " +
                "supported: ${supportedMediaTypes.map { "\"${it.mime}\"" }}"
    }
    val bytes = this
    return Source.Base64 {
        mediaType = type.mime
        @OptIn(ExperimentalEncodingApi::class)
        data = Base64.encode(bytes)
    }
}
