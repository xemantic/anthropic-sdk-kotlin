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

package com.xemantic.ai.anthropic.message

import com.xemantic.ai.anthropic.Model
import com.xemantic.ai.anthropic.Response
import com.xemantic.ai.anthropic.cache.CacheControl
import com.xemantic.ai.anthropic.content.Content
import com.xemantic.ai.anthropic.content.ContentListBuilder
import com.xemantic.ai.anthropic.content.Text
import com.xemantic.ai.anthropic.content.ToolUse
import com.xemantic.ai.anthropic.json.StringValueSerializer
import com.xemantic.ai.anthropic.json.TextContentSerializer
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.ai.anthropic.output.OutputConfig
import com.xemantic.ai.anthropic.thinking.ThinkingConfig
import com.xemantic.ai.anthropic.tool.Tool
import com.xemantic.ai.anthropic.tool.ToolChoice
import com.xemantic.ai.anthropic.tool.Toolbox
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.kotlin.core.collections.mapLast
import com.xemantic.kotlin.data.api.DataApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

/**
 * The roles that can be taken by entities in a conversation.
 */
enum class Role {

    @SerialName("user")
    USER,

    @SerialName("assistant")
    ASSISTANT

}

/**
 * An object describing metadata about the request.
 *
 * @property userId an external identifier for the user who is associated
 *   with the request. This should be a uuid, hash value, or other opaque
 *   identifier. Anthropic may use this id to help detect abuse. Do not
 *   include any identifying information such as name, email address,
 *   or phone number. The maximal length is 512 characters.
 */
@Serializable
@DataApi
class Metadata(
    @SerialName("user_id")
    val userId: String? = null
)

