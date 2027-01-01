package com.slora.ai.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.slora.ai.data.AppContainer
import com.slora.ai.ui.chat.ChatScreen
import com.slora.ai.ui.customize.CustomizeScreen
import com.slora.ai.ui.phone.PhoneControlScreen
import com.slora.ai.ui.settings.MemoryScreen
import com.slora.ai.ui.settings.SettingsScreen
import com.slora.ai.ui.voice.VoiceScreen

object Routes {
    const val CHAT = "chat"
    const val VOICE = "voice/{autostart}"
    const val SETTINGS = "settings"
    const val CUSTOMIZE = "customize"
    const val PHONE = "phone"
    const val MEMORY = "memory"

    fun voice(autostart: Boolean) = "voice/$autostart"
}

@Composable
fun SloraNavHost(container: AppContainer) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.CHAT) {
        composable(Routes.CHAT) {
            ChatScreen(
                container = container,
                onOpenVoice = { nav.navigate(Routes.voice(false)) },
                onWake = { nav.navigate(Routes.voice(true)) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                onOpenCustomize = { nav.navigate(Routes.CUSTOMIZE) },
                onOpenPhone = { nav.navigate(Routes.PHONE) },
                onOpenMemory = { nav.navigate(Routes.MEMORY) },
            )
        }
        composable(
            route = Routes.VOICE,
            arguments = listOf(navArgument("autostart") {
                type = NavType.BoolType
                defaultValue = false
            }),
        ) { entry ->
            VoiceScreen(
                container = container,
                autostart = entry.arguments?.getBoolean("autostart") == true,
                onBack = { nav.popBackStack() },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                container = container,
                onBack = { nav.popBackStack() },
                onOpenMemory = { nav.navigate(Routes.MEMORY) },
                onOpenPhone = { nav.navigate(Routes.PHONE) },
            )
        }
        composable(Routes.CUSTOMIZE) {
            CustomizeScreen(container = container, onBack = { nav.popBackStack() })
        }
        composable(Routes.PHONE) {
            PhoneControlScreen(container = container, onBack = { nav.popBackStack() })
        }
        composable(Routes.MEMORY) {
            MemoryScreen(container = container, onBack = { nav.popBackStack() })
        }
    }
}
