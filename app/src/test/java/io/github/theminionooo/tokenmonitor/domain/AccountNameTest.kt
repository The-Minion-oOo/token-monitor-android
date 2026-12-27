package io.github.theminionooo.tokenmonitor.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountNameTest {
    @Test fun `a name that is an email follows the email setting`() {
        assertEquals("s***e@example.com", accountNameFor("sample@example.com", showEmails = false))
        assertEquals("s***@example.com", accountNameFor(" s@example.com ", showEmails = false))
        assertEquals("sample@example.com", accountNameFor("sample@example.com", showEmails = true))
    }

    @Test fun `other names stay as they are`() {
        listOf("", "Work", "Team @ home", "@handle", "a@b@c", "mail me at a@b.com").forEach {
            assertEquals(it, accountNameFor(it, showEmails = false))
        }
    }
}
