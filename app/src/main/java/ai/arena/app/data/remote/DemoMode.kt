package ai.arena.app.data.remote

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Offline simulation used when no API key is configured, so the app behaves like a
 * real assistant out of the box (streaming tokens, markdown, code blocks).
 */
object DemoMode {
    fun stream(model: String, messages: List<ChatMessageDto>): Flow<String> = flow {
        val lastUser = messages.lastOrNull { it.role == "user" }?.content ?: "Hello"
        val answer = buildAnswer(model, lastUser)
        // Emit word-by-word to mimic streaming.
        val tokens = answer.split(Regex("(?<=\\s)"))
        for (t in tokens) {
            emit(t)
            delay(18)
        }
    }

    /**
     * Deterministic gradient descriptor for demo image generation. The UI renders it
     * as a procedurally colored card so image generation is visible without a backend.
     */
    fun demoImageColors(prompt: String): Pair<Long, Long> {
        val h1 = (prompt.hashCode() and Int.MAX_VALUE) % 360
        val h2 = (h1 + 60) % 360
        return Pair(hslToArgb(h1.toFloat(), 0.6f, 0.5f), hslToArgb(h2.toFloat(), 0.7f, 0.4f))
    }

    private fun hslToArgb(h: Float, s: Float, l: Float): Long {
        val c = (1 - kotlin.math.abs(2 * l - 1)) * s
        val x = c * (1 - kotlin.math.abs((h / 60) % 2 - 1))
        val m = l - c / 2
        val (r, g, b) = when {
            h < 60 -> Triple(c, x, 0f)
            h < 120 -> Triple(x, c, 0f)
            h < 180 -> Triple(0f, c, x)
            h < 240 -> Triple(0f, x, c)
            h < 300 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val ri = ((r + m) * 255).toInt().coerceIn(0, 255)
        val gi = ((g + m) * 255).toInt().coerceIn(0, 255)
        val bi = ((b + m) * 255).toInt().coerceIn(0, 255)
        return ((0xFFL shl 24) or (ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong())
    }

    /** A useful offline starting point for the native project builder. */
    fun projectTemplate(prompt: String, type: String): String {
        val title = prompt.take(48).ifBlank { "My Arena project" }
        return if (type.contains("Android", ignoreCase = true)) {
            """
            ## $title

            Add your Arena API key in **Settings** for a complete AI-generated project.
            This offline starter is a native Android app — no WebView.

            ```kotlin
            // MainActivity.kt
            class MainActivity : ComponentActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    setContent {
                        MaterialTheme {
                            Surface(modifier = Modifier.fillMaxSize()) {
                                Text("$title")
                            }
                        }
                    }
                }
            }
            ```

            **Next steps:** replace the text with your screens, then connect the Arena API
            from the chat screen. The project is ready to open in Android Studio.
            """.trimIndent()
        } else {
            """
            ## $title

            Add your Arena API key in **Settings** for a complete AI-generated website.
            This offline starter is a native app project containing portable HTML/CSS/JS.

            ```html
            <!doctype html>
            <html>
              <body>
                <h1>$title</h1>
                <p>Built with Arena AI.</p>
              </body>
            </html>
            ```

            **Next steps:** ask for more sections or a specific framework in the prompt.
            """.trimIndent()
        }
    }

    private fun buildAnswer(model: String, prompt: String): String {
        val safe = prompt.take(120)
        return """
            ## Demo response from **$model**

            You asked: _"$safe"_

            This is **Arena AI** running in *demo mode* — the UI, streaming, markdown and code
            rendering all work exactly like the live app. Add your Arena API key in
            **Settings** to get real answers from $model and 40+ other models.

            ### What you can do
            - Chat with any model and watch tokens stream in
            - Run a **model battle** to compare two models side by side
            - Generate images and use prebuilt agents
            - Browse your full conversation **Library**

            ```kotlin
            // Example: call the Arena API from your own code
            val client = OkHttpClient()
            val request = Request.Builder()
                .url("https://api.arena.ai/v1/chat/completions")
                .addHeader("Authorization", "Bearer YOUR_KEY")
                .post(jsonBody)
                .build()
            ```

            > Tip: open **Settings** and paste your key to go live.
        """.trimIndent()
    }
}
