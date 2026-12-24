package ai.arena.app.data

import android.content.Context
import ai.arena.app.BuildConfig
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Settings persisted locally. An empty API key deliberately selects demo mode. */
data class AppSettings(
    val apiKey: String = "",
    val baseUrl: String = "https://api.arena.ai/v1",
    val temperature: Float = 0.7f,
    val selectedModel: String = "arena-auto",
    val imageModel: String = "arena-image",
)

private val Context.dataStore by preferencesDataStore(name = "arena_settings")

private val ApiKey = stringPreferencesKey("api_key")
private val BaseUrl = stringPreferencesKey("base_url")
private val Temperature = floatPreferencesKey("temperature")
private val SelectedModel = stringPreferencesKey("selected_model")
private val ImageModel = stringPreferencesKey("image_model")

class SettingsRepository(private val context: Context) {
    private val defaultKey = BuildConfig.ARENA_API_KEY

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            AppSettings(
                apiKey = preferences[ApiKey] ?: defaultKey,
                baseUrl = preferences[BaseUrl] ?: "https://api.arena.ai/v1",
                temperature = preferences[Temperature] ?: 0.7f,
                selectedModel = preferences[SelectedModel] ?: "arena-auto",
                imageModel = preferences[ImageModel] ?: "arena-image",
            )
        }

    suspend fun updateApiKey(value: String) = context.dataStore.edit { it[ApiKey] = value.trim() }
    suspend fun updateBaseUrl(value: String) = context.dataStore.edit { it[BaseUrl] = value.trim() }
    suspend fun updateTemperature(value: Float) = context.dataStore.edit { it[Temperature] = value }
    suspend fun updateSelectedModel(value: String) = context.dataStore.edit { it[SelectedModel] = value }
    suspend fun updateImageModel(value: String) = context.dataStore.edit { it[ImageModel] = value }
}
