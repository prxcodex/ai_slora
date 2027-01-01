package com.slora.ai.automation

import org.junit.Assert.assertEquals
import org.junit.Test

class SensitiveFilterTest {
    @Test
    fun passwordsPinsOtpAndBankingAreBlocked() {
        assertEquals(Sensitivity.BLOCKED, SensitiveFilter.classify("Password"))
        assertEquals(Sensitivity.BLOCKED, SensitiveFilter.classify("enter PIN"))
        assertEquals(Sensitivity.BLOCKED, SensitiveFilter.classify("OTP code"))
        assertEquals(Sensitivity.BLOCKED, SensitiveFilter.classify("Bank transfer details"))
    }

    @Test
    fun consequentialActionsNeedConfirmation() {
        assertEquals(Sensitivity.CONFIRM, SensitiveFilter.classify("Delete"))
        assertEquals(Sensitivity.CONFIRM, SensitiveFilter.classify("Send message"))
        assertEquals(Sensitivity.CONFIRM, SensitiveFilter.classify("Uninstall"))
    }

    @Test
    fun ordinaryLabelsPassThrough() {
        assertEquals(Sensitivity.NONE, SensitiveFilter.classify("Settings"))
        assertEquals(Sensitivity.NONE, SensitiveFilter.classify("Display"))
    }
}
