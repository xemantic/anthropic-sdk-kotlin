/*
 * Copyright 2026 Xemantic contributors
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

import com.xemantic.ai.anthropic.message.Message
import com.xemantic.ai.anthropic.message.MessageAssistantBuilder
import com.xemantic.ai.anthropic.message.MessageRequest
import com.xemantic.ai.anthropic.message.MessageRequestBuilder
import com.xemantic.ai.anthropic.message.user
import com.xemantic.ai.anthropic.message.MessageSystemBuilder
import com.xemantic.ai.anthropic.message.MessageUnknownBuilder
import com.xemantic.ai.anthropic.message.MessageUserBuilder

// The + operators of all the builders are top-level functions with a context parameter,
// declared in this single file, and not members of the builders. A + used in a nested
// builder block resolves to the innermost builder only if all the candidates come from
// the same scope: a member of an enclosing builder, or a function imported with a higher
// priority, would be selected first, only to be rejected by the DSL marker.

/**
 * Adds this message to the messages of the [MessageRequest] being built.
 */
context(builder: MessageRequestBuilder)
operator fun Message.unaryPlus() {
    builder.messages = builder.messages.orEmpty() + this
}

/**
 * Adds these messages to the messages of the [MessageRequest] being built.
 */
context(builder: MessageRequestBuilder)
operator fun List<Message>.unaryPlus() {
    builder.messages = builder.messages.orEmpty() + this
}

/**
 * Adds a message of the user, consisting of this text, to the messages
 * of the [MessageRequest] being built.
 */
context(builder: MessageRequestBuilder)
operator fun String.unaryPlus() {
    builder.user(this)
}

/**
 * Adds this text to the content of the [Message.User] being built.
 */
context(builder: MessageUserBuilder)
operator fun String.unaryPlus() {
    builder.content = builder.content.orEmpty() + Text(this)
}

/**
 * Adds this content to the content of the [Message.User] being built.
 */
context(builder: MessageUserBuilder)
operator fun Content.unaryPlus() {
    builder.content = builder.content.orEmpty() + this
}

/**
 * Adds these content elements to the content of the [Message.User] being built.
 */
context(builder: MessageUserBuilder)
operator fun Collection<Content>.unaryPlus() {
    builder.content = builder.content.orEmpty() + this
}

/**
 * Adds this text to the content of the [Message.Assistant] being built.
 */
context(builder: MessageAssistantBuilder)
operator fun String.unaryPlus() {
    builder.content = builder.content.orEmpty() + Text(this)
}

/**
 * Adds this content to the content of the [Message.Assistant] being built.
 */
context(builder: MessageAssistantBuilder)
operator fun Content.unaryPlus() {
    builder.content = builder.content.orEmpty() + this
}

/**
 * Adds these content elements to the content of the [Message.Assistant] being built.
 */
context(builder: MessageAssistantBuilder)
operator fun Collection<Content>.unaryPlus() {
    builder.content = builder.content.orEmpty() + this
}

/**
 * Adds this text to the content of the [Message.System] being built.
 */
context(builder: MessageSystemBuilder)
operator fun String.unaryPlus() {
    builder.content = builder.content.orEmpty() + Text(this)
}

/**
 * Adds this content to the content of the [Message.System] being built.
 */
context(builder: MessageSystemBuilder)
operator fun Content.unaryPlus() {
    builder.content = builder.content.orEmpty() + this
}

/**
 * Adds these content elements to the content of the [Message.System] being built.
 */
context(builder: MessageSystemBuilder)
operator fun Collection<Content>.unaryPlus() {
    builder.content = builder.content.orEmpty() + this
}

/**
 * Adds this text to the content of the [Message.Unknown] being built.
 */
context(builder: MessageUnknownBuilder)
operator fun String.unaryPlus() {
    builder.content = builder.content.orEmpty() + Text(this)
}

/**
 * Adds this content to the content of the [Message.Unknown] being built.
 */
context(builder: MessageUnknownBuilder)
operator fun Content.unaryPlus() {
    builder.content = builder.content.orEmpty() + this
}

/**
 * Adds these content elements to the content of the [Message.Unknown] being built.
 */
context(builder: MessageUnknownBuilder)
operator fun Collection<Content>.unaryPlus() {
    builder.content = builder.content.orEmpty() + this
}

/**
 * Adds this text to the content of the [ToolResult] being built.
 */
context(builder: ToolResultBuilder)
operator fun String.unaryPlus() {
    builder.content = builder.content.orEmpty() + Text(this)
}

/**
 * Adds this content to the content of the [ToolResult] being built.
 */
context(builder: ToolResultBuilder)
operator fun Content.unaryPlus() {
    builder.content = builder.content.orEmpty() + this
}

/**
 * Adds these content elements to the content of the [ToolResult] being built.
 */
context(builder: ToolResultBuilder)
operator fun Collection<Content>.unaryPlus() {
    builder.content = builder.content.orEmpty() + this
}
