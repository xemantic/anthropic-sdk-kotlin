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
import com.xemantic.ai.anthropic.content.Text
import com.xemantic.ai.anthropic.content.ToolUse
import com.xemantic.ai.anthropic.json.*
import com.xemantic.ai.anthropic.knownMaxOutput
import com.xemantic.ai.anthropic.output.OutputConfig
import com.xemantic.ai.anthropic.output.OutputConfigBuilder
import com.xemantic.ai.anthropic.thinking.ThinkingConfig
import com.xemantic.ai.anthropic.tool.Tool
import com.xemantic.ai.anthropic.tool.ToolChoice
import com.xemantic.ai.anthropic.tool.Toolbox
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.kotlin.core.collections.mapLast
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.*
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.buildSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.*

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

/**
 * The request sent to the messages API.
 *
 * @property stream whether the response is streamed. It is set by
 *   the [com.xemantic.ai.anthropic.Anthropic] client, according to the function called.
 */
@Serializable(with = MessageRequestSerializer::class)
@KeepGeneratedSerializer
@DataApi
class MessageRequest(
    val model: String,
    val messages: List<Message> = emptyList(),
    /**
     * The `max_tokens` of the request. It is set explicitly, or by the `model(Model)`
     * function. Otherwise the request sent with [com.xemantic.ai.anthropic.Anthropic] uses
     * the [com.xemantic.ai.anthropic.Anthropic.Config.defaultMaxTokens] which was set,
     * and any other request the max output of the predefined [Model] with the id of the [model].
     */
    @SerialName("max_tokens")
    val maxTokens: Int = knownMaxOutput(model),
    val metadata: Metadata?,
    @SerialName("stop_sequences")
    val stopSequences: List<String>?,
    val stream: Boolean?,
    val system: List<@Serializable(with = TextContentSerializer::class) Text>?,
    /**
     * Sampling parameter, rejected with HTTP 400 by the Anthropic API since
     * the version `2026-10-21`, which is the default. It can be used only with
     * [com.xemantic.ai.anthropic.Anthropic.Config.anthropicVersion] set to
     * [com.xemantic.ai.anthropic.LEGACY_ANTHROPIC_VERSION], e.g. when calling
     * an API-compatible provider.
     */
    val temperature: Double?,
    @SerialName("tool_choice")
    val toolChoice: ToolChoice?,
    val tools: List<Tool>?,
    /**
     * Sampling parameter, rejected with HTTP 400 by the Anthropic API since
     * the version `2026-10-21`, which is the default. It can be used only with
     * [com.xemantic.ai.anthropic.Anthropic.Config.anthropicVersion] set to
     * [com.xemantic.ai.anthropic.LEGACY_ANTHROPIC_VERSION], e.g. when calling
     * an API-compatible provider.
     */
    @SerialName("top_k")
    val topK: Int?,
    /**
     * Sampling parameter, rejected with HTTP 400 by the Anthropic API since
     * the version `2026-10-21`, which is the default. It can be used only with
     * [com.xemantic.ai.anthropic.Anthropic.Config.anthropicVersion] set to
     * [com.xemantic.ai.anthropic.LEGACY_ANTHROPIC_VERSION], e.g. when calling
     * an API-compatible provider.
     */
    @SerialName("top_p")
    val topP: Double?,
    val thinking: ThinkingConfig?,
    /**
     * Controls how Claude produces output for this request, serialized as
     * the `output_config` field — most notably the reasoning/output effort
     * level. Assign a prebuilt [OutputConfig], or use the
     * `outputConfig { … }` builder function. See [OutputConfig] and
     * [OutputConfig.effort] for per-model availability.
     */
    @SerialName("output_config")
    val outputConfig: OutputConfig?,
    /**
     * The JSON properties of the request not declared by the [MessageRequest],
     * written next to the declared ones, e.g. `context_management`.
     */
    val additionalProperties: Map<String, JsonElement?>? = null
) {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = toPrettyJson()

}

/**
 * Sets the model of the request, and its `max_tokens` to the [Model.maxOutput],
 * overwriting the value set before. To use another limit, set
 * the `maxTokens` after calling this function.
 */
