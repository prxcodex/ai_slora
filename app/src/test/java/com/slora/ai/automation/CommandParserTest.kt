package com.slora.ai.automation

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandParserTest {
    @Test
    fun parsesOpenApp() {
        assertEquals(PhoneCommand.OpenApp("Calendar"), CommandParser.parseOne("open Calendar"))
        assertEquals(PhoneCommand.OpenApp("Google Maps"), CommandParser.parseOne("Launch Google Maps."))
    }

    @Test
    fun parsesNavigationAndScroll() {
        assertEquals(PhoneCommand.Home, CommandParser.parseOne("home"))
        assertEquals(PhoneCommand.Back, CommandParser.parseOne("go back"))
        assertEquals(PhoneCommand.Scroll(true), CommandParser.parseOne("scroll down"))
        assertEquals(PhoneCommand.Scroll(false), CommandParser.parseOne("scroll up"))
    }

    @Test
    fun splitsMultiStepTasks() {
        val steps = CommandParser.parse("open Settings then scroll down; back")
        assertEquals(3, steps.size)
        assertEquals(PhoneCommand.OpenApp("Settings"), steps[0])
        assertEquals(PhoneCommand.Scroll(true), steps[1])
        assertEquals(PhoneCommand.Back, steps[2])
    }

    @Test
    fun unknownInputIsNotExecuted() {
        assertEquals(PhoneCommand.Unknown("delete everything"), CommandParser.parseOne("delete everything"))
    }
}
