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

package com.xemantic.ai.anthropic.tool

import com.xemantic.ai.anthropic.cache.CacheControl
import com.xemantic.ai.anthropic.content.Content
import com.xemantic.ai.anthropic.content.Text
import com.xemantic.ai.anthropic.content.ToolResult
import com.xemantic.ai.anthropic.content.ToolUse
import com.xemantic.ai.anthropic.json.ToolSerializer
import com.xemantic.ai.anthropic.json.anthropicJson
import com.xemantic.ai.anthropic.json.toPrettyJson
import com.xemantic.json.schema.JsonSchema
import com.xemantic.json.schema.generator.JsonSchemaGenerator
import com.xemantic.json.schema.llm.ToolDefinition
import com.xemantic.json.schema.llm.toolDefinitionOf
import com.xemantic.json.schema.llm.toolNameOf
import com.xemantic.kotlin.data.api.DataApi
import com.xemantic.kotlin.data.api.json.AdditionalPropertiesSerializer
import kotlinx.serialization.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

@Serializable(with = ToolSerializer::class)
abstract class Tool {

    abstract val name: String
    abstract val description: String?
    abstract val inputSchema: JsonSchema?
    abstract val cacheControl: CacheControl?

    override fun toString(): String = toPrettyJson()

}

/**
 * A tool defined by the client.
 *
 * @property strict whether the API guarantees the input of the tool to be valid
 *   against the [inputSchema], which has to be one the strict tool use accepts,
 *   see [com.xemantic.json.schema.llm.ToolSchemaProfile.CLAUDE_STRICT].
 * @property eagerInputStreaming whether the input of the tool is streamed
 *   as it is generated, without being buffered and validated by the API.
 * @property deferLoading whether the definition of the tool is left out of
 *   the context until the tool is found by a tool search.
 * @property additionalProperties the JSON properties not declared by this class.
 */