fun MessageRequestBuilder.model(model: Model) {
    this.model = model.id
    maxTokens = model.maxOutput
}

/**
 * Adds the [messages] to the messages of the request.
 */
fun MessageRequestBuilder.messages(vararg messages: Message) {
    this.messages = this.messages.orEmpty() + messages
}

/**
 * Adds a message of the user to the messages of the request.
 */
fun MessageRequestBuilder.user(block: MessageUserBuilder.() -> Unit) {
    messages = messages.orEmpty() + Message.User(block)
}

/**
 * Adds a message of the user, consisting of the [text], to the messages of the request.
 */
fun MessageRequestBuilder.user(text: String) {
    messages = messages.orEmpty() + Message.User { content = listOf(Text(text)) }
}

/**
 * Adds a message of the assistant to the messages of the request.
 */
fun MessageRequestBuilder.assistant(block: MessageAssistantBuilder.() -> Unit) {
    messages = messages.orEmpty() + Message.Assistant(block)
}

/**
 * Adds a message of the assistant, consisting of the [text], to the messages of the request.
 */
fun MessageRequestBuilder.assistant(text: String) {
    messages = messages.orEmpty() + Message.Assistant { content = listOf(Text(text)) }
}

/**
 * Adds a mid-conversation system message to the messages of the request.
 *
 * Note: it is not the system prompt of the request, which is set
 * with the [system] function.
 */
fun MessageRequestBuilder.systemMessage(block: MessageSystemBuilder.() -> Unit) {
    messages = messages.orEmpty() + Message.System(block)
}

/**
 * Adds a mid-conversation system message, consisting of the [text],
 * to the messages of the request.
 *
 * Note: it is not the system prompt of the request, which is set
 * with the [system] function.
 */
fun MessageRequestBuilder.systemMessage(text: String) {
    messages = messages.orEmpty() + Message.System { content = listOf(Text(text)) }
}

/**
 * Sets the system prompt of the request to the [text].
 */
fun MessageRequestBuilder.system(text: String) {
    system = listOf(Text { this.text = text })
}

/**
 * Adds the [stopSequences] to the stop sequences of the request.
 */
fun MessageRequestBuilder.stopSequences(vararg stopSequences: String) {
    this.stopSequences = this.stopSequences.orEmpty() + stopSequences
}

/**
 * Builds an [OutputConfig] from [block] and assigns it, enabling the
 * idiomatic `outputConfig { effort = Effort.XHIGH }` form.
 */
fun MessageRequestBuilder.outputConfig(block: OutputConfigBuilder.() -> Unit) {
    outputConfig = OutputConfig(block)
}

/**
 * Keeps the JSON properties not declared by the [MessageRequest]
 * in its [MessageRequest.additionalProperties], and decodes the `system`
 * given as a plain string as a single [Text].
 */
object MessageRequestSerializer : AdditionalPropertiesSerializer<MessageRequest>(
    StringToTextSerializer(MessageRequest.generatedSerializer(), property = "system")
)

/**
 * A message of a conversation.
 *
 * The kind of a message is determined by the role of the entity it comes from:
 * [User], [Assistant] or [System]. A message of a role this version of
 * the SDK does not know is represented as [Unknown].
 */
@Serializable(with = MessageSerializer::class)
sealed class Message {

    /**
     * The role of the entity the message comes from, as it appears in the API,
     * e.g. `user` or `assistant`. It is fixed for every kind of message but
     * the [Unknown] one, so the kind of a message is best checked by its type.
     */
    abstract val role: String

    /**
     * The content of the message.
     */
    abstract val content: List<Content>

    /**
     * The JSON properties not declared by this type of message.
     */
    abstract val additionalProperties: Map<String, JsonElement?>?

