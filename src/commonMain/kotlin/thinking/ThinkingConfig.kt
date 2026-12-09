/*
 * Copyright 2025-2026 Xemantic contributors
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

package com.xemantic.ai.anthropic.thinking

import com.xemantic.ai.anthropic.json.StringValueSerializer
import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Configuration for enabling Claude's extended thinking.
 *
 * When enabled, responses include thinking content blocks showing Claude's
 * thinking process before the final answer. Requires a minimum budget of
 * 1,024 tokens and counts towards your max_tokens limit.
 */
@Serializable
sealed class ThinkingConfig {

    /**
     * Controls whether the thinking content is returned in responses.
     *
     * The full thinking tokens are always charged regardless of display mode.
     *
     * @param value The value as it appears in the API.
     */
    @Serializable(with = DisplaySerializer::class)
    sealed class Display(val value: String) {

        /**
         * Thinking blocks contain abbreviated thinking text. Default on most
         * Claude 4 models.
         */
        data object Summarized : Display("summarized")

        /**
         * Thinking blocks are returned with an empty `thinking` field, but the
         * `signature` is still provided for multi-turn continuity. Default on
         * Claude Opus 4.7, Claude Opus 4.8 and Claude Mythos Preview.
         */
        data object Omitted : Display("omitted")

        /**
         * The reasoning is hidden, like with [Omitted], but the progress notes
         * the model writes between tool calls are returned as short thinking
         * block summaries.
         */
        data object Updates : Display("updates")

        /**
         * A value this version of the SDK does not know.
         */
        class Unknown(value: String) : Display(value) {

            override fun equals(other: Any?): Boolean =
                other is Unknown && value == other.value

            override fun hashCode(): Int = value.hashCode()

            override fun toString(): String = "Unknown(value=$value)"

        }

    }

    /**
     * Extended thinking enabled with a specified token budget.
     *
     * Note: Deprecated on Claude Opus 4.6 and Claude Sonnet 4.6, and not
     * supported on Claude Opus 4.7 or Claude Opus 4.8 — use [Adaptive] on
     * those models.
     *
     * @property budgetTokens Determines how many tokens Claude can use for its
     *   internal reasoning process. Must be ≥1024 and less than max_tokens.
     * @property display Whether to return summarized thinking text or only the
     *   signature. Defaults to [ThinkingConfig.Display.Summarized] on Claude 4 models
     *   and [ThinkingConfig.Display.Omitted] on Claude Opus 4.7 / 4.8 / Mythos Preview.
     */
    @Serializable(with = ThinkingConfigEnabledSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("enabled")
    @DataApi
    class Enabled(
        @SerialName("budget_tokens")
        val budgetTokens: Int,
        val display: Display? = null,
        val additionalProperties: Map<String, JsonElement?>? = null
    ) : ThinkingConfig() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    /**
     * Adaptive extended thinking. Claude decides whether and how much to think
     * based on the prompt. Recommended on Claude Opus 4.6 / 4.7 / 4.8 and Claude
     * Sonnet 4.6, and the default on Claude Mythos Preview.
     *
     * @property display Whether to return summarized thinking text or only the
     *   signature.
     */
    @Serializable(with = ThinkingConfigAdaptiveSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("adaptive")
    @DataApi
    class Adaptive(
        val display: Display? = null,
        val additionalProperties: Map<String, JsonElement?>? = null
    ) : ThinkingConfig() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    /**
     * Extended thinking disabled.
     */
    @Serializable
    @SerialName("disabled")
    object Disabled : ThinkingConfig()

    override fun toString(): String = toPrettyJson()

    companion object

}

/**
 * Keeps the JSON properties not declared by the [ThinkingConfig.Enabled]
 * in its [ThinkingConfig.Enabled.additionalProperties].
 */
object ThinkingConfigEnabledSerializer : AdditionalPropertiesSerializer<ThinkingConfig.Enabled>(
    ThinkingConfig.Enabled.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [ThinkingConfig.Adaptive]
 * in its [ThinkingConfig.Adaptive.additionalProperties].
 */
object ThinkingConfigAdaptiveSerializer : AdditionalPropertiesSerializer<ThinkingConfig.Adaptive>(
    ThinkingConfig.Adaptive.generatedSerializer()
)

internal object DisplaySerializer : StringValueSerializer<ThinkingConfig.Display>(
    serialName = "com.xemantic.ai.anthropic.thinking.ThinkingConfig.Display",
    known = listOf(
        ThinkingConfig.Display.Summarized,
        ThinkingConfig.Display.Omitted,
        ThinkingConfig.Display.Updates
    ),
    valueOf = { it.value },
    unknown = { ThinkingConfig.Display.Unknown(it) }
)
