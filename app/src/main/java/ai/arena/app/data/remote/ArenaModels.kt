package ai.arena.app.data.remote

import ai.arena.app.model.ArenaModel

/**
 * Curated catalog of Arena models. The app merges this with the live list
 * returned by GET /v1/models when a valid API key is present.
 */
object ArenaModels {
    val list: List<ArenaModel> = listOf(
        ArenaModel("arena-auto", "Arena Auto", "Arena", "Router: picks the best model for your task.", false),
        // Anthropic
        ArenaModel("claude-opus-5-6", "Claude Opus 5.6", "Anthropic"),
        ArenaModel("claude-opus-5-5", "Claude Opus 5.5", "Anthropic"),
        ArenaModel("claude-fable-5-2", "Claude Fable 5.2", "Anthropic"),
        ArenaModel("claude-fable-5-1", "Claude Fable 5.1", "Anthropic"),
        ArenaModel("claude-sonnet-5-5", "Claude Sonnet 5.5", "Anthropic"),
        // OpenAI
        ArenaModel("gpt-6-3-astra", "GPT-6.3 Astra", "OpenAI"),
        ArenaModel("gpt-6-2-astra", "GPT-6.2 Astra", "OpenAI"),
        ArenaModel("gpt-6-2-sol", "GPT-6.2 Sol", "OpenAI"),
        ArenaModel("gpt-6-1-mini", "GPT-6.1 Mini", "OpenAI"),
        // Google
        ArenaModel("gemini-helium", "Gemini Helium", "Google"),
        ArenaModel("gemini-4-neon", "Gemini 4 Neon", "Google"),
        ArenaModel("gemini-4-hydrogen", "Gemini 4 Hydrogen", "Google"),
        ArenaModel("gemini-4-carbon", "Gemini 4 Carbon", "Google"),
        // Meta
        ArenaModel("llama-4-maverick", "Llama 4 Maverick", "Meta"),
        ArenaModel("llama-4-scout", "Llama 4 Scout", "Meta"),
        // DeepSeek
        ArenaModel("deepseek-r2", "DeepSeek R2", "DeepSeek"),
        ArenaModel("deepseek-v3-2", "DeepSeek V3.2", "DeepSeek"),
        // Moonshot / Kimi
        ArenaModel("kimi-k3-2-flash", "Kimi K3.2 Flash", "Moonshot"),
        ArenaModel("kimi-k3-2", "Kimi K3.2", "Moonshot"),
        // Z.ai / GLM
        ArenaModel("glm-5-2", "GLM 5.2", "Z.ai"),
        ArenaModel("glm-5-2-air", "GLM 5.2 Air", "Z.ai"),
        // xAI
        ArenaModel("grok-4-5", "Grok 4.5", "xAI"),
        ArenaModel("grok-4-1", "Grok 4.1", "xAI"),
        // Mistral
        ArenaModel("mistral-large-3", "Mistral Large 3", "Mistral"),
        ArenaModel("mistral-5-flash", "Mistral 5 Flash", "Mistral"),
        // Qwen
        ArenaModel("qwen-3-5-max", "Qwen 3.5 Max", "Alibaba"),
        ArenaModel("qwen-3-coder", "Qwen 3 Coder", "Alibaba"),
        // Image models
        ArenaModel("arena-image", "Arena Image", "Arena", "Text-to-image generation.", canImage = true),
        ArenaModel("seedream-3-0", "SeeDream 3.0", "ByteDance", "Image generation.", canImage = true),
    )

    fun byId(id: String): ArenaModel? = list.firstOrNull { it.id == id }
}
