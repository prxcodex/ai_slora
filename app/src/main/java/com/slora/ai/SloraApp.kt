package com.slora.ai

import android.app.Application
import android.content.Context
import com.slora.ai.data.AppContainer

class SloraApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

fun Context.container(): AppContainer = (applicationContext as SloraApp).container
