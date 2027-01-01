package com.slora.ai.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {
    @Test
    fun parsesHeadingsListsAndCode() {
        val blocks = MarkdownParser.parse("# Title\n\nSome text\n- one\n- two\n```kotlin\nval x = 1\n```")
        assertEquals(MdBlock.Heading(1, "Title"), blocks[0])
        assertEquals(MdBlock.Para("Some text"), blocks[1])
        assertTrue(blocks[2] is MdBlock.Bullet)
        assertTrue(blocks[4] is MdBlock.Code)
        assertEquals("kotlin", (blocks[4] as MdBlock.Code).lang)
        assertEquals("val x = 1", (blocks[4] as MdBlock.Code).code)
    }

    @Test
    fun unclosedFenceKeepsRemainingText() {
        val blocks = MarkdownParser.parse("```\nabc")
        assertEquals("abc", (blocks.single() as MdBlock.Code).code)
    }
}
