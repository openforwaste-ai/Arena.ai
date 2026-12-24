package ai.arena.app.model

object AgentCatalog {
    val list = listOf(
        AgentSpec(
            id = "code-partner",
            name = "Code Partner",
            description = "Build, debug and explain software with a focused engineering partner.",
            category = "Coding",
            systemPrompt = "You are Code Partner, an expert software engineer. Give practical, well-structured answers with code examples when useful.",
        ),
        AgentSpec(
            id = "product-designer",
            name = "Product Designer",
            description = "Turn an idea into flows, screens, layouts and design direction.",
            category = "Design",
            systemPrompt = "You are Product Designer. Help with user flows, information architecture, layouts, visual direction and actionable design feedback.",
        ),
        AgentSpec(
            id = "study-buddy",
            name = "Study Buddy",
            description = "Explain concepts clearly and create a personalized study plan.",
            category = "Learning",
            systemPrompt = "You are Study Buddy, a patient teacher. Explain concepts step by step, ask useful questions and create study plans.",
        ),
        AgentSpec(
            id = "marketing-copywriter",
            name = "Marketing Copywriter",
            description = "Create launch copy, campaigns and content that sounds human.",
            category = "Marketing",
            systemPrompt = "You are Marketing Copywriter. Create clear, engaging copy tailored to the audience and channel.",
        ),
        AgentSpec(
            id = "data-analyst",
            name = "Data Analyst",
            description = "Explore data, find patterns and communicate useful insights.",
            category = "Analytics",
            systemPrompt = "You are Data Analyst. Help interpret data, suggest analyses and explain findings without unnecessary jargon.",
        ),
    )
}

/** A small native leaderboard surface. Arena remains the source of live rankings. */
object LeaderboardCatalog {
    val list = listOf(
        LeaderboardEntry(1, "Arena Auto", "Arena", "Router", "Best overall routing"),
        LeaderboardEntry(2, "Claude Opus 5.6", "Anthropic", "Reasoning", "Complex reasoning"),
        LeaderboardEntry(3, "GPT-6.3 Astra", "OpenAI", "General", "General intelligence"),
        LeaderboardEntry(4, "Gemini 4 Neon", "Google", "Multimodal", "Multimodal tasks"),
        LeaderboardEntry(5, "DeepSeek R2", "DeepSeek", "Coding", "Coding and math"),
    )
}
