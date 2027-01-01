package com.slora.ai.domain

enum class Lang(val tag: String) {
    BN("bn-BD"), HI("hi-IN"), EN("en-US");

    companion object {
        fun fromSetting(setting: String, deviceLanguage: String?): Lang = when (setting) {
            "bn" -> BN
            "hi" -> HI
            "en" -> EN
            else -> languageFor(deviceLanguage)
        }

        fun languageFor(tag: String?): Lang = when {
            tag?.startsWith("bn") == true -> BN
            tag?.startsWith("hi") == true -> HI
            else -> EN
        }
    }
}

object Greeting {
    fun partOfDay(hour: Int): String = when (hour) {
        in 5..11 -> "morning"
        in 12..16 -> "afternoon"
        in 17..20 -> "evening"
        else -> "night"
    }

    fun greeting(hour: Int, lang: Lang, name: String): String {
        val part = partOfDay(hour)
        return when (lang) {
            Lang.EN -> when (part) {
                "morning" -> "Good morning! I'm $name. How can I help you today?"
                "afternoon" -> "Good afternoon! I'm $name. What would you like to do?"
                "evening" -> "Good evening! I'm $name. How can I help?"
                else -> "Hello! I'm $name. How can I help you tonight?"
            }
            Lang.HI -> when (part) {
                "morning" -> "सुप्रभात! मैं $name हूँ। मैं आपकी कैसे मदद कर सकता हूँ?"
                "afternoon" -> "नमस्ते! मैं $name हूँ। आप क्या करना चाहेंगे?"
                "evening" -> "शुभ संध्या! मैं $name हूँ। मैं कैसे मदद करूँ?"
                else -> "नमस्ते! मैं $name हूँ। आज रात मैं आपकी कैसे मदद कर सकता हूँ?"
            }
            Lang.BN -> when (part) {
                "morning" -> "সুপ্রভাত! আমি $name। আমি আপনাকে কীভাবে সাহায্য করতে পারি?"
                "afternoon" -> "শুভ অপরাহ্ন! আমি $name। আপনি কী করতে চান?"
                "evening" -> "শুভ সন্ধ্যা! আমি $name। কীভাবে সাহায্য করব?"
                else -> "শুভ রাত্রি! আমি $name। আজ রাতে কীভাবে সাহায্য করতে পারি?"
            }
        }
    }
}
