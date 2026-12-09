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

package com.xemantic.ai.anthropic.tool

import com.xemantic.ai.anthropic.cache.CacheControl
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * The computer use tool.
 *
 * @property type the versioned type of the tool.
 * @property additionalProperties the JSON properties not declared by this class.
 */
@Serializable(with = ComputerSerializer::class)
@KeepGeneratedSerializer
@DataApi
class Computer(
    override val name: String = "computer",
    override val type: String = "computer_20250124",
    @SerialName("display_width_px")
    val displayWidthPx: Int,
    @SerialName("display_height_px")
    val displayHeightPx: Int,
    @SerialName("display_number")
    val displayNumber: Int? = null,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    val additionalProperties: Map<String, JsonElement?>? = null
) : BuiltInTool<Computer.Input>() {

    @Suppress("unused")
    enum class Action {
        @SerialName("key")
        KEY,
        @SerialName("type")
        TYPE,
        @SerialName("mouse_move")
        MOUSE_MOVE,
        @SerialName("left_click")
        LEFT_CLICK,
        @SerialName("left_click_drag")
        LEFT_CLICK_DRAG,
        @SerialName("right_click")
        RIGHT_CLICK,
        @SerialName("middle_click")
        MIDDLE_CLICK,
        @SerialName("double_click")
        DOUBLE_CLICK,
        @SerialName("screenshot")
        SCREENSHOT,
        @SerialName("cursor_position")
        CURSOR_POSITION
    }

    @Serializable
    @DataApi
    class Coordinate(val x: Int, val y: Int)

    @Serializable
    @DataApi
    class Input(
        val action: Action,
        val coordinate: Coordinate? = null,
        val text: String? = null
    )

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

    companion object

}

/**
 * Keeps the JSON properties not declared by the [Computer]
 * in its [Computer.additionalProperties].
 */
object ComputerSerializer : AdditionalPropertiesSerializer<Computer>(
    Computer.generatedSerializer()
)