@Serializable
data class MessageRequest(
    val model: String,
    val messages: List<Message>,
    @SerialName("max_tokens")
    val maxTokens: Int,
    val metadata: Metadata?,
    @SerialName("stop_sequences")
    val stopSequences: List<String>?,
    val stream: Boolean?,
    val system: List<@Serializable(with = TextContentSerializer::class) Text>?,
    val temperature: Double?,
    @SerialName("tool_choice")
    val toolChoice: ToolChoice?,
    val tools: List<Tool>?,
    @SerialName("top_k")
    val topK: Int?,
    @SerialName("top_p")
    val topP: Double?,
    val thinking: ThinkingConfig?,
    @SerialName("output_config")
    val outputConfig: OutputConfig?
) {

    class Builder {

        // the max output of the Model passed to the model function
        internal var modelMaxOutput: Int? = null
            private set

        var model: String? = null
            set(value) {
                field = value
                modelMaxOutput = null
            }

        /**
         * The `max_tokens` of the request. If not specified, the request sent with
         * [com.xemantic.ai.anthropic.Anthropic] uses
         * the [com.xemantic.ai.anthropic.Anthropic.Config.defaultMaxTokens] set explicitly,
         * and otherwise the max output of the [model].
         */
        var maxTokens: Int? = null
        var messages: List<Message> = emptyList()
        var metadata: Metadata? = null
        var stopSequences: List<String> = emptyList()
        var stream: Boolean? = null
            internal set
        var system: List<Text>? = null
        /**
         * Sampling parameter, rejected with HTTP 400 by the Anthropic API since
         * the version `2026-10-21`, which is the default. It can be used only with
         * [com.xemantic.ai.anthropic.Anthropic.Config.anthropicVersion] set to
         * [com.xemantic.ai.anthropic.LEGACY_ANTHROPIC_VERSION], e.g. when calling
         * an API-compatible provider.
         */
        var temperature: Double? = null
        var toolChoice: ToolChoice? = null
        var tools: List<Tool> = emptyList()
        /**
         * Sampling parameter, rejected with HTTP 400 by the Anthropic API since
         * the version `2026-10-21`, which is the default. It can be used only with
         * [com.xemantic.ai.anthropic.Anthropic.Config.anthropicVersion] set to
         * [com.xemantic.ai.anthropic.LEGACY_ANTHROPIC_VERSION], e.g. when calling
         * an API-compatible provider.
         */
        var topK: Int? = null
        /**
         * Sampling parameter, rejected with HTTP 400 by the Anthropic API since
         * the version `2026-10-21`, which is the default. It can be used only with
         * [com.xemantic.ai.anthropic.Anthropic.Config.anthropicVersion] set to
         * [com.xemantic.ai.anthropic.LEGACY_ANTHROPIC_VERSION], e.g. when calling
         * an API-compatible provider.
         */
        var topP: Double? = null
        var thinking: ThinkingConfig? = null

        /**
         * Controls how Claude produces output for this request, serialized as
         * the `output_config` field — most notably the reasoning/output effort
         * level. Assign a prebuilt [OutputConfig], or use the
         * `outputConfig { … }` builder function below. See [OutputConfig] and
         * [OutputConfig.effort] for per-model availability.
         */
        var outputConfig: OutputConfig? = null

        fun messages(vararg messages: Message) {
            this.messages += messages.toList()
        }

        operator fun Message.unaryPlus() {
            messages += this
        }

        operator fun List<Message>.unaryPlus() {
            messages += this
        }

        operator fun String.unaryPlus() {
            messages += Message {
                +this@unaryPlus
            }
        }

        fun stopSequences(vararg stopSequences: String) {
            this.stopSequences += stopSequences.toList()
        }

        fun system(
            text: String
        ) {
            system = listOf(Text { this.text = text })
        }

        /**
         * Sets the [model] of the request. The [Model.maxOutput] becomes
         * the `max_tokens` of the request, unless [maxTokens], or
         * the [com.xemantic.ai.anthropic.Anthropic.Config.defaultMaxTokens], is set explicitly.
         */
        fun model(model: Model) {
            this.model = model.id
            modelMaxOutput = model.maxOutput
        }

        /**
         * Builds an [OutputConfig] from [block] and assigns it, enabling the
         * idiomatic `outputConfig { effort = Effort.XHIGH }` form.
         */
        @OptIn(ExperimentalContracts::class)
        fun outputConfig(block: OutputConfig.Builder.() -> Unit) {
            contract {
                callsInPlace(block, InvocationKind.EXACTLY_ONCE)
            }
            outputConfig = OutputConfig(block)
        }

        fun build(): MessageRequest = MessageRequest(
            model = requireNotNull(model) { "model must be specified" },
            maxTokens = requireNotNull(maxTokens ?: modelMaxOutput) { "maxTokens must be specified" },
            messages = messages,
            metadata = metadata,
            stopSequences = stopSequences.ifEmpty { null },
            stream = if ((stream != null) && stream!!) true else null,
            system = system,
            temperature = temperature,
            toolChoice = toolChoice,
            tools = tools.ifEmpty { null },
            topK = topK,
            topP = topP,
            thinking = thinking,
            outputConfig = outputConfig
        )

    }

    override fun toString(): String = toPrettyJson()

    companion object {

        /**
         * Used only in tests
         */
        @OptIn(ExperimentalContracts::class)
        internal operator fun invoke(
            model: Model = Model.DEFAULT,
            block: Builder.() -> Unit
        ): MessageRequest {
            contract {
                callsInPlace(block, InvocationKind.EXACTLY_ONCE)
            }
            return Builder().also {
                it.model(model)
                block(it)
            }.build()
        }

    }

}

@Serializable
class Message private constructor(
    val role: Role,
    val content: List<Content>
) {

    class Builder : ContentListBuilder() {

        var role = Role.USER

        fun build() = Message(
            role = role,
            content = content
        )
    }

    @OptIn(ExperimentalContracts::class)
    fun copy(
        block: Builder.() -> Unit = {}
    ): Message {
        contract {
            callsInPlace(block, InvocationKind.EXACTLY_ONCE)
        }
        return Builder().also {
            it.role = role
            it.content = content
            block(it)
        }.build()
    }

    override fun toString(): String = toPrettyJson()

    companion object {

        @OptIn(ExperimentalContracts::class)
        operator fun invoke(
            block: Builder.() -> Unit = {}
        ): Message {
            contract {
                callsInPlace(block, InvocationKind.EXACTLY_ONCE)
            }
            return Builder().apply(block).build()
        }

    }

}

@Serializable
@DataApi
class System(
    @SerialName("cache_control")
    val cacheControl: CacheControl? = null,
    val type: Type = Type.TEXT,
    val text: String? = null,
) {

    enum class Type {
        @SerialName("text")
        TEXT
    }

}

/**
 * The reason why the model stopped generating.
 *
 * @param value The value as it appears in the API.
 */
@Serializable(with = StopReasonSerializer::class)
sealed class StopReason(val value: String) {

    data object EndTurn : StopReason("end_turn")

    data object MaxTokens : StopReason("max_tokens")

