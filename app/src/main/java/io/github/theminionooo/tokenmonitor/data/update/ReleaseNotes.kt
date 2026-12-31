package io.github.theminionooo.tokenmonitor.data.update

import android.content.Context

/** One version's notes. A section without a title holds the introduction; an item without a bullet is a paragraph. */
internal data class ReleaseNotes(val tag: String, val sections: List<Section>) {
    data class Item(val text: String, val bullet: Boolean)
    data class Section(val title: String, val items: List<Item>)
    /** "v0.115.0 r1" */
    val version: String get() = tag.removePrefix("android-").replace("-r", " r")

    companion object {
        // How to install or check a version is on the release page, not news about it.
        private val leftOut = setOf("updating", "install", "verification", "testing", "compatibility", "compatibility and updating", "download")
        private val link = Regex("!?\\[([^\\]]*)]\\([^)]*\\)")

        /** Reads the small part of Markdown the release pages use. Anything else shows as plain text. */
        fun parse(tag: String, markdown: String): ReleaseNotes {
            val sections = mutableListOf<Section>()
            var title = ""
            var items = mutableListOf<Item>()
            var open = false
            fun close() {
                if (items.isNotEmpty() && title.lowercase() !in leftOut) sections += Section(title, items)
                items = mutableListOf()
                open = false
            }
            for (raw in markdown.take(64 * 1024).lineSequence()) {
                val line = raw.trim()
                val text = line.replace(link) { it.groupValues[1] }.replace("`", "")
                when {
                    line.startsWith("## ") -> { close(); title = text.removePrefix("## ").trim() }
                    line.startsWith("#") || line.startsWith("<") -> open = false
                    line.isEmpty() -> open = false
                    line.startsWith("- ") || line.startsWith("* ") -> { items += Item(text.drop(2).trim(), true); open = true }
                    open && items.isNotEmpty() -> items[items.lastIndex] = items.last().let { it.copy(text = it.text + " " + text) }
                    else -> { items += Item(text, false); open = true }
                }
            }
            close()
            return ReleaseNotes(tag, sections)
        }

        /** Every version up to the installed one, newest first. They come with the app, so they need no connection. */
        fun installed(context: Context): List<ReleaseNotes> = context.assets.list("").orEmpty()
            .filter { it.startsWith("android-v") && it.endsWith(".md") }.map { it.removeSuffix(".md") }
            .sortedWith { first, second -> ReleaseUpdates.compareTags(second, first) }
            .map { tag -> parse(tag, context.assets.open("$tag.md").bufferedReader().use { it.readText() }) }
            .filter { it.sections.isNotEmpty() }
    }
}
