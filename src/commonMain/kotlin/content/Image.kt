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
import com.xemantic.ai.file.magic.MediaType
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.io.files.Path
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable(with = ImageSerializer::class)
@KeepGeneratedSerializer
@SerialName("image")
@DataApi
class Image(
    val source: Source,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : Content() {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

    companion object {

        /**
         * The set of [MediaType]s supported by the [Image].
         */
        val SUPPORTED_MEDIA_TYPES = setOf(
            MediaType.JPEG,
            MediaType.PNG,
            MediaType.GIF,
            MediaType.WEBP
        )

    }

}

/**
 * Creates the [Image] out of the file at the [path].
 */
fun Image(
    path: String,
    block: ImageBuilder.() -> Unit = {}
): Image = Image(Path(path), block)

/**
 * Creates the [Image] out of the file at the [path].
 */
fun Image(
    path: Path,
    block: ImageBuilder.() -> Unit = {}
): Image = Image {
    this.path(path)
    block()
}

/**
 * Creates the [Image] out of the [bytes].
 */
fun Image(
    bytes: ByteArray,
    block: ImageBuilder.() -> Unit = {}
): Image = Image {
    this.bytes(bytes)
    block()
}

/**
 * Populates the [ImageBuilder.source] with the content of the file at the [path].
 *
 * @throws IllegalArgumentException if the media type of the file is not supported.
 */
fun ImageBuilder.path(path: Path) {
    source = path.toBase64Source(Image.SUPPORTED_MEDIA_TYPES)
}

/**
 * Populates the [ImageBuilder.source] with the [bytes].
 *
 * @throws IllegalArgumentException if the media type of the bytes is not supported.
 */
fun ImageBuilder.bytes(bytes: ByteArray) {
    source = bytes.toBase64Source(Image.SUPPORTED_MEDIA_TYPES)
}

/**
 * Keeps the JSON properties not declared by the [Image]
 * in its [Image.additionalProperties].
 */
object ImageSerializer : AdditionalPropertiesSerializer<Image>(
    Image.generatedSerializer()
)
