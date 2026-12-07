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

package com.xemantic.ai.anthropic.cache

import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@Serializable
abstract class CacheControl {

    /**
     * The JSON properties not declared by this cache control type.
     */
    abstract val additionalProperties: Map<String, JsonElement?>?

    @Serializable(with = CacheControlEphemeralSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("ephemeral")
    @DataApi
    class Ephemeral(
        val ttl: TTL? = null,
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : CacheControl() {

        @Serializable
        enum class TTL(val duration: Duration) {
            @SerialName("5m")
            FIVE_MINUTES(5.minutes),
            @SerialName("1h")
            ONE_HOUR(1.hours)
        }

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    @Serializable(with = CacheControlUnknownSerializer::class)
    @KeepGeneratedSerializer
    @DataApi
    class Unknown(
        val type: String,
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : CacheControl() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    companion object {

        /**
         * Creates the default [Ephemeral] cache control.
         */
        fun Ephemeral(): Ephemeral = Ephemeral {}

    }

    override fun toString(): String = toPrettyJson()

}

object CacheControlEphemeralSerializer : AdditionalPropertiesSerializer<CacheControl.Ephemeral>(
    CacheControl.Ephemeral.generatedSerializer()
)

object CacheControlUnknownSerializer : AdditionalPropertiesSerializer<CacheControl.Unknown>(
    CacheControl.Unknown.generatedSerializer()
)
