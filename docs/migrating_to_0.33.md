# Migrating to 0.33

Version 0.33 changes the default API version, the authentication header, the default model, the HTTP client customization and the cost model. This guide lists what needs attention when upgrading from 0.32.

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
    useAuthorizationBearerHeader = false
    httpClient = HttpClient {
        defaultRequest {
            header("x-api-key", gatewayKey)
        }
    }
}
```

## Default model

`Model.DEFAULT` is now Claude Sonnet 5.5 (`claude-sonnet-5-5`) instead of Claude Sonnet 4.6. Requests relying on the default model are affected in two ways:

- The default `max_tokens` is 128000 instead of 64000.
- Claude Sonnet 5.5 rejects, with HTTP 400, requests which Claude Sonnet 4.6 accepted: forced tool use (`ToolChoice.Any`, `ToolChoice.Tool`), `ThinkingConfig.Disabled`, and, with the previous API version, non-default `temperature`, `topP` or `topK`.

To keep the previous behavior, set the model explicitly:

```kotlin
val anthropic = Anthropic {
    defaultModel(Model.CLAUDE_SONNET_4_6)
}
```

When `defaultModel` is set to a model id string, `defaultMaxTokens` no longer follows `Model.DEFAULT`: it is 64000 unless set explicitly.

## HTTP client

| 0.32 | 0.33 |
|---|---|
| `httpClientConfig = { ... }` | `httpClient = HttpClient { ... }` (`httpClientConfig` still works, but is deprecated) |
| `logHttp = true` | `logLevel = LogLevel.ALL` (`logHttp` is removed) |

The settings of the provided `HttpClient` take precedence over the SDK defaults, see [Customizing the HTTP client](../README.md#customizing-the-http-client).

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