    /**
     * A message of the user.
     */
    @Serializable(with = MessageUserSerializer::class)
    @KeepGeneratedSerializer
    @DataApi
    class User(
        override val content: List<Content> = emptyList(),
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : Message() {

        override val role: String get() = USER_ROLE

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    /**
     * A message of the assistant, e.g. the response of the model
     * appended to the conversation.
     */
    @Serializable(with = MessageAssistantSerializer::class)
    @KeepGeneratedSerializer
    @DataApi
    class Assistant(
        override val content: List<Content> = emptyList(),
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : Message() {

        override val role: String get() = ASSISTANT_ROLE

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    /**
     * A mid-conversation system message, e.g. an operator instruction, or
     * tools added to the conversation, appended to the messages instead of
     * altering the system prompt of the request.
     *
     * @property outputConfig the output configuration applied from this
     *   message on, e.g. the effort changed mid-conversation.
     */
    @Serializable(with = MessageSystemSerializer::class)
    @KeepGeneratedSerializer
    @DataApi
    class System(
        override val content: List<Content> = emptyList(),
        @SerialName("output_config")
        val outputConfig: OutputConfig? = null,
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : Message() {

        override val role: String get() = SYSTEM_ROLE

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    /**
     * A message of a role this version of the SDK does not know.
     */
    @Serializable(with = MessageUnknownSerializer::class)
    @KeepGeneratedSerializer
    @DataApi
    class Unknown(
        override val role: String,
        override val content: List<Content> = emptyList(),
        override val additionalProperties: Map<String, JsonElement?>? = null
    ) : Message() {

        // without it @DataApi would generate the data-class-like toString
        override fun toString(): String = super.toString()

    }

    override fun toString(): String = toPrettyJson()

    companion object

}

private const val USER_ROLE = "user"
private const val ASSISTANT_ROLE = "assistant"
private const val SYSTEM_ROLE = "system"

/**
 * Creates the message of the user, the most common kind of [Message].
 *
 * @param block the configuration of the message.
 */
fun Message(
    block: MessageUserBuilder.() -> Unit = {}
): Message.User = Message.User(block)

/**
 * Returns the same kind of message with the [content].
 */
internal fun Message.withContent(
    content: List<Content>
): Message = when (this) {
    is User -> copy { this.content = content }
    is Assistant -> copy { this.content = content }
    is Message.System -> copy { this.content = content }
    is Unknown -> copy { this.content = content }
}

/**
 * Serializes a [Message] as the type determined by its `role`.
 */
object MessageSerializer : KSerializer<Message> {

    @OptIn(InternalSerializationApi::class)
    override val descriptor: SerialDescriptor = buildSerialDescriptor(
        serialName = "com.xemantic.ai.anthropic.message.Message",
        kind = SerialKind.CONTEXTUAL
    )

    override fun serialize(encoder: Encoder, value: Message) {
        val output = encoder as? JsonEncoder ?: throw SerializationException(
            "Message can only be serialized with Json format"
        )
        val element = when (value) {
            is User -> output.json.encodeToJsonElement(Message.User.serializer(), value)
            is Assistant -> output.json.encodeToJsonElement(Message.Assistant.serializer(), value)
            is Message.System -> output.json.encodeToJsonElement(Message.System.serializer(), value)
            // the role is a property of such a message
            is Unknown -> output.json.encodeToJsonElement(Message.Unknown.serializer(), value)
        }
        output.encodeJsonElement(
            if (value is Unknown) element else JsonObject(
                mapOf("role" to JsonPrimitive(value.role)) + (element as JsonObject)
            )
        )
    }

    override fun deserialize(decoder: Decoder): Message {
        val input = decoder as? JsonDecoder ?: throw SerializationException(
            "Message can only be deserialized with Json format"
        )
        val tree = input.decodeJsonElement()
        val role = ((tree as? JsonObject)?.get("role") as? JsonPrimitive)?.contentOrNull
            ?: throw SerializationException("Missing 'role' attribute in element: $tree")
        val serializer = when (role) {
            USER_ROLE -> Message.User.serializer()
            ASSISTANT_ROLE -> Message.Assistant.serializer()
            SYSTEM_ROLE -> Message.System.serializer()
            else -> return input.json.decodeFromJsonElement(Message.Unknown.serializer(), tree)
        }
        // the role is a discriminator, not a property of such a message
        return input.json.decodeFromJsonElement(serializer, JsonObject(tree - "role"))
    }

}

/**
 * Keeps the JSON properties not declared by the [Message.User]
 * in its [Message.User.additionalProperties], and decodes the `content`
 * given as a plain string as a single [Text].
 */
object MessageUserSerializer : AdditionalPropertiesSerializer<Message.User>(
    StringToTextSerializer(Message.User.generatedSerializer(), property = "content")
)

/**
 * Keeps the JSON properties not declared by the [Message.Assistant]
 * in its [Message.Assistant.additionalProperties], and decodes the `content`
 * given as a plain string as a single [Text].
 */
object MessageAssistantSerializer : AdditionalPropertiesSerializer<Message.Assistant>(
    StringToTextSerializer(Message.Assistant.generatedSerializer(), property = "content")
)

/**
 * Keeps the JSON properties not declared by the [Message.System]
 * in its [Message.System.additionalProperties], and decodes the `content`
 * given as a plain string as a single [Text].
 */
object MessageSystemSerializer : AdditionalPropertiesSerializer<Message.System>(
    StringToTextSerializer(Message.System.generatedSerializer(), property = "content")
)

/**
 * Keeps the JSON properties not declared by the [Message.Unknown]
 * in its [Message.Unknown.additionalProperties], and decodes the `content`
 * given as a plain string as a single [Text].
 */
object MessageUnknownSerializer : AdditionalPropertiesSerializer<Message.Unknown>(
    StringToTextSerializer(Message.Unknown.generatedSerializer(), property = "content")
)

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
@Serializable(with = StopDetailsSerializer::class)
@KeepGeneratedSerializer
@DataApi
class StopDetails(
    val type: String,
    val category: String? = null,
    val explanation: String? = null,
    val additionalProperties: Map<String, JsonElement?>? = null
) {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = toPrettyJson()

}

/**
 * Keeps the JSON properties not declared by the [StopDetails]
 * in its [StopDetails.additionalProperties].
 */
object StopDetailsSerializer : AdditionalPropertiesSerializer<StopDetails>(
    StopDetails.generatedSerializer()
)

operator fun MutableCollection<in Message>.plusAssign(
    response: MessageResponse
) {
    this += response.asMessage()
}

operator fun MutableCollection<Message>.plusAssign(
    text: String
) {
    this += Message.User { content = listOf(Text(text)) }
}

/**
 * The response of the messages API.
 *
 * @property additionalProperties the JSON properties not declared by
 *   this class, e.g. `diagnostics` or `context_management`.
 */
@Serializable(with = MessageResponseSerializer::class)
@KeepGeneratedSerializer
@SerialName("message")
@DataApi
class MessageResponse(
    val model: String,
    val id: String,
    /**
     * The role of the response, which is always `assistant`.
     * See [asMessage] for the response as a [Message.Assistant].
     */
    val role: String = ASSISTANT_ROLE,
    val content: List<Content>, // limited to Text and ToolUse
    @SerialName("stop_reason")
    val stopReason: StopReason?,
    @SerialName("stop_sequence")
    val stopSequence: String?,
    val usage: Usage,
    @SerialName("stop_details")
    val stopDetails: StopDetails? = null,
    val additionalProperties: Map<String, JsonElement?>? = null
) : Response(type = "message") {

    fun asMessage(): Message.Assistant = Message.Assistant {
        content = this@MessageResponse.content
    }

    suspend fun useTools(
        toolbox: Toolbox
    ): Message.User {

        check(stopReason == StopReason.ToolUse) {
            "You can only use tools if the stopReason is ToolUse"
        }

        val results = content.filterIsInstance<ToolUse>().map { toolUse ->
            toolbox.use(toolUse)
        }

        return Message.User {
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

    // without it @DataApi would generate the data-class-like toString
    override fun toString() = toPrettyJson()

}

/**
 * Keeps the JSON properties not declared by the [MessageResponse]
 * in its [MessageResponse.additionalProperties].
 */
object MessageResponseSerializer : AdditionalPropertiesSerializer<MessageResponse>(
    MessageResponse.generatedSerializer()
)

fun List<Message>.addCacheBreakpoint(
    cacheControl: CacheControl? = null
): List<Message> = mapLast { message ->
    message.withContent(
        message.content.mapLast { contentElement ->
            contentElement.alterCacheControl(
                cacheControl ?: CacheControl.Ephemeral()
            )
        }
    )
}
