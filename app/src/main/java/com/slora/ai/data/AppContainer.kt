package com.slora.ai.data

import android.content.Context
import com.slora.ai.automation.AutomationController
import com.slora.ai.data.db.SloraDatabase
import com.slora.ai.network.GeminiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Manual dependency container. Small enough that a DI framework would add RAM and APK size for no gain. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: SloraDatabase = SloraDatabase.create(appContext)
    val settings = SettingsRepository(appContext)
    val keyStore = SecureKeyStore(appContext)

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    val gemini = GeminiClient(http) { keyStore.load() }

    val chat = ChatRepository(database.conversationDao(), database.messageDao(), database.memoryDao())

    val engine = ChatEngine(chat, gemini, settings)

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val automation = AutomationController(appScope) {
        appScope.launch { settings.edit { this[SettingsKeys.PHONE_ENABLED] = false } }
    }
}
