package com.slora.ai.ui.phone

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.slora.ai.automation.AutomationConfig
import com.slora.ai.automation.AutomationState
import com.slora.ai.automation.PhoneControlService
import com.slora.ai.data.AppContainer
import com.slora.ai.data.AppSettings
import com.slora.ai.data.SettingsKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PhoneControlViewModel(private val c: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = c.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val automation: StateFlow<AutomationState> = c.automation.state

    private val _serviceConnected = MutableStateFlow(PhoneControlService.instance != null)
    val serviceConnected: StateFlow<Boolean> = _serviceConnected.asStateFlow()

    fun refreshServiceState() {
        _serviceConnected.value = PhoneControlService.instance != null
    }

    fun setEnabled(on: Boolean) {
        viewModelScope.launch { c.settings.edit { this[SettingsKeys.PHONE_ENABLED] = on } }
    }

    fun setLimits(maxActions: Int? = null, actionTimeoutSeconds: Int? = null, confirmSensitive: Boolean? = null) {
        viewModelScope.launch {
            c.settings.edit {
                maxActions?.let { this[SettingsKeys.MAX_ACTIONS] = it }
                actionTimeoutSeconds?.let { this[SettingsKeys.ACTION_TIMEOUT] = it }
                confirmSensitive?.let { this[SettingsKeys.CONFIRM_SENSITIVE] = it }
            }
        }
    }

    fun run(text: String) {
        viewModelScope.launch {
            val s = c.settings.snapshot()
            c.automation.run(
                text,
                AutomationConfig(
                    enabled = s.phoneControlEnabled,
                    maxActions = s.maxActionsPerTask,
                    actionTimeoutMs = s.actionTimeoutSeconds * 1000L,
                    confirmSensitive = s.confirmSensitive,
                ),
            )
        }
    }

    fun emergencyStop() = c.automation.emergencyStop()

    fun answerConfirmation(allow: Boolean) = c.automation.answerConfirmation(allow)
}
