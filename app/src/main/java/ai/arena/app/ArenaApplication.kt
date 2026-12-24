package ai.arena.app

import android.app.Application
import ai.arena.app.data.ChatRepository
import ai.arena.app.data.SettingsRepository
import ai.arena.app.data.local.AppDatabase

/**
 * Application class that owns the simple dependency container used across the app.
 */
class ArenaApplication : Application() {
    val container by lazy { AppContainer(this) }
}

class AppContainer(private val app: Application) {
    val settings: SettingsRepository by lazy { SettingsRepository(app) }
    val database: AppDatabase by lazy { AppDatabase.get(app) }
    val chat: ChatRepository by lazy {
        ChatRepository(
            settings = settings,
            conversationDao = database.conversationDao(),
            messageDao = database.messageDao(),
        )
    }
}
