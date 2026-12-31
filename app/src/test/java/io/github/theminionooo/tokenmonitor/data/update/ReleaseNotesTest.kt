package io.github.theminionooo.tokenmonitor.data.update

import io.github.theminionooo.tokenmonitor.ui.boldParts
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {
    @Test fun `notes keep their sections and leave out how to install`() {
        val notes = ReleaseNotes.parse("android-v0.115.0-r1", """
            # Android v0.115.0 r1

            I updated Android
            for the desktop.

            ## Added

            - **Live Flow** shows `work` right
              now. See [Privacy](https://example.com/x).
            - Second

            ## Updating

            - Open Settings
        """.trimIndent())
        assertEquals("v0.115.0 r1", notes.version)
        assertEquals(listOf("", "Added"), notes.sections.map { it.title })
        assertEquals(ReleaseNotes.Item("I updated Android for the desktop.", false), notes.sections[0].items.single())
        assertEquals(listOf("**Live Flow** shows work right now. See Privacy.", "Second"), notes.sections[1].items.map { it.text })
        assertEquals("Live Flow shows work right now. See Privacy.", boldParts(notes.sections[1].items[0].text).text)
    }

    @Test fun `every published page can be read in the app`() {
        val pages = File("../docs/releases").listFiles { file -> file.name.startsWith("android-v") }!!
        assertTrue(pages.size > 80)
        pages.forEach { page ->
            val notes = ReleaseNotes.parse(page.name.removeSuffix(".md"), page.readText())
            assertTrue(page.name, notes.sections.isNotEmpty())
            val text = notes.sections.flatMap { it.items }.joinToString("\n") { boldParts(it.text).text }
            assertFalse(page.name, "](" in text || "**" in text || "`" in text)
        }
    }

    @Test fun `skipped versions come newest first`() {
        fun release(tag: String, draft: Boolean = false, body: String = "- x") = """{"tag_name":"$tag","draft":$draft,"prerelease":false,"body":"$body"}"""
        val raw = "[" + listOf(release("android-v0.114.0-r2"), release("android-v0.115.0-r1"), release("android-v0.116.0-r1", draft = true), release("android-v0.114.0-r1"),
            release("android-v0.113.0-r1"), release("other"), """{"tag_name":"android-v0.115.0-r2","draft":false,"prerelease":false,"body":null}""").joinToString(",") + "]"
        assertEquals("An empty page has no notes", listOf("android-v0.115.0-r1"), ReleaseUpdates.publishedNotes(raw, "android-v0.114.0-r2", "android-v0.115.0-r2").map { it.tag })
        assertEquals(listOf("android-v0.115.0-r1", "android-v0.114.0-r2"),
            ReleaseUpdates.publishedNotes(raw, "android-v0.114.0-r1", "android-v0.115.0-r1").map { it.tag })
    }
}
