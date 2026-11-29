package com.jskaleel.epub.feature.contents

import com.jskaleel.epub.model.Highlight

/** Turns a book's highlights and notes into Markdown for the share sheet (CLAUDE.md §6.3 "Export notes"). */
internal object NotesExporter {
    /** Localised words used in the export. */
    data class Labels(val note: String, val page: (Int) -> String, val untitledChapter: String)

    fun toMarkdown(title: String, author: String?, highlights: List<Pair<Highlight, Int?>>, labels: Labels): String =
        buildString {
            append("# ").append(title.trim()).append('\n')
            if (!author.isNullOrBlank()) append('\n').append('_').append(author.trim()).append("_\n")
            highlights.groupBy { it.first.chapterTitle?.takeIf(String::isNotBlank) ?: labels.untitledChapter }
                .forEach { (chapter, items) ->
                    append("\n## ").append(chapter).append('\n')
                    items.forEach { (highlight, page) ->
                        append('\n')
                        highlight.text.trim().lines().forEach { line -> append("> ").append(line).append('\n') }
                        highlight.note?.takeIf(String::isNotBlank)?.let { note ->
                            append(
                                '\n',
                            ).append("**").append(labels.note).append(":** ").append(note.trim()).append('\n')
                        }
                        page?.let { append('\n').append('_').append(labels.page(it)).append("_\n") }
                    }
                }
        }
}
