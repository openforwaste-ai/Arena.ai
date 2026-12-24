package ai.arena.app.data.remote

import ai.arena.app.model.GeneratedImage
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

@Serializable
data class ChatMessageDto(val role: String, val content: String)

@Serializable
data class ChatRequest(
    val model: String,
    val messages: List<ChatMessageDto>,
    val stream: Boolean = true,
    val temperature: Double = 0.7,
)

@Serializable
data class StreamDelta(val content: String? = null)

@Serializable
data class StreamChoice(val delta: StreamDelta? = null, val finish_reason: String? = null)

@Serializable
data class StreamChunk(val choices: List<StreamChoice> = emptyList())

@Serializable
data class ModelObject(val id: String)

@Serializable
data class ModelListResponse(val data: List<ModelObject>? = null)

@Serializable
data class ImageRequest(
    val model: String,
    val prompt: String,
    val response_format: String = "b64_json",
    val size: String = "1024x1024",
)

@Serializable
data class ImageData(val b64_json: String? = null, val url: String? = null)

@Serializable
data class ImageResponse(val data: List<ImageData>? = null)

class ArenaApiException(val code: Int, message: String) : Exception(message)

/** OpenAI-compatible Arena API client. Streaming chat uses Server-Sent Events. */
object ArenaClient {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val http = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
        .build()

    fun streamChat(
        baseUrl: String,
        apiKey: String,
        model: String,
        messages: List<ChatMessageDto>,
        temperature: Double = 0.7,
    ): Flow<String> = callbackFlow {
        val endpoint = "${baseUrl.trimEnd('/')}/chat/completions"
        val payload = json.encodeToString(
            ChatRequest.serializer(),
            ChatRequest(model = model, messages = messages, stream = true, temperature = temperature),
        )
        val request = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        val call = http.newCall(request)
        kotlinx.coroutines.launch(Dispatchers.IO) {
            try {
                val response = call.execute()
                response.use {
                    if (!response.isSuccessful) {
                        val body = response.body?.string().orEmpty().take(800)
                        close(ArenaApiException(response.code, "Arena API error ${response.code}: $body"))
                        return@launch
                    }
                    val source = response.body!!.source()
                    while (!source.exhausted() && !call.isCanceled()) {
                        val line = source.readUtf8Line() ?: break
                        if (line.startsWith("data:")) {
                            val data = line.substringAfter("data:").trim()
                            if (data == "[DONE]") break
                            runCatching { json.decodeFromString(StreamChunk.serializer(), data) }
                                .getOrNull()
                                ?.choices
                                ?.firstOrNull()
                                ?.delta
                                ?.content
                                ?.takeIf { it.isNotEmpty() }
                                ?.let { trySend(it) }
                        }
                    }
                    close()
                }
            } catch (error: Exception) {
                if (call.isCanceled()) close()
                else if (!isClosedForSend) close(error)
            }
        }
        awaitClose { call.cancel() }
    }

    suspend fun listModels(baseUrl: String, apiKey: String): List<String> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/models")
                .addHeader("Authorization", "Bearer $apiKey")
                .get()
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val body = response.body?.string().orEmpty().take(800)
                    throw ArenaApiException(response.code, "Model API error ${response.code}: $body")
                }
                val body = response.body?.string().orEmpty()
                runCatching { json.decodeFromString(ModelListResponse.serializer(), body) }
                    .getOrNull()?.data?.map { it.id } ?: emptyList()
            }
        }

    /** Uses the OpenAI-compatible images endpoint when the workspace supports it. */
    suspend fun generateImage(baseUrl: String, apiKey: String, model: String, prompt: String): GeneratedImage =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(
                ImageRequest.serializer(),
                ImageRequest(model = model, prompt = prompt),
            )
            val request = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/images/generations")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val body = response.body?.string().orEmpty().take(800)
                    throw ArenaApiException(response.code, "Image API error ${response.code}: $body")
                }
                val body = response.body?.string().orEmpty()
                val parsed = runCatching { json.decodeFromString(ImageResponse.serializer(), body) }
                    .getOrElse { throw IllegalStateException("The image API returned an unreadable response.") }
                val image = parsed.data?.firstOrNull()
                    ?: throw IllegalStateException("The image API returned no image.")
                image.b64_json?.let { encoded ->
                    return@withContext GeneratedImage(prompt = prompt, bytes = Base64.decode(encoded, Base64.DEFAULT))
                }
                image.url?.let { url -> return@withContext GeneratedImage(prompt = prompt, url = url) }
                throw IllegalStateException("The image API returned no image data.")
            }
        }
}
