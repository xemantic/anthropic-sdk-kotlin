# Migrating to 0.33

Version 0.33 changes the default API version, the authentication header, the handling of the `baseUrl` path, the default model, the `max_tokens` defaults, the `StopReason` type, the HTTP client customization and the cost model. This guide lists what needs attention when upgrading from 0.32.

## API version

The default `anthropic-version` header is now `2026-10-21` instead of `2023-06-01`. With this version the Anthropic API rejects, with HTTP 400:

- requests specifying `temperature`, `topK` or `topP`, on every model and even with the default values,
- a `Document` placed directly in an assistant message,
- a `Text` with non-empty `citations` in a user message.

See the [API migration guide](https://platform.claude.com/docs/en/api/migration-2026-10-21) for details. The responses, the streaming events and the `Usage` are not affected.

To keep the previous version, e.g. when the sampling parameters are needed, when calling Claude models older than 4.7 on Amazon Bedrock, or when calling an API-compatible provider which does not support the new version:

```kotlin
val anthropic = Anthropic {
    anthropicVersion = LEGACY_ANTHROPIC_VERSION
}
```

## Authentication header

The API key is now sent as `Authorization: Bearer <key>` instead of in the `x-api-key` header, the same as in the official SDKs. The Anthropic API accepts the key in either header, so nothing changes when calling it directly, and API-compatible providers expecting a Bearer token do not need `useAuthorizationBearerHeader = true` anymore.

The `useXApiKeyHeader` setting is removed. A proxy or a gateway which reads the key from `x-api-key` needs this header added by the provided `HttpClient`:

```kotlin
val anthropic = Anthropic {
    apiKey = gatewayKey // still required, even if the SDK does not send it
    useAuthorizationBearerHeader = false
    httpClient = HttpClient {
        defaultRequest {
            header("x-api-key", gatewayKey)
        }
    }
}
```

## Base URL

The path and the query parameters of the `baseUrl` are now preserved: `v1/messages` is appended to the whole `baseUrl`. Previously everything after the host was silently dropped and the request always went to `/v1/messages`.

| `baseUrl` | 0.32 | 0.33 |
|---|---|---|
| `https://gateway.example.com` | `https://gateway.example.com/v1/messages` | `https://gateway.example.com/v1/messages` |
| `https://gateway.example.com/anthropic` | `https://gateway.example.com/v1/messages` | `https://gateway.example.com/anthropic/v1/messages` |
| `https://gateway.example.com/v1` | `https://gateway.example.com/v1/messages` | `https://gateway.example.com/v1/v1/messages` |

If your `baseUrl` ends with `/v1`, which used to work only because the path was ignored, remove this segment. Likewise remove any other path which is not a prefix of the messages endpoint.

## Default model

`Model.DEFAULT` is now Claude Sonnet 5.5 (`claude-sonnet-5-5`) instead of Claude Sonnet 4.6. Requests relying on the default model are affected in two ways:

- The default `max_tokens` is 128000 instead of 64000.
- Claude Sonnet 5.5 rejects, with HTTP 400, requests which Claude Sonnet 4.6 accepted: forced tool use (`ToolChoice.Any`, `ToolChoice.Tool`), `ThinkingConfig.Disabled`, and, with the previous API version, non-default `temperature`, `topP` or `topK`.

To keep the previous behavior, set the model and the `max_tokens` explicitly:

```kotlin
val anthropic = Anthropic {
    defaultModel(Model.CLAUDE_SONNET_4_6)
    defaultMaxTokens = 64000
}
```

## Default `max_tokens`

`Model.CLAUDE_SONNET_4_6.maxOutput` is now 128000 instead of 64000, so code which already used this model without specifying `maxTokens` sends `max_tokens: 128000`. Set `defaultMaxTokens = 64000`, as above, to keep the previous value.

A `defaultMaxTokens` set explicitly now always applies to requests which do not specify `maxTokens`. Previously it was replaced by the max output of the model, if the model was specified as a `Model`: by `defaultModel(Model)` called after setting `defaultMaxTokens`, or by `model(Model)` in a request. Accordingly, `model(Model)` in a request no longer overwrites a `maxTokens` set before it.

When `defaultModel` is set to a model id string, `defaultMaxTokens` no longer follows `Model.DEFAULT`: unless set explicitly, it is the max output of the predefined `Model` with this id, or 64000 if the id is not known to the SDK. The same applies to a request which changes the `model` without specifying `maxTokens`.

## Stop reason

`StopReason` is now a sealed class instead of an enum, so that a stop reason introduced by the API, or returned by an API-compatible provider, is preserved as `StopReason.Unknown` instead of failing the whole response with a `SerializationException`.

| 0.32 | 0.33 |
|---|---|
| `StopReason.END_TURN` | `StopReason.EndTurn` |
| `StopReason.MAX_TOKENS` | `StopReason.MaxTokens` |
| `StopReason.STOP_SEQUENCE` | `StopReason.StopSequence` |
| `StopReason.TOOL_USE` | `StopReason.ToolUse` |

The stop reasons which 0.32 could not parse are added as `StopReason.PauseTurn`, `StopReason.Refusal` and `StopReason.ModelContextWindowExceeded`.

A `when` over the `StopReason` needs a branch for `is StopReason.Unknown`, or an `else`. The API value is available as `stopReason.value`. The `stopReason` of the `Event.MessageDelta.Delta` is now nullable.

## HTTP client

| 0.32 | 0.33 |
|---|---|
| `httpClientConfig = { ... }` | `httpClient = HttpClient { ... }` (`httpClientConfig` still works, but is deprecated) |
| `logHttp = true` | `logLevel = LogLevel.ALL` (`logHttp` is removed) |

The settings of the provided `HttpClient` take precedence over the SDK defaults, see [Customizing the HTTP client](../README.md#customizing-the-http-client).

An error response which is not an Anthropic API error, e.g. an HTML page returned by a gateway, is now reported as an `AnthropicApiException` with the HTTP status code, the `error.type` equal to `UNRECOGNIZED_ERROR_TYPE` and the response body as the `error.message`, instead of a JSON parsing exception.

Errors of `messages.stream` which persist after the retries (HTTP 429 and 5xx) are now reported as an `AnthropicApiException`, the same as for `messages.create`, instead of the `SSEClientException` of ktor.

The `Authorization` and `x-api-key` headers are no longer written to the HTTP log, also by the `Logging` plugin of the provided `HttpClient`.

A `ContentNegotiation` plugin installed in the provided `HttpClient` no longer affects the requests and the responses of the Anthropic API, and `expectSuccess = true` no longer replaces the `AnthropicApiException` with the exceptions of ktor.

## Cost model

| 0.32 | 0.33 |
|---|---|
| `model.cost` | `model.pricing` |
| `response.usage * model.cost` | `model.costOf(response.usage)` |
| `Cost { ... }` used as model rates | `Rates { ... }`, or `AnthropicPricing(standardRates = Rates { ... })` |
| `usage1 + usage2`, `Usage.ZERO` | `usage1.toCounts() + usage2.toCounts()`, `UsageCounts.ZERO` |
| `CostCollector` | a `CostWithUsage` accumulator, see the [Cost aggregation guide](cost_aggregation.md) |
| `CostWithUsage.usage: Usage` | `CostWithUsage.usage: UsageCounts` |

`Usage` cannot be summed anymore, because the price depends on the attributes of a single request (fast mode, prompt length, data residency, batch processing). Price each response first, then sum the `Cost`.

The JSON format of `CostWithUsage` changed together with the type of its `usage`: `CostWithUsage` JSON written by 0.32 cannot be read by 0.33.