    data object StopSequence : StopReason("stop_sequence")

    data object ToolUse : StopReason("tool_use")

    /**
     * The model paused a long-running server-tool turn and can be resumed by
     * re-sending the conversation. Emitted during agentic flows that use
     * server-side tools (e.g. web search).
     */
    data object PauseTurn : StopReason("pause_turn")

    /**
     * The model declined to generate a response for safety reasons. When this
     * is the [StopReason], [MessageResponse.stopDetails] is populated with the
     * refusal [StopDetails.category] and [StopDetails.explanation].
     */
    data object Refusal : StopReason("refusal")

    /**
     * Generation stopped because the conversation reached the model's context
     * window limit. Distinct from [MaxTokens], which is the requested output
     * cap — this signals the input plus output exceeded the context window.
     */
    data object ModelContextWindowExceeded : StopReason("model_context_window_exceeded")

    /**
     * A value this version of the SDK does not know.
     */
    class Unknown(value: String) : StopReason(value) {

        override fun equals(other: Any?): Boolean =
            other is Unknown && value == other.value

        override fun hashCode(): Int = value.hashCode()

        override fun toString(): String = "Unknown(value=$value)"

    }

}

internal object StopReasonSerializer : StringValueSerializer<StopReason>(
    serialName = "com.xemantic.ai.anthropic.message.StopReason",
    known = listOf(
        StopReason.EndTurn,
        StopReason.MaxTokens,
        StopReason.StopSequence,
        StopReason.ToolUse,
        StopReason.PauseTurn,
        StopReason.Refusal,
        StopReason.ModelContextWindowExceeded
    ),
    valueOf = { it.value },
    unknown = { StopReason.Unknown(it) }
)

/**
 * Structured details accompanying a [StopReason]. Currently populated only
 * when [MessageResponse.stopReason] is [StopReason.Refusal]; it is `null` for
 * every other stop reason, so always guard on [MessageResponse.stopReason]
 * before reading these fields.
 *
 * @property type The kind of stop detail, e.g. `"refusal"`.
 * @property category The policy category that triggered the refusal (e.g.
 *   `"cyber"`, `"bio"`), or `null` when no category is provided.
 * @property explanation A human-readable explanation of the refusal, when
 *   available.
 */
@Serializable
data class StopDetails(
    val type: String,
    val category: String? = null,
    val explanation: String? = null
) {

    override fun toString(): String = toPrettyJson()

}

operator fun MutableCollection<in Message>.plusAssign(
    response: MessageResponse
) {
    this += response.asMessage()
}

operator fun MutableCollection<Message>.plusAssign(
    text: String
) {
    this += Message { +text }
}

@Serializable
@SerialName("message")
data class MessageResponse(
    val model: String,
    val id: String,
    val role: Role,
    val content: List<Content>, // limited to Text and ToolUse
    @SerialName("stop_reason")
    val stopReason: StopReason?,
    @SerialName("stop_sequence")
    val stopSequence: String?,
    val usage: Usage,
    @SerialName("stop_details")
    val stopDetails: StopDetails? = null
) : Response(type = "message") {

    fun asMessage(): Message = Message {
        role = Role.ASSISTANT
        content += this@MessageResponse.content
    }

    suspend fun useTools(
        toolbox: Toolbox
    ): Message {

        check(stopReason == StopReason.ToolUse) {
            "You can only use tools if the stopReason is ToolUse"
        }

        val results = content.filterIsInstance<ToolUse>().map { toolUse ->
            toolbox.use(toolUse)
        }

        return Message {
            content = results
        }
    }

    val text: String?
        get() = content.filterIsInstance<Text>().run {
            if (isEmpty()) null
            else joinToString(separator = "") { it.text }
        }

    val toolUse: ToolUse?
        get() = toolUses.run {
            if (isEmpty()) null else first()
        }

    inline fun <reified T> toolUseInput(
        json: Json = anthropicJson
    ) = toolUse!!.decodeInput<T>(json)

    val toolUses: List<ToolUse> get() = content.filterIsInstance<ToolUse>()

    override fun toString() = toPrettyJson()

}

fun List<Message>.addCacheBreakpoint(
    cacheControl: CacheControl? = null
): List<Message> = mapLast { message ->
    message.copy {
        content = content.mapLast { contentElement ->
            contentElement.alterCacheControl(
                cacheControl ?: CacheControl.Ephemeral()
            )
        }
    }
}
