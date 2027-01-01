package com.slora.ai.automation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

data class AutomationState(
    val running: Boolean = false,
    val step: Int = 0,
    val total: Int = 0,
    val status: String = "Idle. Phone control is off until you enable it.",
    val pendingConfirmation: String? = null,
)

data class AutomationConfig(
    val enabled: Boolean,
    val maxActions: Int,
    val actionTimeoutMs: Long,
    val confirmSensitive: Boolean,
)

private data class ActionResult(val success: Boolean, val message: String)

/**
 * Runs parsed phone commands one at a time with a per-action timeout, a per-task step limit,
 * confirmation for sensitive taps, an emergency stop, and automatic shutdown on unexpected errors.
 */
class AutomationController(
    private val scope: CoroutineScope,
    private val onAutoDisable: () -> Unit,
) {
    private val _state = MutableStateFlow(AutomationState())
    val state: StateFlow<AutomationState> = _state.asStateFlow()

    private var job: Job? = null
    private var confirmation: CompletableDeferred<Boolean>? = null

    fun run(input: String, config: AutomationConfig) {
        if (!config.enabled) {
            setStatus("Phone control is turned off. Turn it on first.")
            return
        }
        if (job?.isActive == true) {
            setStatus("A task is already running.")
            return
        }
        val service = PhoneControlService.instance
        if (service == null) {
            setStatus("Enable SLORA Phone Control in Android Accessibility settings first.")
            return
        }
        val commands = CommandParser.parse(input)
        if (commands.isEmpty()) {
            setStatus("Type a command such as \"open Calendar\".")
            return
        }
        if (commands.size > config.maxActions) {
            setStatus("This task has ${commands.size} steps. The limit is ${config.maxActions}.")
            return
        }
        job = scope.launch {
            _state.value = AutomationState(running = true, total = commands.size, status = "Starting…")
            var finalStatus = "Stopped."
            try {
                finalStatus = withTimeout(config.actionTimeoutMs * commands.size) {
                    runSteps(service, commands, config)
                }
            } catch (e: TimeoutCancellationException) {
                finalStatus = "Stopped: the task took too long."
            } catch (e: CancellationException) {
                _state.update { it.copy(running = false, status = "Stopped.", pendingConfirmation = null) }
                throw e
            } catch (e: Exception) {
                finalStatus = "Phone control hit an error and has been turned off for safety."
                onAutoDisable()
            }
            _state.update { it.copy(running = false, status = finalStatus, pendingConfirmation = null) }
        }
    }

    fun answerConfirmation(allow: Boolean) {
        confirmation?.complete(allow)
    }

    fun emergencyStop() {
        job?.cancel()
        confirmation?.cancel()
        _state.update { it.copy(running = false, status = "Emergency stop pressed.", pendingConfirmation = null) }
    }

    private suspend fun runSteps(service: PhoneControlService, commands: List<PhoneCommand>, config: AutomationConfig): String {
        for ((index, command) in commands.withIndex()) {
            _state.update { it.copy(step = index + 1, status = "Step ${index + 1} of ${commands.size}: ${describe(command)}") }
            val result = withTimeout(config.actionTimeoutMs) { perform(service, command, config) }
            if (!result.success) return result.message
            _state.update { it.copy(status = result.message) }
        }
        return "Completed ${commands.size} step(s)."
    }

    private suspend fun perform(service: PhoneControlService, command: PhoneCommand, config: AutomationConfig): ActionResult =
        when (command) {
            PhoneCommand.Home -> if (service.goHome()) ok("Went to the Home screen.") else fail("Could not open Home.")
            PhoneCommand.Back -> if (service.goBack()) ok("Went back.") else fail("Could not go back.")
            is PhoneCommand.Scroll -> if (service.scroll(command.forward)) {
                ok(if (command.forward) "Scrolled down." else "Scrolled up.")
            } else {
                fail("No scrollable area was found on screen.")
            }
            is PhoneCommand.OpenApp -> if (service.openApp(command.name)) {
                ok("Opened ${command.name}.")
            } else {
                fail("No installed app matched \"${command.name}\".")
            }
            is PhoneCommand.Click -> click(service, command.label, config)
            is PhoneCommand.Unknown -> fail(
                "I don't know how to do \"${command.raw}\". Try: open <app>, click <text>, scroll up, scroll down, back, home.",
            )
        }

    private suspend fun click(service: PhoneControlService, label: String, config: AutomationConfig): ActionResult {
        when (SensitiveFilter.classify(label)) {
            Sensitivity.BLOCKED -> return fail(
                "Blocked: \"$label\" looks like a password, PIN, one-time code, banking or payment item. SLORA will not touch it.",
            )
            Sensitivity.CONFIRM -> if (config.confirmSensitive) {
                val allowed = requestConfirmation("Tap \"$label\"? It may send, delete, buy or change something.")
                if (!allowed) return fail("Cancelled. I did not tap \"$label\".")
            }
            Sensitivity.NONE -> Unit
        }
        return if (service.click(label)) ok("Tapped \"$label\".") else fail("Could not find a visible, tappable \"$label\".")
    }

    private suspend fun requestConfirmation(text: String): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        confirmation = deferred
        _state.update { it.copy(pendingConfirmation = text) }
        return try {
            deferred.await()
        } finally {
            confirmation = null
            _state.update { it.copy(pendingConfirmation = null) }
        }
    }

    private fun describe(command: PhoneCommand): String = when (command) {
        PhoneCommand.Home -> "Home"
        PhoneCommand.Back -> "Back"
        is PhoneCommand.Scroll -> if (command.forward) "Scroll down" else "Scroll up"
        is PhoneCommand.OpenApp -> "Open ${command.name}"
        is PhoneCommand.Click -> "Tap ${command.label}"
        is PhoneCommand.Unknown -> command.raw
    }

    private fun ok(message: String) = ActionResult(true, message)
    private fun fail(message: String) = ActionResult(false, message)

    private fun setStatus(text: String) {
        _state.update { it.copy(running = false, status = text) }
    }
}
