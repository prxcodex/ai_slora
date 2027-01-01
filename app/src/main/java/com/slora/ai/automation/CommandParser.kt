package com.slora.ai.automation

sealed interface PhoneCommand {
    data class OpenApp(val name: String) : PhoneCommand
    data object Home : PhoneCommand
    data object Back : PhoneCommand
    data class Scroll(val forward: Boolean) : PhoneCommand
    data class Click(val label: String) : PhoneCommand
    data class Unknown(val raw: String) : PhoneCommand
}

/**
 * Turns typed text into a fixed set of safe actions. The AI model is not given any way to run
 * arbitrary commands. Steps are separated with "then" or ";".
 */
object CommandParser {
    private val separator = Regex("\\s+then\\s+|;", RegexOption.IGNORE_CASE)
    private val openRegex = Regex("^(?:open|launch)\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val clickRegex = Regex("^(?:click|tap|press)\\s+(.+)$", RegexOption.IGNORE_CASE)

    fun parse(input: String): List<PhoneCommand> =
        input.split(separator).map { it.trim() }.filter { it.isNotEmpty() }.map { parseOne(it) }

    fun parseOne(step: String): PhoneCommand {
        val t = step.trim().trimEnd('.', '!')
        val lower = t.lowercase()
        return when {
            lower == "home" || lower == "go home" -> PhoneCommand.Home
            lower == "back" || lower == "go back" -> PhoneCommand.Back
            lower == "scroll down" || lower == "scroll forward" -> PhoneCommand.Scroll(true)
            lower == "scroll up" || lower == "scroll back" -> PhoneCommand.Scroll(false)
            openRegex.matches(t) -> PhoneCommand.OpenApp(openRegex.find(t)!!.groupValues[1].trim())
            clickRegex.matches(t) -> PhoneCommand.Click(clickRegex.find(t)!!.groupValues[1].trim())
            else -> PhoneCommand.Unknown(t)
        }
    }
}
