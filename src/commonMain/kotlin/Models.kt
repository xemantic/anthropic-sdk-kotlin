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

package com.xemantic.ai.anthropic

import com.xemantic.ai.anthropic.cost.Cost
import com.xemantic.ai.anthropic.cost.AnthropicPricing
import com.xemantic.ai.anthropic.cost.LongContextRates
import com.xemantic.ai.anthropic.cost.Pricing
import com.xemantic.ai.anthropic.cost.Rates
import com.xemantic.ai.anthropic.usage.Usage
import com.xemantic.ai.money.Money
import com.xemantic.ai.money.Ratio
import com.xemantic.kotlin.data.api.DataApi
import kotlin.jvm.JvmField

val ANTHROPIC_TOKEN_COST_RATIO = Money.Ratio("0.000001")

val String.dollarsPerMillion: Money get() = Money(this) * ANTHROPIC_TOKEN_COST_RATIO

/**
 * The model used by the API.
 * E.g., Claude LLM `sonnet`, `opus`, `haiku` family.
 *
 * Predefined models supported by Anthropic API are exposed as
 * constants in the [companion object][Companion]. It could include
 * Vertex AI (Google Cloud), or Bedrock (AWS) models in the future.
 */
@DataApi
class Model(
    val id: String,
    val contextWindow: Int,
    val maxOutput: Int,
    val messageBatchesApi: Boolean,
    /**
     * The way the provider charges for this model:
     * [AnthropicPricing] for the models of the Anthropic API,
     * or just [Rates], if the same rates apply to every response.
     * Use [costOf] to calculate the cost of a particular response.
     */
    val pricing: Pricing,
    val deprecated: Boolean = false,
    val cacheMinTokens: Int = 1024
) {

    /**
     * Calculates the cost of a single response, according to the [pricing].
     *
     * The price can depend on the attributes of a single request reported
     * in the [usage], therefore the cost has to be calculated per response.
     */
    fun costOf(usage: Usage): Cost = pricing.costOf(usage)

    @Suppress("unused")
    companion object {

        @JvmField
        val CLAUDE_FABLE_5_2 = Model {
            id = "claude-fable-5-2"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "8".dollarsPerMillion
                    outputTokens = "40".dollarsPerMillion
                    cacheReadInputTokens = "0.20".dollarsPerMillion
                }
                fastRates = Rates {
                    inputTokens = "16".dollarsPerMillion
                    outputTokens = "80".dollarsPerMillion
                    cacheReadInputTokens = "0.40".dollarsPerMillion
                }
            }
            cacheMinTokens = 512
        }

        /**
         * The same model as Claude Fable 5.2, available to verified organizations only.
         */
        @JvmField
        val CLAUDE_MYTHOS_5_2 = Model {
            id = "claude-mythos-5-2"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "8".dollarsPerMillion
                    outputTokens = "40".dollarsPerMillion
                    cacheReadInputTokens = "0.20".dollarsPerMillion
                }
                fastRates = Rates {
                    inputTokens = "16".dollarsPerMillion
                    outputTokens = "80".dollarsPerMillion
                    cacheReadInputTokens = "0.40".dollarsPerMillion
                }
            }
            cacheMinTokens = 512
        }

        @JvmField
        val CLAUDE_FABLE_5_1 = Model {
            id = "claude-fable-5-1"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "10".dollarsPerMillion
                    outputTokens = "50".dollarsPerMillion
                    cacheReadInputTokens = "0.25".dollarsPerMillion
                }
            }
            cacheMinTokens = 512
        }

        /**
         * The same model as Claude Fable 5.1, available to verified organizations only.
         */
        @JvmField
        val CLAUDE_MYTHOS_5_1 = Model {
            id = "claude-mythos-5-1"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "10".dollarsPerMillion
                    outputTokens = "50".dollarsPerMillion
                    cacheReadInputTokens = "0.25".dollarsPerMillion
                }
            }
            cacheMinTokens = 512
        }

        @JvmField
        val CLAUDE_FABLE_5 = Model {
            id = "claude-fable-5"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "10".dollarsPerMillion
                    outputTokens = "50".dollarsPerMillion
                }
            }
            cacheMinTokens = 512
        }

        /**
         * The same model as Claude Fable 5, available to verified organizations only.
         */
        @JvmField
        val CLAUDE_MYTHOS_5 = Model {
            id = "claude-mythos-5"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "10".dollarsPerMillion
                    outputTokens = "50".dollarsPerMillion
                }
            }
            cacheMinTokens = 512
        }

        @JvmField
        val CLAUDE_OPUS_5_5 = Model {
            id = "claude-opus-5-5"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "4".dollarsPerMillion
                    outputTokens = "20".dollarsPerMillion
                    cacheReadInputTokens = "0.20".dollarsPerMillion
                }
                fastRates = Rates {
                    inputTokens = "8".dollarsPerMillion
                    outputTokens = "40".dollarsPerMillion
                    cacheReadInputTokens = "0.40".dollarsPerMillion
                }
            }
            cacheMinTokens = 512
        }

        @JvmField
        val CLAUDE_OPUS_5 = Model {
            id = "claude-opus-5"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "5".dollarsPerMillion
                    outputTokens = "25".dollarsPerMillion
                }
                fastRates = Rates {
                    inputTokens = "10".dollarsPerMillion
                    outputTokens = "50".dollarsPerMillion
                }
            }
            cacheMinTokens = 512
        }

        @JvmField
        val CLAUDE_SONNET_5_5 = Model {
            id = "claude-sonnet-5-5"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "2".dollarsPerMillion
                    outputTokens = "10".dollarsPerMillion
                    cacheReadInputTokens = "0.10".dollarsPerMillion
                }
            }
            cacheMinTokens = 512
        }

        @JvmField
        val CLAUDE_SONNET_5 = Model {
            id = "claude-sonnet-5"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "2".dollarsPerMillion
                    outputTokens = "10".dollarsPerMillion
                }
            }
            cacheMinTokens = 1024
        }

        @JvmField
        val CLAUDE_HAIKU_5_5 = Model {
            id = "claude-haiku-5-5"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "0.10".dollarsPerMillion
                    outputTokens = "0.50".dollarsPerMillion
                }
                longContextRates = AnthropicPricing.LongContextRates {
                    aboveTokens = 100000
                    rates = Rates {
                        inputTokens = "0.50".dollarsPerMillion
                        outputTokens = "2.50".dollarsPerMillion
                    }
                }
            }
            cacheMinTokens = 512
        }

        @JvmField
        val CLAUDE_OPUS_4_8 = Model {
            id = "claude-opus-4-8"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "5".dollarsPerMillion
                    outputTokens = "25".dollarsPerMillion
                }
            }
            cacheMinTokens = 1024
        }

        @JvmField
        val CLAUDE_OPUS_4_7 = Model {
            id = "claude-opus-4-7"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "5".dollarsPerMillion
                    outputTokens = "25".dollarsPerMillion
                }
            }
            cacheMinTokens = 2048
        }

        @JvmField
        val CLAUDE_SONNET_4_6 = Model {
            id = "claude-sonnet-4-6"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "3".dollarsPerMillion
                    outputTokens = "15".dollarsPerMillion
                }
            }
            cacheMinTokens = 1024
        }

        @JvmField
        val CLAUDE_SONNET_4_5_20250929 = Model {
            id = "claude-sonnet-4-5-20250929"
            contextWindow = 200000
            maxOutput = 64000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "3".dollarsPerMillion
                    outputTokens = "15".dollarsPerMillion
                }
            }
            deprecated = true
            cacheMinTokens = 1024
        }

        @JvmField
        val CLAUDE_OPUS_4_6 = Model {
            id = "claude-opus-4-6"
            contextWindow = 1000000
            maxOutput = 128000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "5".dollarsPerMillion
                    outputTokens = "25".dollarsPerMillion
                }
            }
            cacheMinTokens = 4096
        }

        @JvmField
        val CLAUDE_OPUS_4_5_20251101 = Model {
            id = "claude-opus-4-5-20251101"
            contextWindow = 200000
            maxOutput = 64000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "5".dollarsPerMillion
                    outputTokens = "25".dollarsPerMillion
                }
            }
            deprecated = true
            cacheMinTokens = 4096
        }

        @JvmField
        val CLAUDE_OPUS_4_1_20250805 = Model {
            id = "claude-opus-4-1-20250805"
            contextWindow = 200000
            maxOutput = 32000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "15".dollarsPerMillion
                    outputTokens = "75".dollarsPerMillion
                }
            }
            deprecated = true
            cacheMinTokens = 1024
        }

        @JvmField
        val CLAUDE_OPUS_4_20250514 = Model {
            id = "claude-opus-4-20250514"
            contextWindow = 200000
            maxOutput = 32000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "15".dollarsPerMillion
                    outputTokens = "75".dollarsPerMillion
                }
            }
            deprecated = true
            cacheMinTokens = 1024
        }

        @JvmField
        val CLAUDE_SONNET_4_20250514 = Model {
            id = "claude-sonnet-4-20250514"
            contextWindow = 200000
            maxOutput = 64000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "3".dollarsPerMillion
                    outputTokens = "15".dollarsPerMillion
                }
            }
            deprecated = true
            cacheMinTokens = 1024
        }

        @JvmField
        val CLAUDE_3_7_SONNET_20250219 = Model {
            id = "claude-3-7-sonnet-20250219"
            contextWindow = 200000
            maxOutput = 64000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "3".dollarsPerMillion
                    outputTokens = "15".dollarsPerMillion
                }
            }
            deprecated = true
            cacheMinTokens = 1024
        }

        @JvmField
        val CLAUDE_HAIKU_4_5_20251001 = Model {
            id = "claude-haiku-4-5-20251001"
            contextWindow = 200000
            maxOutput = 64000
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "1".dollarsPerMillion
                    outputTokens = "5".dollarsPerMillion
                }
            }
            cacheMinTokens = 4096
        }

        @JvmField
        val CLAUDE_3_5_HAIKU_20241022 = Model {
            id = "claude-3-5-haiku-20241022"
            contextWindow = 200000
            maxOutput = 8192
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "0.80".dollarsPerMillion
                    outputTokens = "4".dollarsPerMillion
                }
            }
            deprecated = true
            cacheMinTokens = 2048
        }

        @JvmField
        val CLAUDE_3_5_SONNET_20241022 = Model {
            id = "claude-3-5-sonnet-20241022"
            contextWindow = 200000
            maxOutput = 8192
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "3".dollarsPerMillion
                    outputTokens = "15".dollarsPerMillion
                }
            }
            deprecated = true
            cacheMinTokens = 1024
        }

        @JvmField
        val CLAUDE_3_5_SONNET_20240620 = Model {
            id = "claude-3-5-sonnet-20240620"
            contextWindow = 200000
            maxOutput = 8192
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "3".dollarsPerMillion
                    outputTokens = "15".dollarsPerMillion
                }
            }
            deprecated = true
            cacheMinTokens = 1024
        }

        @JvmField
        val CLAUDE_3_OPUS_20240229 = Model {
            id = "claude-3-opus-20240229"
            contextWindow = 200000
            maxOutput = 4096
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "15".dollarsPerMillion
                    outputTokens = "75".dollarsPerMillion
                }
            }
            deprecated = true
            cacheMinTokens = 1024
        }

        @JvmField
        val CLAUDE_3_HAIKU_20240307 = Model {
            id = "claude-3-haiku-20240307"
            contextWindow = 200000
            maxOutput = 4096
            messageBatchesApi = true
            pricing = AnthropicPricing {
                standardRates = Rates {
                    inputTokens = "0.25".dollarsPerMillion
                    outputTokens = "1.25".dollarsPerMillion
                }
            }
            deprecated = true
            cacheMinTokens = 2048
        }

        // has to list every model defined above
        private val predefined: Map<String, Model> by lazy {
            listOf(
                CLAUDE_FABLE_5_2,
                CLAUDE_MYTHOS_5_2,
                CLAUDE_FABLE_5_1,
                CLAUDE_MYTHOS_5_1,
                CLAUDE_FABLE_5,
                CLAUDE_MYTHOS_5,
                CLAUDE_OPUS_5_5,
                CLAUDE_OPUS_5,
                CLAUDE_SONNET_5_5,
                CLAUDE_SONNET_5,
                CLAUDE_HAIKU_5_5,
                CLAUDE_OPUS_4_8,
                CLAUDE_OPUS_4_7,
                CLAUDE_SONNET_4_6,
                CLAUDE_SONNET_4_5_20250929,
                CLAUDE_OPUS_4_6,
                CLAUDE_OPUS_4_5_20251101,
                CLAUDE_OPUS_4_1_20250805,
                CLAUDE_OPUS_4_20250514,
                CLAUDE_SONNET_4_20250514,
                CLAUDE_3_7_SONNET_20250219,
                CLAUDE_HAIKU_4_5_20251001,
                CLAUDE_3_5_HAIKU_20241022,
                CLAUDE_3_5_SONNET_20241022,
                CLAUDE_3_5_SONNET_20240620,
                CLAUDE_3_OPUS_20240229,
                CLAUDE_3_HAIKU_20240307
            ).associateBy { it.id }
        }

        /**
         * Returns the predefined model with the specified [id],
         * or `null` if there is no such a model.
         */
        internal fun predefined(id: String): Model? = predefined[id]

    }

}