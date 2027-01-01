package com.slora.ai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GreetingTest {
    @Test
    fun partOfDayCoversTheWholeDay() {
        assertEquals("morning", Greeting.partOfDay(8))
        assertEquals("afternoon", Greeting.partOfDay(14))
        assertEquals("evening", Greeting.partOfDay(19))
        assertEquals("night", Greeting.partOfDay(2))
    }

    @Test
    fun englishGreetingUsesTimeOfDay() {
        assertTrue(Greeting.greeting(9, Lang.EN, "SLORA").startsWith("Good morning"))
        assertTrue(Greeting.greeting(18, Lang.EN, "SLORA").startsWith("Good evening"))
    }

    @Test
    fun languageIsDetectedFromDeviceOrSetting() {
        assertEquals(Lang.BN, Lang.languageFor("bn"))
        assertEquals(Lang.HI, Lang.languageFor("hi"))
        assertEquals(Lang.EN, Lang.languageFor("fr"))
        assertEquals(Lang.HI, Lang.fromSetting("hi", "en"))
        assertEquals(Lang.BN, Lang.fromSetting("auto", "bn"))
    }

    @Test
    fun wakePhraseMatchesCaseInsensitively() {
        assertTrue(WakeWord.matches("Hey SLORA"))
        assertTrue(WakeWord.matches("  hey   slora  what time is it"))
        assertEquals(false, WakeWord.matches("turn on the radio"))
    }
}
