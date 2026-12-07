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

package com.xemantic.ai.anthropic.location

import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * User location information for search localization.
 */
@Serializable
abstract class UserLocation {

    /**
     * The JSON properties not declared by this user location type.
     */
    abstract val additionalProperties: Map<String, JsonElement?>?

    /**
     * Approximate location based on city, region, country, and timezone.
     *
     * @param city The user's city (optional)
     * @param region The user's region/state (optional)
     * @param country The user's country code (optional)
     * @param timezone The user's timezone (optional)
     */
    @Serializable(with = UserLocationApproximateSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("approximate")
    @DataApi
    class Approximate(
        val city: String? = null,
        val region: String? = null,
        val country: String? = null,
        val timezone: String? = null,
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : UserLocation() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    /**
     * Unknown user location type for future extension.
     *
     * @param type The type of the location
     */
    @Serializable(with = UserLocationUnknownSerializer::class)
    @KeepGeneratedSerializer
    @DataApi
    class Unknown(
        val type: String,
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : UserLocation() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    override fun toString(): String = toPrettyJson()

    companion object

}

object UserLocationApproximateSerializer : AdditionalPropertiesSerializer<UserLocation.Approximate>(
    UserLocation.Approximate.generatedSerializer()
)

object UserLocationUnknownSerializer : AdditionalPropertiesSerializer<UserLocation.Unknown>(
    UserLocation.Unknown.generatedSerializer()
)
