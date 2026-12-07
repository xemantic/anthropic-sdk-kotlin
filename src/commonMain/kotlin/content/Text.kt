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
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable(with = TextSerializer::class)
@KeepGeneratedSerializer
@SerialName("text")
@DataApi
class Text(
    val text: String,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    override val citations: List<Citation>? = null,
    override val additionalProperties: Map<String, JsonElement?>? = null
) : Content(), WithCitations {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

/**
 * Creates the [Text] content out of the [text].
 *
 * @param text the text.
 * @param block the optional configuration of the remaining properties.
 */
fun Text(
    text: String,
    block: TextBuilder.() -> Unit = {}
): Text = Text {
    this.text = text
    block()
}

/**
 * Keeps the JSON properties not declared by the [Text]
 * in its [Text.additionalProperties].
 */
object TextSerializer : AdditionalPropertiesSerializer<Text>(
    Text.generatedSerializer()
)
