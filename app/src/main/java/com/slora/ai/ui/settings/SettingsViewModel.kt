package com.slora.ai.ui.settings

import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.slora.ai.data.AppContainer
import com.slora.ai.data.AppSettings
import com.slora.ai.data.db.MemoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(private val c: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = c.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val memories: StateFlow<List<MemoryEntity>> = c.chat.observeMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _hasKey = MutableStateFlow(false)
    val hasKey: StateFlow<Boolean> = _hasKey.asStateFlow()

    private val _keyMessage = MutableStateFlow<String?>(null)
    val keyMessage: StateFlow<String?> = _keyMessage.asStateFlow()

    init {
        viewModelScope.launch {
            _hasKey.value = withContext(Dispatchers.IO) { c.keyStore.hasKey() }
        }
    }

    fun saveKey(raw: String) {
        viewModelScope.launch {
            val key = raw.trim()
            if (key.length < 20 || key.any { it.isWhitespace() }) {
                _keyMessage.value = "That doesn't look like a Gemini API key."
                return@launch
            }
            withContext(Dispatchers.IO) { c.keyStore.save(key) }
            _hasKey.value = true
            _keyMessage.value = "Key saved, encrypted with the Android Keystore."
        }
    }

    fun removeKey() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { c.keyStore.remove() }
            _hasKey.value = false
            _keyMessage.value = "Key removed from this device."
        }
    }

    fun <T> set(key: Preferences.Key<T>, value: T) {
        viewModelScope.launch { c.settings.edit { this[key] = value } }
    }

    fun clearHistory() {
        viewModelScope.launch { c.chat.deleteAllHistory() }
    }

    fun clearMemories() {
        viewModelScope.launch { c.chat.clearMemories() }
    }

    fun addMemory(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch { c.chat.addMemory(text) }
    }

    fun updateMemory(id: Long, text: String) {
        viewModelScope.launch { c.chat.updateMemory(id, text) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { c.chat.deleteMemory(id) }
    }
}
