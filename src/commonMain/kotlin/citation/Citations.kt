/*
 * Copyright 2025 Kazimierz Pogoda / Xemantic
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

package com.xemantic.ai.anthropic.citation

import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonClassDiscriminator

/**
 * Represents a citation that links generated text to source documents.
 * Citations provide traceable references to the exact sentences and passages
 * used to generate responses.
 *
 * There are four types of citations:
 * - [CharLocation]: For plain text documents (character-based indexing)
 * - [PageLocation]: For PDF documents (page-based indexing)
 * - [ContentBlockLocation]: For custom content documents (block-based indexing)
 * - [WebSearchResultLocation]: For web search results
 */
@Serializable
@JsonClassDiscriminator("type")
@OptIn(ExperimentalSerializationApi::class)
sealed class Citation {

    /**
     * The exact text being cited from the source document.
     * This field is provided for convenience and does not count towards output tokens.
     */
    abstract val citedText: String

    /**
     * Citation for plain text documents using character-based indexing.
     *
     * @property citedText The exact text being cited
     * @property documentIndex 0-indexed document reference
     * @property documentTitle Optional document name
     * @property startCharIndex 0-indexed start position (inclusive)
     * @property endCharIndex 0-indexed end position (exclusive)
     */
    @Serializable(with = CitationCharLocationSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("char_location")
    @DataApi
    class CharLocation(
        @SerialName("cited_text")
        override val citedText: String,
        @SerialName("document_index")
        val documentIndex: Int,
        @SerialName("document_title")
        val documentTitle: String? = null,
        @SerialName("start_char_index")
        val startCharIndex: Int,
        @SerialName("end_char_index")
        val endCharIndex: Int,
        val additionalProperties: Map<String, JsonElement?>? = null
    ) : Citation() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    /**
     * Citation for PDF documents using page-based indexing.
     *
     * @property citedText The exact text being cited
     * @property documentIndex 0-indexed document reference
     * @property documentTitle Optional document name
     * @property startPageNumber 1-indexed start page (inclusive)
     * @property endPageNumber 1-indexed end page (exclusive)
     */
    @Serializable(with = CitationPageLocationSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("page_location")
    @DataApi
    class PageLocation(
        @SerialName("cited_text")
        override val citedText: String,
        @SerialName("document_index")
        val documentIndex: Int,
        @SerialName("document_title")
        val documentTitle: String? = null,
        @SerialName("start_page_number")
        val startPageNumber: Int,
        @SerialName("end_page_number")
        val endPageNumber: Int,
        val additionalProperties: Map<String, JsonElement?>? = null
    ) : Citation() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    /**
     * Citation for custom content documents using content block-based indexing.
     *
     * @property citedText The exact text being cited
     * @property documentIndex 0-indexed document reference
     * @property documentTitle Optional document name
     * @property startBlockIndex 0-indexed start block (inclusive)
     * @property endBlockIndex 0-indexed end block (exclusive)
     */
    @Serializable(with = CitationContentBlockLocationSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("content_block_location")
    @DataApi
    class ContentBlockLocation(
        @SerialName("cited_text")
        override val citedText: String,
        @SerialName("document_index")
        val documentIndex: Int,
        @SerialName("document_title")
        val documentTitle: String? = null,
        @SerialName("start_block_index")
        val startBlockIndex: Int,
        @SerialName("end_block_index")
        val endBlockIndex: Int,
        val additionalProperties: Map<String, JsonElement?>? = null
    ) : Citation() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    /**
     * Citation for web search results.
     *
     * @property citedText The exact text being cited (up to 150 characters)
     * @property url The URL of the cited source
     * @property title The title of the cited source
     * @property encryptedIndex A reference that must be passed back for multi-turn conversations
     */
    @Serializable(with = CitationWebSearchResultLocationSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("web_search_result_location")
    @DataApi
    class WebSearchResultLocation(
        @SerialName("cited_text")
        override val citedText: String,
        val url: String,
        val title: String,
        @SerialName("encrypted_index")
        val encryptedIndex: String,
        val additionalProperties: Map<String, JsonElement?>? = null
    ) : Citation() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    override fun toString(): String = toPrettyJson()

    companion object

}

/**
 * Keeps the JSON properties not declared by the [Citation.CharLocation]
 * in its [Citation.CharLocation.additionalProperties].
 */
object CitationCharLocationSerializer : AdditionalPropertiesSerializer<Citation.CharLocation>(
    Citation.CharLocation.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [Citation.PageLocation]
 * in its [Citation.PageLocation.additionalProperties].
 */
object CitationPageLocationSerializer : AdditionalPropertiesSerializer<Citation.PageLocation>(
    Citation.PageLocation.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [Citation.ContentBlockLocation]
 * in its [Citation.ContentBlockLocation.additionalProperties].
 */
object CitationContentBlockLocationSerializer : AdditionalPropertiesSerializer<Citation.ContentBlockLocation>(
    Citation.ContentBlockLocation.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [Citation.WebSearchResultLocation]
 * in its [Citation.WebSearchResultLocation.additionalProperties].
 */
object CitationWebSearchResultLocationSerializer : AdditionalPropertiesSerializer<Citation.WebSearchResultLocation>(
    Citation.WebSearchResultLocation.generatedSerializer()
)