@Serializable(with = DefaultToolSerializer::class)
@KeepGeneratedSerializer
@DataApi
class DefaultTool(
    override val name: String,
    override val description: String? = null,
    @SerialName("input_schema")
    override val inputSchema: JsonSchema? = null,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    val strict: Boolean? = null,
    @SerialName("eager_input_streaming")
    val eagerInputStreaming: Boolean? = null,
    @SerialName("defer_loading")
    val deferLoading: Boolean? = null,
    val additionalProperties: Map<String, JsonElement?>? = null
) : Tool() {

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

/**
 * Keeps the JSON properties not declared by the [DefaultTool]
 * in its [DefaultTool.additionalProperties].
 */
object DefaultToolSerializer : AdditionalPropertiesSerializer<DefaultTool>(
    DefaultTool.generatedSerializer()
)

/**
 * A tool defined by Anthropic, which this version of the SDK does not know,
 * e.g. a server tool introduced to the API after this SDK was released.
 *
 * @property type the versioned type of the tool, e.g. `advisor_20260301`.
 * @property additionalProperties the remaining JSON properties of the tool.
 */
@Serializable(with = UnknownToolSerializer::class)
@KeepGeneratedSerializer
@DataApi
class UnknownTool(
    val type: String,
    override val name: String,
    @SerialName("cache_control")
    override val cacheControl: CacheControl? = null,
    val additionalProperties: Map<String, JsonElement?>? = null
) : Tool() {

    override val description: String? get() = null

    override val inputSchema: JsonSchema? get() = null

    // without it @DataApi would generate the data-class-like toString
    override fun toString(): String = super.toString()

}

/**
 * Keeps the JSON properties not declared by the [UnknownTool]
 * in its [UnknownTool.additionalProperties].
 */
object UnknownToolSerializer : AdditionalPropertiesSerializer<UnknownTool>(
    UnknownTool.generatedSerializer()
)

/**
 * A tool defined by Anthropic, and known to this SDK.
 *
 * @param Input the type of the input the tool is used with.
 */
@Serializable
abstract class BuiltInTool<Input> : Tool() {

    /**
     * The versioned type of the tool, e.g. `bash_20250124`.
     */
    abstract val type: String

    override val description: String? get() = null

    override val inputSchema: JsonSchema? get() = null

}

/**
 * Generates the input schemas of the tools according to the [anthropicJson],
 * which decodes the input of a tool by default: a nullable property
 * is described as an optional one, instead of one admitting `null`.
 */
val toolSchemaGenerator: JsonSchemaGenerator = JsonSchemaGenerator(anthropicJson)

/**
 * Creates a tool whose input is the class [T].
 *
 * The name of the tool is the serial name of the class,
 * and its description is the `@Description` of the class,
 * see [toolDefinitionOf].
 *
 * @param name the name of the tool, replacing the one of the class.
 * @param description the description of the tool, replacing the one of the class.
 * @param generator the generator of the input schema, to be created from
 *   the `Json` decoding the input of the tool, if it is not the [anthropicJson].
 * @param builder the optional configuration of the remaining properties.
 * @throws IllegalArgumentException if the class is not a single class of its own,
 *   or if the name taken from the class has more than 64 characters.
 */
@Suppress("FunctionName")
inline fun <reified T> Tool(
    name: String? = null,
    description: String? = null,
    generator: JsonSchemaGenerator = toolSchemaGenerator,
    crossinline builder: DefaultToolBuilder.() -> Unit = {},
): DefaultTool = Tool(
    definition = generator.toolDefinitionOf<T>(name, description)
) {
    builder()
}

/**
 * Creates a tool from its [definition].
 *
 * A strict tool is defined by adapting the definition to what the strict tool use accepts:
 *
 * ```
 * val tool = Tool(
 *     toolSchemaGenerator.toolDefinitionOf<GetWeather>().adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)
 * )
 * ```
 *
 * @param definition the name, the description, the input schema and the `strict` flag of the tool.
 * @param builder the optional configuration of the remaining properties.
 */
@Suppress("FunctionName")
fun Tool(
    definition: ToolDefinition,
    builder: DefaultToolBuilder.() -> Unit = {}
): DefaultTool = DefaultTool {
    name = definition.name
    description = definition.description
    inputSchema = definition.inputSchema
    if (definition.strict) {
        strict = true
    }
    builder()
}

@Serializable
sealed class ToolChoice {

    interface ParallelControl {
        val disableParallelToolUse: Boolean?
    }

    @Serializable(with = ToolChoiceAutoSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("auto")
    @DataApi
    class Auto(
        @SerialName("disable_parallel_tool_use")
        override val disableParallelToolUse: Boolean? = null,
        val additionalProperties: Map<String, JsonElement?>? = null
    ) : ToolChoice(), ParallelControl

    @Serializable(with = ToolChoiceAnySerializer::class)
    @KeepGeneratedSerializer
    @SerialName("any")
    @DataApi
    class Any(
        @SerialName("disable_parallel_tool_use")
        override val disableParallelToolUse: Boolean? = null,
        val additionalProperties: Map<String, JsonElement?>? = null
    ) : ToolChoice(), ParallelControl

    @Serializable(with = ToolChoiceToolSerializer::class)
    @KeepGeneratedSerializer
    @SerialName("tool")
    @DataApi
    class Tool(
        val name: String,
        @SerialName("disable_parallel_tool_use")
        override val disableParallelToolUse: Boolean? = null,
        val additionalProperties: Map<String, JsonElement?>? = null
    ) : ToolChoice(), ParallelControl

    @Serializable
    @SerialName("none")
    data object None : ToolChoice()

    companion object {

        /**
         * Creates the choice of the tool of the [name].
         *
         * @param name the name of the tool.
         * @param block the optional configuration of the remaining properties.
         */
        fun Tool(
            name: String,
            block: ToolChoiceToolBuilder.() -> Unit = {}
        ): Tool = ToolChoiceToolBuilder().apply {
            this.name = name
            block()
        }.build()

        /**
         * Creates the choice of the tool named after the [T] class.
         *
         * @param block the optional configuration of the remaining properties.
         */
        inline fun <reified T> Tool(
            noinline block: ToolChoiceToolBuilder.() -> Unit = {}
        ): Tool = Tool(toolNameOf<T>(), block)

    }

}

/**
 * Keeps the JSON properties not declared by the [ToolChoice.Auto]
 * in its [ToolChoice.Auto.additionalProperties].
 */
object ToolChoiceAutoSerializer : AdditionalPropertiesSerializer<ToolChoice.Auto>(
    ToolChoice.Auto.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [ToolChoice.Any]
 * in its [ToolChoice.Any.additionalProperties].
 */
object ToolChoiceAnySerializer : AdditionalPropertiesSerializer<ToolChoice.Any>(
    ToolChoice.Any.generatedSerializer()
)

/**
 * Keeps the JSON properties not declared by the [ToolChoice.Tool]
 * in its [ToolChoice.Tool.additionalProperties].
 */
object ToolChoiceToolSerializer : AdditionalPropertiesSerializer<ToolChoice.Tool>(
    ToolChoice.Tool.generatedSerializer()
)

class Toolbox private constructor(
    val tools: List<Tool>,
    private val handlerMap: Map<String, Handler>,
    private val exceptionHandler: (Exception) -> Unit,
    private val json: Json
) {

    @PublishedApi
    internal class Handler(
        val serializer: DeserializationStrategy<Any>,
        val runner: suspend Any.() -> Any
    )

    class Builder {

        var exceptionHandler: (Exception) -> Unit = {}

        /**
         * The format decoding the input of the tools.
         * The input schemas of the tools added afterward are generated according to it.
         */
        var json: Json = anthropicJson
            set(value) {
                field = value
                generator = if (value === anthropicJson) {
                    toolSchemaGenerator
                } else {
                    JsonSchemaGenerator(value)
                }
            }

        @PublishedApi
        internal var generator: JsonSchemaGenerator = toolSchemaGenerator

        inline fun <reified T> tool(
            crossinline builder: DefaultToolBuilder.() -> Unit = {}, // TODO test builder
            name: String = generator.toolNameOf<T>(),
            noinline block: suspend T.() -> Any = { "ok" }
        ) {

            val strategy = json.serializersModule.serializer<T>()

            val tool = Tool<T>(name = name, generator = generator, builder = builder)

            @Suppress("UNCHECKED_CAST")
            toolMap[name] = ToolEntry(
                tool = tool,
                serializer = strategy as DeserializationStrategy<Any>,
                runner = block as suspend Any.() -> Any
            )
        }

        inline fun <reified T : BuiltInTool<I>, reified I> tool(
            tool: T,
            noinline block: suspend I.() -> Any = { "ok" }
        ) {

            @Suppress("UNCHECKED_CAST")
            toolMap[tool.name] = ToolEntry(
                tool = tool,
                serializer = json.serializersModule.serializer<I>() as DeserializationStrategy<Any>,
                runner = block as suspend Any.() -> Any
            )
        }

        fun build(): Toolbox = Toolbox(
            tools = toolMap.values.map { it.tool },
            handlerMap = toolMap.mapValues { [_, entry] -> entry.handler() },
            exceptionHandler = exceptionHandler,
            json = json
        )

        @PublishedApi
        internal class ToolEntry(
            val tool: Tool,
            val serializer: DeserializationStrategy<Any>,
            val runner: suspend Any.() -> Any
        ) {

            fun handler() = Handler(
                serializer = serializer,
                runner = runner
            )

        }

        @PublishedApi
        internal val toolMap = mutableMapOf<String, ToolEntry>()

    }

    /**
     * Executes the tool and returns the result.
     *
     * @return A [ToolResult] containing the outcome of executing the tool.
     */
    suspend fun use(
        toolUse: ToolUse
    ): ToolResult {

        // the tool runs before the result is built,
        // as a suspending call cannot be made from the builder block
        var content: List<Content>
        var isError: Boolean? = null

        try {

            val handler = requireNotNull(
                handlerMap[toolUse.name]
            ) {
                "No such tool in this box: ${toolUse.name}"
            }

            val input = json.decodeFromJsonElement(
                deserializer = handler.serializer,
                element = toolUse.input
            )
            val result = handler.runner.invoke(input)

            content = if (result !is Unit) {
                toContent(result)
            } else {
                // sometimes an empty tool result is causing errors
                listOf(Text("ok"))
            }

        } catch (e: Exception) {
            exceptionHandler(e)
            content = listOf(Text(e.message ?: "Unknown error occurred"))
            isError = true
        }

        return ToolResult {
            toolUseId = toolUse.id
            this.content = content
            this.isError = isError
        }
    }

    private fun toContent(
        result: Any
    ): List<Content> = when (result) {

        is Content -> listOf(result)

        is List<*> -> result.map {
            if (it == null) Text("null")
            else it as? Content ?: toText(it)
        }

        else -> listOf(toText(result))

    }

    private fun toText(result: Any) = Text(
        result as? String ?: try {
            val serializer = json.serializersModule.serializer(
                kClass = result::class,
                typeArgumentsSerializers = emptyList(),
                isNullable = false
            )
            json.encodeToString(serializer, result)
        } catch (e: SerializationException) {
            result.toString()
        }
    )

    companion object {

        @OptIn(ExperimentalContracts::class)
        operator fun invoke(block: Builder.() -> Unit): Toolbox {
            contract {
                callsInPlace(block, InvocationKind.EXACTLY_ONCE)
            }
            val builder = Builder()
            block(builder)
            return builder.build()
        }

    }

}
