package com.slora.ai.automation

enum class Sensitivity { NONE, CONFIRM, BLOCKED }

/**
 * BLOCKED items are never touched, even with confirmation. CONFIRM items need an explicit yes.
 * This is a keyword safety net, not a complete classifier.
 */
object SensitiveFilter {
    private val blockedWords = listOf(
        "password", "passcode", "pin", "otp", "one-time", "verification code", "security code",
        "bank", "account number", "card number", "credit card", "debit card", "cvv", "iban",
        "payment", "pay now", "upi", "wallet", "banking",
    )

    private val confirmWords = listOf(
        "pay", "buy", "purchase", "order", "checkout", "send", "delete", "remove", "uninstall",
        "install", "transfer", "reset", "factory", "format", "erase", "sign out", "log out",
        "logout", "allow", "grant", "permission", "confirm", "submit", "post", "share", "call",
    )

    private val blockedRegex = build(blockedWords)
    private val confirmRegex = build(confirmWords)

    fun classify(text: String): Sensitivity {
        val t = text.lowercase()
        return when {
            blockedRegex.containsMatchIn(t) -> Sensitivity.BLOCKED
            confirmRegex.containsMatchIn(t) -> Sensitivity.CONFIRM
            else -> Sensitivity.NONE
        }
    }

    private fun build(words: List<String>): Regex =
        Regex("\\b(" + words.joinToString("|") { Regex.escape(it) } + ")\\b")
}
