# Cost aggregation

The SDK does not aggregate usage or compute cost during a request. Each `MessageResponse` carries the API-reported `Usage`; turning that into a `Cost` and accumulating across calls is the caller's responsibility.

## Computing per-response cost

Pick the [`Model`](../src/commonMain/kotlin/Models.kt) you intend to use and ask it for the cost of the response's `usage`:

```kotlin
val haiku = Model.CLAUDE_HAIKU_4_5_20251001
val response = anthropic.messages.create {
    model(haiku)
    +"Hello, Claude"
}
val cost = haiku.costOf(response.usage)
println(cost)
```

> [!NOTE]
> `Cost` exposes per-bucket `Money` (input, output, cache 5m/1h write, cache read, web search requests) and a `total`.

`Model.costOf(usage)` selects the rates from what the API reported for that request: fast mode (`usage.speed`), prompt length for models priced in tiers (e.g. Claude Haiku 5.5 above 100,000 prompt tokens), US data residency (`usage.inferenceGeo`, 1.1x) and batch processing (`usage.serviceTier`, 0.5x). These are attributes of a single request and are not preserved when `Usage` instances are summed, so always price each response first and aggregate the resulting `Cost`. This is also why `Usage` itself cannot be summed. Multiplying `Rates * Usage` directly applies those rates as they are.

If the usage reports fast mode and the model has no fast mode rates, `costOf` throws a `MissingRatesException` (an `IllegalArgumentException`) instead of under-reporting the cost with the standard rates. The response itself is not affected, so catch this exception if the cost calculation must not interrupt your flow. This applies to usage recorded on models which no longer offer fast mode (e.g. Claude Opus 4.8) — price it with a `Model` copy whose `AnthropicPricing` specifies the `fastRates` you were charged.

Rates and amounts are separate types: a `Model` carries `Rates` (price per token, price per web search request), and `Rates * Usage` gives a `Cost` (the amount billed). Only `Cost` can be summed and has a `total`.

For a model that isn't predefined as a constant in `Model.Companion`, construct a `Model(...)` instance directly with its id, context window, and pricing, and use it the same way.

## Pricing of other providers

How a response is priced is decided by the `Pricing` of the `Model`. The predefined models use `AnthropicPricing`, which implements the rules described above. For a model of another provider, served through an Anthropic-compatible API, `Rates` are a `Pricing` themselves — the same rates applied to every response, without any Anthropic-specific modifiers:

```kotlin
val model = Model(
    id = "other-provider-model",
    contextWindow = 256000,
    maxOutput = 32000,
    messageBatchesApi = false,
    pricing = Rates {
        inputTokens = "0.60".dollarsPerMillion
        outputTokens = "2.50".dollarsPerMillion
        cache5mCreationInputTokens = "0.60".dollarsPerMillion
        cache1hCreationInputTokens = "0.60".dollarsPerMillion
        cacheReadInputTokens = "0.15".dollarsPerMillion
        webSearchRequests = Money.ZERO
    }
)
```

> [!IMPORTANT]
> Only `inputTokens` and `outputTokens` are required in `Rates { }`. The remaining rates default to Anthropic's: 1.25x (5m) and 2x (1h) of the input rate for cache writes, 0.1x for cache reads, and $0.01 per web search request. Specify all of them for another provider.

If the provider charges by rules of its own, or reports `Usage` differently (e.g. cached tokens included in `input_tokens`), implement `Pricing`:

```kotlin
val rates = Rates {
    inputTokens = "0.60".dollarsPerMillion
    outputTokens = "2.50".dollarsPerMillion
    cacheReadInputTokens = "0.15".dollarsPerMillion
}

val pricing = Pricing { usage ->
    val cached = usage.cacheReadInputTokens ?: 0
    Cost {
        inputTokens = rates.inputTokens * (usage.inputTokens - cached)
        outputTokens = rates.outputTokens * usage.outputTokens
        cacheReadInputTokens = rates.cacheReadInputTokens * cached
    }
}
```

## Aggregating across calls

When you also need to track token counts alongside cost — for reporting or auditing — pair them with `CostWithUsage` and accumulate with `+=`:

```kotlin
val anthropic = Anthropic()
val model = Model.CLAUDE_HAIKU_4_5_20251001
var costWithUsage = CostWithUsage.ZERO

repeat(3) {
    val response = anthropic.messages.create {
        model(model)
        +"Tell me a one-sentence joke."
    }
    costWithUsage += response.usage.pricedBy(model)
}

println(costWithUsage) // total counts + total cost
```

`Usage.pricedBy(model)` returns a `CostWithUsage` carrying both the per-response cost and the `UsageCounts` of the response: token and request counts in the same categories as `Cost`. Unlike `Usage`, `UsageCounts` can be summed, and it deliberately cannot be priced. If you only need the counts, use `usage.toCounts()`.

## Aggregating in scopes

Because aggregation is not global, you can scope it however you need:

```kotlin
class Conversation(
    private val anthropic: Anthropic,
    private val model: Model
) {

    var costWithUsage = CostWithUsage.ZERO
        private set

    suspend fun ask(prompt: String): String {
        val response = anthropic.messages.create {
            model(this@Conversation.model)
            +prompt
        }
        costWithUsage += response.usage.pricedBy(model)
        return response.text.orEmpty()
    }
}
```

A separate accumulator per conversation, request handler, or tenant gives you isolated totals without any cross-talk.

## Sharing across coroutines

A `var costWithUsage` is fine for sequential code within a single coroutine, but it is not safe to share across concurrent producers. When several coroutines need to contribute to the same total, keep it in a `MutableStateFlow` from `kotlinx.coroutines`, and accumulate with its atomic `update`:

```kotlin
val costs = MutableStateFlow(CostWithUsage.ZERO)

coroutineScope {
    repeat(3) {
        launch {
            val response = anthropic.messages.create { +"Hi" }
            costs.update { it + response.usage.pricedBy(model) }
        }
    }
}

println(costs.value)
```

Being a `StateFlow`, the total can also be observed, e.g. to display the running cost in a UI:

```kotlin
costs.collect { println("So far: $${it.cost.total}") }
```

## Reporting

To produce a human-readable breakdown, use [`costReport`](../src/commonMain/kotlin/cost/CostReporting.kt), which renders a Markdown-style table comparing a single request against a running total:

```kotlin
val response = anthropic.messages.create { +"Hi" }
val requestCost = response.usage.pricedBy(model)
costWithUsage += requestCost

println(
    costReport(
        stats = requestCost,
        totalStats = costWithUsage
    )
)
```

## Streaming

`Flow<Event>.toMessageResponse()` consumes the stream and returns a `MessageResponse` whose `usage` carries the full final breakdown (input, output, cache, server tool counts) — same shape as a non-streaming response. So the streaming case collapses to the non-streaming pattern:

```kotlin
val haiku = Model.CLAUDE_HAIKU_4_5_20251001
val response = anthropic.messages
    .stream {
        model(haiku)
        +"Write me a haiku."
    }
    .toMessageResponse()
costWithUsage += response.usage.pricedBy(haiku)
```

If you need to react to events as they arrive (for token-by-token UI updates) and still want the final usage, tap the flow with `onEach { ... }` before calling `toMessageResponse()`.