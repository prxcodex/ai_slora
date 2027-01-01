package com.slora.ai.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

/** Small factory helper so ViewModels can take the app container without a DI framework. */
inline fun <VM : ViewModel> vmFactory(crossinline make: () -> VM): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = make() as T
    }
